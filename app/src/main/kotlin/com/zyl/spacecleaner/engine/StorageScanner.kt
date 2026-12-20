package com.zyl.spacecleaner.engine

import com.zyl.spacecleaner.model.CleanOutcome
import com.zyl.spacecleaner.model.CleanableFile
import com.zyl.spacecleaner.model.FolderEntry
import com.zyl.spacecleaner.model.JunkCategory
import com.zyl.spacecleaner.model.JunkGroup
import com.zyl.spacecleaner.model.ScanPhase
import com.zyl.spacecleaner.model.ScanProgress
import com.zyl.spacecleaner.model.ScanResult
import com.zyl.spacecleaner.util.Formatters
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.File
import java.nio.file.Files
import java.util.ArrayDeque

/**
 * 单遍迭代式全盘存储扫描与安全清理引擎。
 * - 使用显式栈后序遍历：避免深层目录递归栈溢出，同步计算每一级文件夹精确体积。
 * - 跳过符号链接：避免符号链接环路导致死循环或误删链接目标。
 * - 全程可取消、纯 Java/Kotlin File API，支持 JVM 单元测试直接验证。
 */
class StorageScanner(
  private val duplicateEngine: DuplicateHashEngine = DuplicateHashEngine(),
  private val apkInspector: (File) -> String? = { null },
  private val largeFileThresholdBytes: Long = SafetyRules.DEFAULT_LARGE_FILE_MIN_BYTES,
) {
  private data class WalkFrame(
    val dir: File,
    var visitedChildren: Boolean = false,
  )

  suspend fun scan(
    rootDir: File,
    nowMs: Long = System.currentTimeMillis(),
    onProgress: (ScanProgress) -> Unit = {},
  ): ScanResult {
    val startMs = System.currentTimeMillis()
    val rootPath = rootDir.absolutePath

    val junkBuckets = JunkCategory.entries.associateWith { mutableListOf<CleanableFile>() }
    val largeFiles = mutableListOf<CleanableFile>()
    val allRegularFiles = mutableListOf<File>()
    val dirSizes = HashMap<String, Long>()
    val dirFileCounts = HashMap<String, Int>()
    val visitedCanonicalDirs = HashSet<String>()

    var scannedFiles = 0
    var scannedDirs = 0
    var foundJunkBytes = 0L
    var lastReportTime = 0L

    if (rootDir.exists() && rootDir.isDirectory && rootDir.canRead()) {
      val stack = ArrayDeque<WalkFrame>()
      stack.push(WalkFrame(rootDir))
      runCatching { rootDir.canonicalPath }.getOrNull()?.let { visitedCanonicalDirs.add(it) }

      while (stack.isNotEmpty()) {
        currentCoroutineContext().ensureActive()
        val frame = stack.peek() ?: break
        val dir = frame.dir

        if (!frame.visitedChildren) {
          frame.visitedChildren = true
          scannedDirs++
          val children = runCatching { dir.listFiles() }.getOrNull()
          if (children != null) {
            for (child in children) {
              if (isSymlinkSafe(child)) continue
              if (child.isDirectory) {
                val canonical = runCatching { child.canonicalPath }.getOrNull()
                if (canonical != null && visitedCanonicalDirs.add(canonical)) {
                  stack.push(WalkFrame(child))
                }
              } else if (child.isFile) {
                scannedFiles++
                val size = child.length().coerceAtLeast(0L)
                allRegularFiles.add(child)

                val kind = Formatters.classifyFileKind(child.name)
                if (size >= largeFileThresholdBytes) {
                  largeFiles.add(
                    CleanableFile(
                      path = child.absolutePath,
                      name = child.name,
                      parentPath = dir.absolutePath,
                      sizeBytes = size,
                      lastModified = child.lastModified(),
                      isDirectory = false,
                      category = null,
                      kind = kind,
                    ),
                  )
                }

                val classified = SafetyRules.classifyJunk(child, rootPath, nowMs)
                if (classified != null) {
                  val (category, baseTag) = classified
                  val tag = if (category == JunkCategory.APK_INSTALLERS) {
                    apkInspector(child) ?: baseTag ?: "安装包"
                  } else {
                    baseTag
                  }
                  junkBuckets.getValue(category).add(
                    CleanableFile(
                      path = child.absolutePath,
                      name = child.name,
                      parentPath = dir.absolutePath,
                      sizeBytes = size,
                      lastModified = child.lastModified(),
                      isDirectory = false,
                      category = category,
                      kind = kind,
                      tag = tag,
                    ),
                  )
                  foundJunkBytes += size
                }

                val nowReport = System.currentTimeMillis()
                if (scannedFiles % 80 == 0 || nowReport - lastReportTime >= 90L) {
                  lastReportTime = nowReport
                  onProgress(
                    ScanProgress(
                      phase = ScanPhase.WALKING_STORAGE,
                      scannedFiles = scannedFiles,
                      scannedDirs = scannedDirs,
                      currentPath = Formatters.shortDisplayPath(dir.absolutePath, rootPath),
                      foundJunkBytes = foundJunkBytes,
                    ),
                  )
                }
              }
            }
          }
        } else {
          // Post-order: aggregate exact subtree size and detect empty folders!
          stack.pop()
          val children = runCatching { dir.listFiles() }.getOrNull()
          var subtreeBytes = 0L
          var subtreeFileCount = 0
          var hasAnyChildEntry = false

          if (children != null) {
            for (child in children) {
              if (isSymlinkSafe(child)) continue
              hasAnyChildEntry = true
              if (child.isDirectory) {
                subtreeBytes += dirSizes[child.absolutePath] ?: 0L
                subtreeFileCount += dirFileCounts[child.absolutePath] ?: 0
              } else if (child.isFile) {
                subtreeBytes += child.length().coerceAtLeast(0L)
                subtreeFileCount += 1
              }
            }
          }

          dirSizes[dir.absolutePath] = subtreeBytes
          dirFileCounts[dir.absolutePath] = subtreeFileCount

          // 目录本身完全为空，或者其子目录全部为空目录（总文件数为 0）且不在保护列表
          if ((!hasAnyChildEntry || subtreeFileCount == 0) && SafetyRules.isCleanableEmptyDir(dir, rootPath)) {
            junkBuckets.getValue(JunkCategory.EMPTY_FOLDERS).add(
              CleanableFile(
                path = dir.absolutePath,
                name = dir.name,
                parentPath = dir.parent ?: rootPath,
                sizeBytes = 0L,
                lastModified = dir.lastModified(),
                isDirectory = true,
                category = JunkCategory.EMPTY_FOLDERS,
                tag = "空目录",
              ),
            )
          }
        }
      }
    }

    onProgress(
      ScanProgress(
        phase = ScanPhase.HASHING_DUPLICATES,
        scannedFiles = scannedFiles,
        scannedDirs = scannedDirs,
        currentPath = "正在计算文件指纹…",
        foundJunkBytes = foundJunkBytes,
      ),
    )

    val duplicateGroups = duplicateEngine.findDuplicates(
      candidateFiles = allRegularFiles,
      rootPath = rootPath,
      onProgress = { done, total ->
        onProgress(
          ScanProgress(
            phase = ScanPhase.HASHING_DUPLICATES,
            scannedFiles = scannedFiles,
            scannedDirs = scannedDirs,
            currentPath = "正在比对候选文件 ($done / $total)",
            foundJunkBytes = foundJunkBytes,
          ),
        )
      },
    )

    val junkGroups = JunkCategory.entries.map { category ->
      val sortedItems = junkBuckets.getValue(category)
        .sortedWith(compareByDescending<CleanableFile> { it.sizeBytes }.thenBy { it.path })
      JunkGroup(category = category, items = sortedItems)
    }

    val sortedLargeFiles = largeFiles.sortedByDescending { it.sizeBytes }
    val totalScannedBytes = dirSizes[rootPath] ?: allRegularFiles.sumOf { it.length().coerceAtLeast(0L) }
    val durationMs = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)

    onProgress(
      ScanProgress(
        phase = ScanPhase.DONE,
        scannedFiles = scannedFiles,
        scannedDirs = scannedDirs,
        currentPath = "",
        foundJunkBytes = foundJunkBytes,
      ),
    )

    return ScanResult(
      rootPath = rootPath,
      junkGroups = junkGroups,
      largeFiles = sortedLargeFiles,
      duplicateGroups = duplicateGroups,
      directorySizes = dirSizes,
      directoryFileCounts = dirFileCounts,
      totalScannedFiles = scannedFiles,
      totalScannedBytes = totalScannedBytes,
      durationMs = durationMs,
    )
  }

  /**
   * 列出指定目录的子项（文件夹 + 文件），利用单遍扫描已缓存的目录体积瞬间排序返回。
   */
  fun listFolderEntries(
    directory: File,
    directorySizes: Map<String, Long>,
    directoryFileCounts: Map<String, Int>,
  ): List<FolderEntry> {
    if (!directory.exists() || !directory.isDirectory) return emptyList()
    val children = runCatching { directory.listFiles() }.getOrNull() ?: return emptyList()
    return children
      .asSequence()
      .filterNot { isSymlinkSafe(it) }
      .map { child ->
        if (child.isDirectory) {
          FolderEntry(
            path = child.absolutePath,
            name = child.name,
            sizeBytes = directorySizes[child.absolutePath] ?: 0L,
            fileCount = directoryFileCounts[child.absolutePath] ?: 0,
            isDirectory = true,
            lastModified = child.lastModified(),
          )
        } else {
          FolderEntry(
            path = child.absolutePath,
            name = child.name,
            sizeBytes = child.length().coerceAtLeast(0L),
            fileCount = 1,
            isDirectory = false,
            lastModified = child.lastModified(),
            kind = Formatters.classifyFileKind(child.name),
          )
        }
      }
      .sortedWith(compareByDescending<FolderEntry> { it.sizeBytes }.thenBy { it.name.lowercase() })
      .toList()
  }

  /**
   * 安全批量删除：
   * - 校验每个路径必须位于 rootDir 内部，防止越界删除
   * - 先删普通文件，再按路径深度从深到浅删除空目录
   * - 非空目录绝不暴力递归删除，防止误删用户未审阅文件
   */
  suspend fun deleteFiles(
    paths: Collection<String>,
    rootDir: File,
  ): CleanOutcome {
    val canonicalRoot = runCatching { rootDir.canonicalPath }.getOrElse { rootDir.absolutePath }
    val uniqueTargets = paths
      .distinct()
      .map { File(it) }
      .sortedWith(
        compareBy<File> { it.isDirectory } // 文件在前，目录在后
          .thenByDescending { it.absolutePath.length }, // 深层空目录先删
      )

    var deletedCount = 0
    var failedCount = 0
    var freedBytes = 0L
    val deletedPaths = mutableListOf<String>()
    val failedPaths = mutableListOf<String>()

    for (target in uniqueTargets) {
      currentCoroutineContext().ensureActive()
      val canonicalTarget = runCatching { target.canonicalPath }.getOrNull()
      if (canonicalTarget == null || !isInsideRoot(canonicalTarget, canonicalRoot)) {
        failedCount++
        failedPaths.add(target.absolutePath)
        continue
      }
      if (!target.exists()) {
        continue
      }
      val sizeBefore = if (target.isFile) target.length().coerceAtLeast(0L) else 0L
      val deleted = if (target.isDirectory) {
        // 仅当目录为空时才允许删除，绝不盲目递归删除非空文件夹
        val list = runCatching { target.list() }.getOrNull()
        if (list != null && list.isEmpty()) target.delete() else false
      } else {
        target.delete()
      }
      if (deleted) {
        deletedCount++
        freedBytes += sizeBefore
        deletedPaths.add(target.absolutePath)
      } else {
        failedCount++
        failedPaths.add(target.absolutePath)
      }
    }

    return CleanOutcome(
      deletedCount = deletedCount,
      failedCount = failedCount,
      freedBytes = freedBytes,
      deletedPaths = deletedPaths,
      failedPaths = failedPaths,
    )
  }

  private fun isInsideRoot(canonicalTarget: String, canonicalRoot: String): Boolean {
    val rootNorm = canonicalRoot.trimEnd(File.separatorChar)
    if (canonicalTarget == rootNorm) return false
    return canonicalTarget.startsWith(rootNorm + File.separatorChar)
  }

  private fun isSymlinkSafe(file: File): Boolean {
    return runCatching { Files.isSymbolicLink(file.toPath()) }.getOrDefault(false)
  }
}
