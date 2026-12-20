package com.zyl.spacecleaner.data

import android.Manifest
import android.app.AppOpsManager
import android.app.usage.StorageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Process
import android.os.StatFs
import android.os.storage.StorageManager
import android.provider.DocumentsContract
import android.provider.Settings
import android.webkit.MimeTypeMap
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.zyl.spacecleaner.model.AppStorageInfo
import com.zyl.spacecleaner.model.StorageOverview
import java.io.File
import java.util.Locale

class AndroidStorageBridge(private val context: Context) {
  private val prefs by lazy {
    context.getSharedPreferences("space_cleaner_prefs", Context.MODE_PRIVATE)
  }

  fun getExternalRootDir(): File = Environment.getExternalStorageDirectory()

  fun getStorageOverview(): StorageOverview {
    val rootDir = getExternalRootDir()
    val stat = runCatching { StatFs(rootDir.path) }.getOrElse {
      StatFs(Environment.getDataDirectory().path)
    }
    val total = stat.totalBytes
    val free = stat.availableBytes
    val used = (total - free).coerceAtLeast(0L)
    return StorageOverview(
      totalBytes = total,
      usedBytes = used,
      freeBytes = free,
      rootPath = rootDir.absolutePath,
    )
  }

  fun hasStoragePermission(): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      Environment.isExternalStorageManager()
    } else {
      val read = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) ==
        PackageManager.PERMISSION_GRANTED
      val write = ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) ==
        PackageManager.PERMISSION_GRANTED
      read && write
    }
  }

  fun hasUsageStatsPermission(): Boolean {
    val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
    val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      @Suppress("DEPRECATION")
      appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
    } else {
      @Suppress("DEPRECATION")
      appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
    }
    return mode == AppOpsManager.MODE_ALLOWED
  }

  fun createAllFilesPermissionIntent(): Intent {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      Intent(
        Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
        Uri.parse("package:${context.packageName}"),
      ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    } else {
      createAppDetailsIntent(context.packageName)
    }
  }

  fun createFallbackAllFilesIntent(): Intent {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    } else {
      createAppDetailsIntent(context.packageName)
    }
  }

  fun createUsageAccessIntent(): Intent {
    return Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
      .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
  }

  fun createAppDetailsIntent(packageName: String): Intent {
    return Intent(
      Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
      Uri.parse("package:$packageName"),
    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
  }

  fun createSystemStorageIntent(): Intent {
    return Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS)
      .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
  }

  fun openFilePreview(file: File): Boolean {
    if (!file.exists()) return false
    if (file.isDirectory) return openFolderInSystemManager(file)
    val uri = runCatching {
      FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        file,
      )
    }.getOrNull() ?: return false

    val mime = resolveMimeType(file.name)
    val directIntent = Intent(Intent.ACTION_VIEW).apply {
      setDataAndType(uri, mime)
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    if (runCatching { context.startActivity(directIntent); true }.getOrDefault(false)) {
      return true
    }

    // 精确 MIME 无匹配应用时，回退通用选择器让用户挑选打开方式
    if (mime != "*/*") {
      val fallback = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, "*/*")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
      val chooser = Intent.createChooser(fallback, "选择应用打开 ${file.name}").apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
      if (runCatching { context.startActivity(chooser); true }.getOrDefault(false)) {
        return true
      }
    }
    return false
  }

  /**
   * 尝试调用系统或第三方文件管理器直接打开指定文件夹。
   */
  fun openFolderInSystemManager(dir: File): Boolean {
    if (!dir.exists() || !dir.isDirectory) return false
    val relative = computeRelativePrimaryPath(dir.absolutePath, getExternalRootDir().absolutePath)
    val docId = if (relative.isEmpty()) "primary:" else "primary:$relative"
    val docUri = DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", docId)

    // 1. 标准 Android DocumentsUI 目录 Intent（原生/三星/一加/多数新系统支持）
    val standardIntent = Intent(Intent.ACTION_VIEW).apply {
      setDataAndType(docUri, DocumentsContract.Document.MIME_TYPE_DIR)
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    if (runCatching { context.startActivity(standardIntent); true }.getOrDefault(false)) {
      return true
    }

    // 2. 兼容国产定制系统及主流第三方文件管理器的 resource/folder Intent
    val resourceFolderIntent = Intent(Intent.ACTION_VIEW).apply {
      setDataAndType(docUri, "resource/folder")
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    if (runCatching { context.startActivity(resourceFolderIntent); true }.getOrDefault(false)) {
      return true
    }

    return false
  }

  companion object {
    fun resolveMimeType(fileName: String): String {
      val ext = fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
      if (ext.isEmpty()) return "*/*"
      val fromMap = runCatching {
        MimeTypeMap.getSingleton()?.getMimeTypeFromExtension(ext)
      }.getOrNull()
      if (!fromMap.isNullOrBlank()) return fromMap

      return when (ext) {
        "mp4", "m4v" -> "video/mp4"
        "mkv" -> "video/x-matroska"
        "mov" -> "video/quicktime"
        "avi" -> "video/x-msvideo"
        "webm" -> "video/webm"
        "jpg", "jpeg" -> "image/jpeg"
        "png" -> "image/png"
        "webp" -> "image/webp"
        "gif" -> "image/gif"
        "heic", "heif" -> "image/heif"
        "mp3" -> "audio/mpeg"
        "flac" -> "audio/flac"
        "wav" -> "audio/wav"
        "m4a", "aac" -> "audio/mp4"
        "ogg", "opus" -> "audio/ogg"
        "apk" -> "application/vnd.android.package-archive"
        "pdf" -> "application/pdf"
        "zip" -> "application/zip"
        "rar" -> "application/vnd.rar"
        "7z" -> "application/x-7z-compressed"
        "txt", "log", "md", "csv", "json", "xml" -> "text/plain"
        "doc" -> "application/msword"
        "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
        "xls" -> "application/vnd.ms-excel"
        "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        "ppt" -> "application/vnd.ms-powerpoint"
        "pptx" -> "application/vnd.openxmlformats-officedocument.presentationml.presentation"
        else -> "*/*"
      }
    }

    fun computeRelativePrimaryPath(dirAbsPath: String, rootAbsPath: String): String {
      val normDir = dirAbsPath.replace('\\', '/').trimEnd('/')
      val normRoot = rootAbsPath.replace('\\', '/').trimEnd('/')
      return if (normDir.equals(normRoot, ignoreCase = true)) {
        ""
      } else if (normDir.startsWith("$normRoot/", ignoreCase = true)) {
        normDir.substring(normRoot.length + 1)
      } else {
        ""
      }
    }
  }

  /**
   * 识别 APK 安装包是否已安装、旧版本或未安装，帮用户放心地删掉无用安装包。
   */
  fun inspectApkStatus(file: File): String? {
    if (!file.name.endsWith(".apk", ignoreCase = true)) return "安装包"
    return runCatching {
      val pm = context.packageManager
      @Suppress("DEPRECATION")
      val archiveInfo = pm.getPackageArchiveInfo(file.absolutePath, 0) ?: return "损坏安装包"
      val pkgName = archiveInfo.packageName
      val archiveVersion = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        archiveInfo.longVersionCode
      } else {
        @Suppress("DEPRECATION")
        archiveInfo.versionCode.toLong()
      }

      val installed = runCatching {
        @Suppress("DEPRECATION")
        pm.getPackageInfo(pkgName, 0)
      }.getOrNull() ?: return "未安装"

      val installedVersion = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        installed.longVersionCode
      } else {
        @Suppress("DEPRECATION")
        installed.versionCode.toLong()
      }

      when {
        installedVersion > archiveVersion -> "旧版本(可删)"
        installedVersion == archiveVersion -> "已安装(可删)"
        else -> "新版安装包"
      }
    }.getOrDefault("安装包")
  }

  /**
   * 扫描已安装用户应用，若已授权「使用情况访问权限」，通过 StorageStatsManager 获取精确的缓存与数据体积。
   */
  fun scanInstalledAppStorage(): List<AppStorageInfo> {
    val pm = context.packageManager
    val hasUsageStats = hasUsageStatsPermission()
    val statsManager = if (hasUsageStats) {
      context.getSystemService(Context.STORAGE_STATS_SERVICE) as? StorageStatsManager
    } else {
      null
    }
    val userHandle = Process.myUserHandle()

    @Suppress("DEPRECATION")
    val packages = runCatching { pm.getInstalledApplications(PackageManager.GET_META_DATA) }.getOrDefault(emptyList())

    return packages
      .asSequence()
      .filter { app ->
        val isSystem = (app.flags and ApplicationInfo.FLAG_SYSTEM) != 0
        val isUpdatedSystem = (app.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
        (!isSystem || isUpdatedSystem) && app.packageName != context.packageName
      }
      .map { app ->
        val label = runCatching { pm.getApplicationLabel(app).toString() }.getOrDefault(app.packageName)
        var appBytes = 0L
        var dataBytes = 0L
        var cacheBytes = 0L
        var exact = false
        if (statsManager != null) {
          runCatching {
            val stats = statsManager.queryStatsForPackage(StorageManager.UUID_DEFAULT, app.packageName, userHandle)
            appBytes = stats.appBytes
            dataBytes = stats.dataBytes
            cacheBytes = stats.cacheBytes
            exact = true
          }
        }
        AppStorageInfo(
          packageName = app.packageName,
          appName = label,
          appBytes = appBytes,
          dataBytes = dataBytes,
          cacheBytes = cacheBytes,
          hasExactStats = exact,
        )
      }
      .sortedWith(
        compareByDescending<AppStorageInfo> { it.cacheBytes }
          .thenByDescending { it.totalBytes }
          .thenBy { it.appName.lowercase(Locale.ROOT) },
      )
      .toList()
  }

  fun notifyMediaScanner(paths: List<String>) {
    if (paths.isEmpty()) return
    runCatching {
      MediaScannerConnection.scanFile(context, paths.toTypedArray(), null, null)
    }
  }

  fun getCumulativeFreedBytes(): Long = prefs.getLong("cumulative_freed_bytes", 0L)

  fun addCumulativeFreedBytes(delta: Long): Long {
    val updated = (getCumulativeFreedBytes() + delta.coerceAtLeast(0L))
    prefs.edit().putLong("cumulative_freed_bytes", updated).apply()
    return updated
  }

  fun getLastScanTimeMs(): Long = prefs.getLong("last_scan_time_ms", 0L)

  fun setLastScanTimeMs(ts: Long) {
    prefs.edit().putLong("last_scan_time_ms", ts).apply()
  }
}
