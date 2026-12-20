package com.zyl.spacecleaner.engine

import com.zyl.spacecleaner.model.JunkCategory
import java.io.File
import java.util.Locale

/**
 * 严格的防误删与垃圾分类规则。
 * 所有规则均为纯函数，确保聊天数据库、系统关键目录和原始相册永不被自动误删。
 */
object SafetyRules {
  const val DEFAULT_LARGE_FILE_MIN_BYTES: Long = 10L * 1024L * 1024L // 10 MB
  const val OLD_DOWNLOAD_AGE_MS: Long = 30L * 24L * 60L * 60L * 1000L // 30 天
  const val OLD_DOWNLOAD_MIN_BYTES: Long = 1L * 1024L * 1024L // 1 MB

  private val protectedEmptyDirNames = setOf(
    "android",
    "data",
    "obb",
    "media",
    "dcim",
    "camera",
    "download",
    "downloads",
    "pictures",
    "movies",
    "music",
    "documents",
    "alarms",
    "notifications",
    "ringtones",
    "podcasts",
    "audiobooks",
    "recordings",
    "screenshots",
    "bluetooth",
  )

  private val protectedExtensions = setOf(
    "db",
    "db-wal",
    "db-shm",
    "db-journal",
    "sqlite",
    "sqlite3",
    "keystore",
    "jks",
    "p12",
    "pem",
  )

  private val tempExtensions = setOf(
    "tmp",
    "temp",
    "log",
    "logs",
    "bak",
    "old",
    "cache",
    "crdownload",
    "part",
    "dmp",
    "chk",
    "err",
    "trace",
  )

  private val apkExtensions = setOf(
    "apk",
    "apks",
    "xapk",
    "apkm",
  )

  private val cacheDirTokens = setOf(
    ".thumbnails",
    "thumbnails",
    "cache",
    "caches",
    "temp",
    "tmp",
    "logs",
    "log",
    "crash",
    "crashes",
    "tombstones",
    "adcache",
    "ad_cache",
    "splashad",
    "image_cache",
    "imgcache",
    "video_cache",
    "videocache",
    "webview_cache",
    "exo_cache",
    "glide_cache",
    "fresco_cache",
    "xlog",
  )

  private val socialRootHints = listOf(
    "tencent/micromsg",
    "tencent/mobileqq",
    "tencent/qq",
    "tencent/qqfile_recv",
    "pictures/weixin",
    "download/weixin",
    "pictures/qq",
    "android/data/com.tencent.mm",
    "android/data/com.tencent.mobileqq",
    "android/data/com.ss.android.ugc.aweme",
    "android/data/com.smile.gifmaker",
    "android/data/tv.danmaku.bili",
    "android/data/com.xingin.xhs",
    "whatsapp/media/.statuses",
    "telegram/telegram video",
  )

  private val socialCacheSubfolderTokens = setOf(
    "cache",
    "temp",
    "tmp",
    "avatar",
    "sns",
    "xlog",
    "crash",
    "thumb",
    "thumbs",
    ".thumbnails",
    "shortvideo",
    "preload",
    "splash",
    "ad",
    "gif",
    "emoji",
  )

  /** 绝不自动归入垃圾清理的关键文件（如聊天数据库、密钥、.nomedia 标记）。 */
  fun isProtectedFile(fileName: String, relativePathLower: String): Boolean {
    val lowerName = fileName.lowercase(Locale.ROOT)
    if (lowerName == ".nomedia" || lowerName == ".noindex") return true
    if (lowerName.contains("micromsg") && lowerName.contains(".db")) return true
    if (lowerName.startsWith("enmicromsg") || lowerName.startsWith("snsmicromsg")) return true
    if (lowerName.startsWith("fts5index")) return true
    if (lowerName.endsWith("-wal") || lowerName.endsWith("-shm") || lowerName.endsWith("-journal")) return true
    val ext = lowerName.substringAfterLast('.', "")
    if (ext in protectedExtensions) return true
    if (relativePathLower.contains("/backup/") && ext in setOf("zip", "tar", "bak")) return true
    return false
  }

  /** 是否允许将该空目录列入“空文件夹”清理。 */
  fun isCleanableEmptyDir(dir: File, rootPath: String): Boolean {
    val absPath = dir.absolutePath
    if (absPath == rootPath) return false
    val lowerName = dir.name.lowercase(Locale.ROOT)
    if (lowerName in protectedEmptyDirNames) return false
    val relative = toNormalizedRelative(absPath, rootPath)
    // 跳过 Android/data 和 Android/obb 的一级包名目录，防止影响已安装应用运行
    if (relative.startsWith("android/data/") || relative.startsWith("android/obb/")) {
      val segments = relative.split('/').filter { it.isNotEmpty() }
      if (segments.size <= 3) return false
    }
    return true
  }

