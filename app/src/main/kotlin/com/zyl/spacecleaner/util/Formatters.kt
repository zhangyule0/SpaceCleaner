package com.zyl.spacecleaner.util

import com.zyl.spacecleaner.model.FileKind
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

object Formatters {
  private const val KB = 1024.0
  private const val MB = KB * 1024.0
  private const val GB = MB * 1024.0
  private const val TB = GB * 1024.0

  fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val value = bytes.toDouble()
    return when {
      value >= TB -> String.format(Locale.US, "%.2f TB", value / TB)
      value >= GB -> String.format(Locale.US, "%.2f GB", value / GB)
      value >= MB -> {
        if (value >= 100 * MB) String.format(Locale.US, "%.0f MB", value / MB)
        else String.format(Locale.US, "%.1f MB", value / MB)
      }
      value >= KB -> String.format(Locale.US, "%.0f KB", value / KB)
      else -> "$bytes B"
    }
  }

  fun formatRelativeTime(timestampMs: Long, nowMs: Long = System.currentTimeMillis()): String {
    if (timestampMs <= 0L) return "未知时间"
    val diff = abs(nowMs - timestampMs)
    val minute = 60_000L
    val hour = 60 * minute
    val day = 24 * hour
    return when {
      diff < minute -> "刚刚"
      diff < hour -> "${diff / minute} 分钟前"
      diff < day -> "${diff / hour} 小时前"
      diff < 30 * day -> "${diff / day} 天前"
      else -> SimpleDateFormat("yyyy-MM-dd", Locale.CHINA).format(Date(timestampMs))
    }
  }

  fun shortDisplayPath(fullPath: String, rootPath: String): String {
    if (fullPath == rootPath) return "内部存储"
    val normalizedRoot = rootPath.trimEnd('/', '\\')
    return if (fullPath.startsWith(normalizedRoot)) {
      val trimmed = fullPath.removePrefix(normalizedRoot).trimStart('/', '\\')
      if (trimmed.isEmpty()) "内部存储" else trimmed
    } else {
      fullPath
    }
  }

  fun classifyFileKind(fileName: String): FileKind {
    val ext = fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
    return when (ext) {
      "mp4", "mkv", "avi", "mov", "wmv", "flv", "webm", "3gp", "m4v", "ts" -> FileKind.VIDEO
      "jpg", "jpeg", "png", "webp", "gif", "bmp", "heic", "heif", "raw", "dng" -> FileKind.IMAGE
      "mp3", "wav", "flac", "aac", "m4a", "ogg", "opus", "amr", "wma" -> FileKind.AUDIO
      "apk", "apks", "xapk", "apkm" -> FileKind.APK
      "zip", "rar", "7z", "tar", "gz", "bz2", "xz", "iso" -> FileKind.ARCHIVE
      "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "md", "csv", "epub" -> FileKind.DOCUMENT
      else -> FileKind.OTHER
    }
  }
}
