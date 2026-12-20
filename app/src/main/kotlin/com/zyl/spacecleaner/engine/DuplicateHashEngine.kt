package com.zyl.spacecleaner.engine

import com.zyl.spacecleaner.model.CleanableFile
import com.zyl.spacecleaner.model.DuplicateGroup
import com.zyl.spacecleaner.util.Formatters
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.File
import java.io.RandomAccessFile
import java.security.MessageDigest

/**
 * 三级高速精确去重引擎：
 * 1) 按文件字节大小分桶（淘汰 >95% 唯一大小文件）
 * 2) 对同大小文件取首/中/尾 8KB 计算快速指纹
 * 3) 仅对快速指纹一致的候选计算全文件 SHA-256，保证 100% 字节级一致、零误判
 */
class DuplicateHashEngine(
  private val minFileSizeBytes: Long = 100L * 1024L, // 默认忽略小于 100 KB 的零碎文件
) {
  companion object {
    private const val SAMPLE_CHUNK_BYTES = 8 * 1024
    private const val STREAM_BUFFER_BYTES = 64 * 1024
  }

  suspend fun findDuplicates(
    candidateFiles: List<File>,
    rootPath: String,
    onProgress: (processed: Int, total: Int) -> Unit = { _, _ -> },
  ): List<DuplicateGroup> {
    // Stage 1: Exact file size grouping
    val sizeBuckets = candidateFiles
      .asSequence()
      .filter { it.isFile && it.canRead() && it.length() >= minFileSizeBytes }
      .groupBy { it.length() }
      .filterValues { it.size >= 2 }

    if (sizeBuckets.isEmpty()) return emptyList()

    val stage2Candidates = sizeBuckets.values.flatten()
    val totalToCheck = stage2Candidates.size
    var processed = 0

    // Stage 2: Fast partial fingerprint (head + middle + tail)
    val partialBuckets = LinkedHashMap<String, MutableList<File>>()
    for ((size, files) in sizeBuckets) {
      for (file in files) {
        currentCoroutineContext().ensureActive()
        val quickHash = computeQuickHash(file, size)
        processed++
        if (processed % 25 == 0 || processed == totalToCheck) {
          onProgress(processed, totalToCheck)
        }
        if (quickHash != null) {
          val key = "$size:$quickHash"
          partialBuckets.getOrPut(key) { mutableListOf() }.add(file)
        }
      }
    }

    val fullHashBuckets = LinkedHashMap<String, MutableList<File>>()
    for ((_, files) in partialBuckets) {
      if (files.size < 2) continue
      for (file in files) {
        currentCoroutineContext().ensureActive()
        val fullHash = computeFullSha256(file) ?: continue
        fullHashBuckets.getOrPut(fullHash) { mutableListOf() }.add(file)
      }
    }

    // Build sorted DuplicateGroup list (keep original/camera/oldest file first!)
    return fullHashBuckets.entries
      .asSequence()
      .filter { it.value.size >= 2 }
      .map { (sha, files) ->
        val sorted = files.sortedWith(
          compareByDescending<File> { SafetyRules.isPrimaryMediaPath(it.absolutePath, rootPath) }
            .thenBy { it.lastModified() }
            .thenBy { it.absolutePath.length }
            .thenBy { it.absolutePath },
        )
        val size = sorted.first().length()
        val cleanableList = sorted.mapIndexed { index, f ->
          CleanableFile(
            path = f.absolutePath,
            name = f.name,
            parentPath = f.parent ?: rootPath,
            sizeBytes = size,
            lastModified = f.lastModified(),
            isDirectory = false,
            category = null,
            kind = Formatters.classifyFileKind(f.name),
            tag = if (index == 0) "建议保留" else "冗余副本",
          )
        }
        DuplicateGroup(
          sha256 = sha,
          fileSizeBytes = size,
          files = cleanableList,
        )
      }
      .sortedByDescending { it.reclaimableBytes }
      .toList()
  }

  private fun computeQuickHash(file: File, size: Long): String? {
    return runCatching {
      val md = MessageDigest.getInstance("SHA-256")
      RandomAccessFile(file, "r").use { raf ->
        val buffer = ByteArray(SAMPLE_CHUNK_BYTES)
        // Head
        raf.seek(0L)
        val headRead = raf.read(buffer)
        if (headRead > 0) md.update(buffer, 0, headRead)

        // Middle (if large enough)
        if (size > SAMPLE_CHUNK_BYTES * 3L) {
          raf.seek(size / 2L)
          val midRead = raf.read(buffer)
          if (midRead > 0) md.update(buffer, 0, midRead)
        }

        // Tail
        if (size > SAMPLE_CHUNK_BYTES) {
          val tailStart = (size - SAMPLE_CHUNK_BYTES).coerceAtLeast(0L)
          raf.seek(tailStart)
          val tailRead = raf.read(buffer)
          if (tailRead > 0) md.update(buffer, 0, tailRead)
        }
      }
      md.digest().toHexString()
    }.getOrNull()
  }

  private suspend fun computeFullSha256(file: File): String? {
    return runCatching {
      val md = MessageDigest.getInstance("SHA-256")
      val buffer = ByteArray(STREAM_BUFFER_BYTES)
      file.inputStream().use { input ->
        var bytesRead: Int
        var chunkCounter = 0
        while (input.read(buffer).also { bytesRead = it } != -1) {
          md.update(buffer, 0, bytesRead)
          chunkCounter++
          if (chunkCounter % 16 == 0) {
            currentCoroutineContext().ensureActive()
          }
        }
      }
      md.digest().toHexString()
    }.getOrNull()
  }

  private fun ByteArray.toHexString(): String {
    val hexChars = CharArray(size * 2)
    val digits = "0123456789abcdef"
    for (i in indices) {
      val v = this[i].toInt() and 0xFF
      hexChars[i * 2] = digits[v ushr 4]
      hexChars[i * 2 + 1] = digits[v and 0x0F]
    }
    return String(hexChars)
  }
}