  /** 对单个普通文件进行垃圾类别判定，不属于垃圾返回 null。 */
  fun classifyJunk(
    file: File,
    rootPath: String,
    nowMs: Long = System.currentTimeMillis(),
  ): Pair<JunkCategory, String?>? {
    val name = file.name
    val lowerName = name.lowercase(Locale.ROOT)
    val relativeLower = toNormalizedRelative(file.absolutePath, rootPath)

    if (isProtectedFile(name, relativeLower)) return null

    val ext = lowerName.substringAfterLast('.', "")
    val pathSegments = relativeLower.split('/').filter { it.isNotEmpty() }
    val parentSegments = if (pathSegments.size > 1) pathSegments.dropLast(1) else emptyList()

    // 1. 残留安装包
    if (ext in apkExtensions) {
      return JunkCategory.APK_INSTALLERS to null
    }

    // 2. Android 相册超大缩略图缓存文件 (.thumbdata3--xxx / .thumbdata4--xxx)
    if (lowerName.startsWith(".thumbdata") || lowerName.startsWith("thumbdata")) {
      return JunkCategory.TEMP_AND_LOGS to "相册缩略图缓存"
    }

    // 3. 明确的临时文件 / 日志文件扩展名
    if (ext in tempExtensions || lowerName.endsWith("~")) {
      val tag = when (ext) {
        "log", "logs", "err", "trace" -> "日志文件"
        "crdownload", "part" -> "未完成下载"
        else -> "临时文件"
      }
      return JunkCategory.TEMP_AND_LOGS to tag
    }

    // 4. 位于明确缓存/日志/广告目录中的文件
    if (parentSegments.any { it in cacheDirTokens }) {
      val tag = if (parentSegments.any { it.contains("thumb") }) "缩略图缓存" else "应用缓存"
      return JunkCategory.TEMP_AND_LOGS to tag
    }

    // 5. 社交与短视频软件公开目录（区分缓存子目录与接收媒体，默认不自动勾选）
    val matchedSocial = socialRootHints.firstOrNull { relativeLower.startsWith(it) || relativeLower.contains("/$it") }
    if (matchedSocial != null) {
      val isSocialCacheSub = parentSegments.any { seg -> socialCacheSubfolderTokens.any { token -> seg == token || seg.contains(token) } }
      val tag = when {
        relativeLower.contains("weixin") || relativeLower.contains("micromsg") || relativeLower.contains("com.tencent.mm") ->
          if (isSocialCacheSub) "微信缓存" else "微信保存文件"
        relativeLower.contains("qq") ->
          if (isSocialCacheSub) "QQ 缓存" else "QQ 接收文件"
        relativeLower.contains("aweme") -> "抖音缓存"
        relativeLower.contains("gifmaker") -> "快手缓存"
        relativeLower.contains("bili") -> "B站缓存"
        relativeLower.contains("xhs") -> "小红书缓存"
        else -> "社交缓存"
      }
      return JunkCategory.SOCIAL_CACHE to tag
    }

    // 6. Download 目录中超过 30 天未修改且 >= 1 MB 的陈旧文件
    val isInDownloads = pathSegments.firstOrNull() in setOf("download", "downloads")
    if (isInDownloads) {
      val ageMs = nowMs - file.lastModified()
      if (ageMs >= OLD_DOWNLOAD_AGE_MS && file.length() >= OLD_DOWNLOAD_MIN_BYTES) {
        val days = (ageMs / (24L * 60L * 60L * 1000L)).coerceAtLeast(30L)
        return JunkCategory.OLD_DOWNLOADS to "${days}天前下载"
      }
    }

    return null
  }

  /** 判断文件是否属于相册原图目录，用于重复文件排序时优先保留原始照片。 */
  fun isPrimaryMediaPath(path: String, rootPath: String): Boolean {
    val rel = toNormalizedRelative(path, rootPath)
    return rel.startsWith("dcim/camera") || rel.startsWith("dcim/screenshots") || rel.startsWith("documents/")
  }

  fun toNormalizedRelative(absPath: String, rootPath: String): String {
    val normAbs = absPath.replace('\\', '/')
    val normRoot = rootPath.replace('\\', '/').trimEnd('/')
    val rel = if (normAbs.startsWith(normRoot, ignoreCase = true)) {
      normAbs.substring(normRoot.length).trimStart('/')
    } else {
      normAbs.trimStart('/')
    }
    return rel.lowercase(Locale.ROOT)
  }
}
