package com.zyl.spacecleaner.model

data class StorageOverview(
  val totalBytes: Long,
  val usedBytes: Long,
  val freeBytes: Long,
  val rootPath: String,
) {
  val usageRatio: Float
    get() = if (totalBytes > 0L) (usedBytes.toDouble() / totalBytes.toDouble()).toFloat().coerceIn(0f, 1f) else 0f

  val usedPercent: Int
    get() = (usageRatio * 100f).toInt().coerceIn(0, 100)

  val isCriticalLow: Boolean
    get() = totalBytes > 0L && (freeBytes.toDouble() / totalBytes.toDouble()) < 0.12

  val isWarningLow: Boolean
    get() = totalBytes > 0L && (freeBytes.toDouble() / totalBytes.toDouble()) < 0.22
}

enum class JunkCategory(
  val title: String,
  val subtitle: String,
  val safetyBadge: String,
  val defaultSelected: Boolean,
) {
  TEMP_AND_LOGS(
    title = "临时缓存与日志",
    subtitle = "缩略图缓存、.tmp/.log、崩溃日志与广告缓存",
    safetyBadge = "安全可删",
    defaultSelected = true,
  ),
  APK_INSTALLERS(
    title = "残留安装包",
    subtitle = "已安装或遗留的 .apk / .xapk 安装文件",
    safetyBadge = "建议清理",
    defaultSelected = true,
  ),
  EMPTY_FOLDERS(
    title = "空文件夹",
    subtitle = "残留无内容目录（自动跳过系统标准目录）",
    safetyBadge = "绝对安全",
    defaultSelected = true,
  ),
  SOCIAL_CACHE(
    title = "社交与媒体缓存",
    subtitle = "微信/QQ/短视频等公开缓存目录（已保护聊天数据库）",
    safetyBadge = "按需核对",
    defaultSelected = false,
  ),
  OLD_DOWNLOADS(
    title = "陈旧下载文件",
    subtitle = "Download 目录中超过 30 天未动的大文件",
    safetyBadge = "谨慎核对",
    defaultSelected = false,
  ),
}

enum class FileKind(val label: String) {
  VIDEO("视频"),
  IMAGE("图片"),
  AUDIO("音频"),
  APK("安装包"),
  ARCHIVE("压缩包"),
  DOCUMENT("文档"),
  OTHER("其他"),
}

data class CleanableFile(
  val path: String,
  val name: String,
  val parentPath: String,
  val sizeBytes: Long,
  val lastModified: Long,
  val isDirectory: Boolean = false,
  val category: JunkCategory? = null,
  val kind: FileKind = FileKind.OTHER,
  val tag: String? = null,
)

data class JunkGroup(
  val category: JunkCategory,
  val items: List<CleanableFile>,
) {
  val totalBytes: Long
    get() = items.sumOf { it.sizeBytes }

  val count: Int
    get() = items.size
}

data class DuplicateGroup(
  val sha256: String,
  val fileSizeBytes: Long,
  val files: List<CleanableFile>,
) {
  val reclaimableBytes: Long
    get() = if (files.size > 1) fileSizeBytes * (files.size - 1) else 0L

  val primaryFile: CleanableFile
    get() = files.first()

  val redundantFiles: List<CleanableFile>
    get() = if (files.size > 1) files.drop(1) else emptyList()
}

data class FolderEntry(
  val path: String,
  val name: String,
  val sizeBytes: Long,
  val fileCount: Int,
  val isDirectory: Boolean,
  val lastModified: Long,
  val kind: FileKind = FileKind.OTHER,
)

data class AppStorageInfo(
  val packageName: String,
  val appName: String,
  val appBytes: Long,
  val dataBytes: Long,
  val cacheBytes: Long,
  val hasExactStats: Boolean,
) {
  val totalBytes: Long
    get() = appBytes + dataBytes + cacheBytes
}

enum class ScanPhase(val label: String) {
  IDLE("准备就绪"),
  WALKING_STORAGE("正在扫描存储目录…"),
  HASHING_DUPLICATES("正在精准比对重复文件…"),
  LOADING_APPS("正在分析应用缓存占用…"),
  DONE("扫描完成"),
}

data class ScanProgress(
  val phase: ScanPhase = ScanPhase.IDLE,
  val scannedFiles: Int = 0,
  val scannedDirs: Int = 0,
  val currentPath: String = "",
  val foundJunkBytes: Long = 0L,
)

data class ScanResult(
  val rootPath: String,
  val junkGroups: List<JunkGroup>,
  val largeFiles: List<CleanableFile>,
  val duplicateGroups: List<DuplicateGroup>,
  val directorySizes: Map<String, Long>,
  val directoryFileCounts: Map<String, Int>,
  val totalScannedFiles: Int,
  val totalScannedBytes: Long,
  val durationMs: Long,
) {
  val safeJunkBytes: Long
    get() = junkGroups.filter { it.category.defaultSelected }.sumOf { it.totalBytes }

  val allJunkBytes: Long
    get() = junkGroups.sumOf { it.totalBytes }

  val totalDuplicateReclaimableBytes: Long
    get() = duplicateGroups.sumOf { it.reclaimableBytes }

  val totalLargeFilesBytes: Long
    get() = largeFiles.sumOf { it.sizeBytes }
}

data class CleanOutcome(
  val deletedCount: Int,
  val failedCount: Int,
  val freedBytes: Long,
  val deletedPaths: List<String>,
  val failedPaths: List<String>,
)
