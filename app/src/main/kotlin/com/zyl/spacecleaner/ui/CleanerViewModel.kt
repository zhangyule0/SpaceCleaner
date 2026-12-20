package com.zyl.spacecleaner.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.zyl.spacecleaner.data.AndroidStorageBridge
import com.zyl.spacecleaner.engine.StorageScanner
import com.zyl.spacecleaner.model.AppStorageInfo
import com.zyl.spacecleaner.model.FileKind
import com.zyl.spacecleaner.model.FolderEntry
import com.zyl.spacecleaner.model.JunkCategory
import com.zyl.spacecleaner.model.ScanPhase
import com.zyl.spacecleaner.model.ScanProgress
import com.zyl.spacecleaner.model.ScanResult
import com.zyl.spacecleaner.model.StorageOverview
import com.zyl.spacecleaner.util.Formatters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

enum class CleanerTab(val label: String) {
  HOME("清理"),
  LARGE_FILES("大文件"),
  DUPLICATES("重复项"),
  ANALYZER("空间"),
}

enum class AnalyzerSubTab(val label: String) {
  FOLDERS("目录占比"),
  APPS("应用缓存"),
}

data class PendingDeleteRequest(
  val title: String,
  val paths: List<String>,
  val estimatedBytes: Long,
  val sourceTab: CleanerTab,
)

data class CleanerUiState(
  val activeTab: CleanerTab = CleanerTab.HOME,
  val analyzerSubTab: AnalyzerSubTab = AnalyzerSubTab.FOLDERS,
  val storageOverview: StorageOverview = StorageOverview(0L, 0L, 0L, ""),
  val hasStoragePermission: Boolean = false,
  val hasUsagePermission: Boolean = false,
  val isScanning: Boolean = false,
  val scanProgress: ScanProgress = ScanProgress(),
  val scanResult: ScanResult? = null,
  val selectedJunkPaths: Set<String> = emptySet(),
  val expandedJunkCategories: Set<JunkCategory> = setOf(JunkCategory.TEMP_AND_LOGS, JunkCategory.APK_INSTALLERS),
  val largeFileMinMb: Int = 10,
  val largeFileKindFilter: FileKind? = null,
  val selectedLargePaths: Set<String> = emptySet(),
  val selectedDuplicatePaths: Set<String> = emptySet(),
  val currentFolderPath: String = "",
  val folderEntries: List<FolderEntry> = emptyList(),
  val selectedFolderFilePaths: Set<String> = emptySet(),
  val highlightedFilePath: String? = null,
  val locateTriggerId: Int = 0,
  val appStorageList: List<AppStorageInfo> = emptyList(),
  val isLoadingApps: Boolean = false,
  val pendingDelete: PendingDeleteRequest? = null,
  val isDeleting: Boolean = false,
  val snackbarMessage: String? = null,
  val cumulativeFreedBytes: Long = 0L,
  val lastScanTimeMs: Long = 0L,
)

class CleanerViewModel(application: Application) : AndroidViewModel(application) {
  val bridge = AndroidStorageBridge(application.applicationContext)
  private val scanner = StorageScanner(
    apkInspector = { file -> bridge.inspectApkStatus(file) },
  )

  private val _uiState = MutableStateFlow(
    CleanerUiState(
      storageOverview = bridge.getStorageOverview(),
      hasStoragePermission = bridge.hasStoragePermission(),
      hasUsagePermission = bridge.hasUsageStatsPermission(),
      currentFolderPath = bridge.getExternalRootDir().absolutePath,
      cumulativeFreedBytes = bridge.getCumulativeFreedBytes(),
      lastScanTimeMs = bridge.getLastScanTimeMs(),
    ),
  )
  val uiState: StateFlow<CleanerUiState> = _uiState.asStateFlow()

  private var scanJob: Job? = null
  private var appLoadJob: Job? = null

  fun refreshSystemState(autoScanIfFirstGrant: Boolean = false) {
    val prevGranted = _uiState.value.hasStoragePermission
    val nowGranted = bridge.hasStoragePermission()
    val usageGranted = bridge.hasUsageStatsPermission()
    val overview = bridge.getStorageOverview()

    _uiState.update { state ->
      state.copy(
        storageOverview = overview,
        hasStoragePermission = nowGranted,
        hasUsagePermission = usageGranted,
        currentFolderPath = state.currentFolderPath.ifEmpty { overview.rootPath },
      )
    }

    if (autoScanIfFirstGrant && !prevGranted && nowGranted && _uiState.value.scanResult == null && !_uiState.value.isScanning) {
      startFullScan()
    }
    if (usageGranted && _uiState.value.activeTab == CleanerTab.ANALYZER && _uiState.value.analyzerSubTab == AnalyzerSubTab.APPS) {
      loadAppStorage()
    }
  }

  fun selectTab(tab: CleanerTab) {
    _uiState.update { it.copy(activeTab = tab) }
    if (tab == CleanerTab.ANALYZER && _uiState.value.analyzerSubTab == AnalyzerSubTab.APPS && _uiState.value.appStorageList.isEmpty()) {
      loadAppStorage()
    }
  }

  fun selectAnalyzerSubTab(subTab: AnalyzerSubTab) {
    _uiState.update { it.copy(analyzerSubTab = subTab) }
    if (subTab == AnalyzerSubTab.APPS) {
      loadAppStorage()
    }
  }

  fun startFullScan() {
    if (!_uiState.value.hasStoragePermission) {
      _uiState.update { it.copy(snackbarMessage = "请先授予存储文件访问权限，才能进行全盘扫描") }
      return
    }
    scanJob?.cancel()
    scanJob = viewModelScope.launch {
      val rootDir = bridge.getExternalRootDir()
      _uiState.update {
        it.copy(
          isScanning = true,
          scanProgress = ScanProgress(phase = ScanPhase.WALKING_STORAGE, currentPath = "正在启动扫描…"),
        )
      }

      try {
        val result = withContext(Dispatchers.IO) {
          scanner.scan(rootDir = rootDir) { progress ->
            _uiState.update { it.copy(scanProgress = progress) }
          }
        }

        val defaultSelectedJunk = result.junkGroups
          .filter { it.category.defaultSelected }
          .flatMap { it.items }
          .map { it.path }
          .toSet()

        val rootEntries = withContext(Dispatchers.IO) {
          scanner.listFolderEntries(rootDir, result.directorySizes, result.directoryFileCounts)
        }

        val now = System.currentTimeMillis()
        bridge.setLastScanTimeMs(now)
        val refreshedOverview = bridge.getStorageOverview()

        _uiState.update { state ->
          state.copy(
            isScanning = false,
            storageOverview = refreshedOverview,
            scanResult = result,
            selectedJunkPaths = defaultSelectedJunk,
            selectedLargePaths = emptySet(),
            selectedDuplicatePaths = emptySet(),
            selectedFolderFilePaths = emptySet(),
            currentFolderPath = rootDir.absolutePath,
            folderEntries = rootEntries,
            lastScanTimeMs = now,
            snackbarMessage = "扫描完成：共扫描 ${result.totalScannedFiles} 个文件，发现可安全清理 ${Formatters.formatBytes(result.safeJunkBytes)}",
          )
        }
      } catch (e: kotlinx.coroutines.CancellationException) {
        _uiState.update {
          it.copy(
            isScanning = false,
            scanProgress = ScanProgress(phase = ScanPhase.IDLE),
            snackbarMessage = "已停止扫描",
          )
        }
      } catch (e: Exception) {
        _uiState.update {
          it.copy(
            isScanning = false,
            scanProgress = ScanProgress(phase = ScanPhase.IDLE),
            snackbarMessage = "扫描遇到异常：${e.message ?: "请重试"}",
          )
        }
      }
    }
  }

  fun cancelScan() {
    scanJob?.cancel()
  }

  fun loadAppStorage() {
    if (_uiState.value.isLoadingApps) return
    appLoadJob?.cancel()
    appLoadJob = viewModelScope.launch {
      _uiState.update { it.copy(isLoadingApps = true, hasUsagePermission = bridge.hasUsageStatsPermission()) }
      val apps = withContext(Dispatchers.IO) {
        bridge.scanInstalledAppStorage()
      }
      _uiState.update { it.copy(isLoadingApps = false, appStorageList = apps) }
    }
  }

  // --- Junk selection ---
  fun toggleCategoryExpand(category: JunkCategory) {
    _uiState.update { state ->
      val next = state.expandedJunkCategories.toMutableSet()
      if (!next.add(category)) next.remove(category)
      state.copy(expandedJunkCategories = next)
    }
  }

  fun toggleCategorySelectAll(category: JunkCategory) {
    val group = _uiState.value.scanResult?.junkGroups?.firstOrNull { it.category == category } ?: return
    val groupPaths = group.items.map { it.path }.toSet()
    _uiState.update { state ->
      val allSelected = groupPaths.isNotEmpty() && groupPaths.all { it in state.selectedJunkPaths }
      val next = state.selectedJunkPaths.toMutableSet()
      if (allSelected) next.removeAll(groupPaths) else next.addAll(groupPaths)
      state.copy(selectedJunkPaths = next)
    }
  }

  fun toggleJunkItem(path: String) {
    _uiState.update { state ->
      val next = state.selectedJunkPaths.toMutableSet()
      if (!next.add(path)) next.remove(path)
      state.copy(selectedJunkPaths = next)
    }
  }

  // --- Large files ---
  fun setLargeFileMinMb(minMb: Int) {
    _uiState.update { it.copy(largeFileMinMb = minMb) }
  }

  fun setLargeFileKindFilter(kind: FileKind?) {
    _uiState.update { it.copy(largeFileKindFilter = kind) }
  }

  fun toggleLargeFileSelection(path: String) {
    _uiState.update { state ->
      val next = state.selectedLargePaths.toMutableSet()
      if (!next.add(path)) next.remove(path)
      state.copy(selectedLargePaths = next)
    }
  }

  // --- Duplicates ---
  fun toggleDuplicateSelection(path: String) {
    _uiState.update { state ->
      val next = state.selectedDuplicatePaths.toMutableSet()
      if (!next.add(path)) next.remove(path)
      state.copy(selectedDuplicatePaths = next)
    }
  }

  fun selectAllRedundantDuplicates() {
    val groups = _uiState.value.scanResult?.duplicateGroups.orEmpty()
    val redundant = groups.flatMap { it.redundantFiles }.map { it.path }.toSet()
    _uiState.update { it.copy(selectedDuplicatePaths = redundant) }
  }

  fun clearDuplicateSelection() {
    _uiState.update { it.copy(selectedDuplicatePaths = emptySet()) }
  }

  // --- Folder Tree Analyzer ---
  fun openFolder(path: String, highlightPath: String? = null) {
    val result = _uiState.value.scanResult
    val dirSizes = result?.directorySizes.orEmpty()
    val dirCounts = result?.directoryFileCounts.orEmpty()
    viewModelScope.launch {
      val entries = withContext(Dispatchers.IO) {
        scanner.listFolderEntries(File(path), dirSizes, dirCounts)
      }
      _uiState.update { state ->
        state.copy(
          currentFolderPath = path,
          folderEntries = entries,
          selectedFolderFilePaths = emptySet(),
          highlightedFilePath = highlightPath,
          locateTriggerId = if (highlightPath != null) state.locateTriggerId + 1 else state.locateTriggerId,
        )
      }
    }
  }

  /**
   * 定位到文件（或空目录）所在的原始文件夹，并在「空间 -> 目录占比」中自动滚动高亮目标项。
   */
  fun locateFileInOriginalFolder(path: String, customHint: String? = null) {
    val target = File(path)
    val rootPath = _uiState.value.scanResult?.rootPath ?: bridge.getExternalRootDir().absolutePath
    val targetDir = when {
      target.parentFile != null && target.parentFile!!.exists() -> target.parentFile!!
      target.exists() && target.isDirectory -> target
      else -> File(rootPath)
    }

    val result = _uiState.value.scanResult
    val dirSizes = result?.directorySizes.orEmpty()
    val dirCounts = result?.directoryFileCounts.orEmpty()

    viewModelScope.launch {
      val entries = withContext(Dispatchers.IO) {
        scanner.listFolderEntries(targetDir, dirSizes, dirCounts)
      }
      val displayDir = Formatters.shortDisplayPath(targetDir.absolutePath, rootPath)
      _uiState.update { state ->
        state.copy(
          activeTab = CleanerTab.ANALYZER,
          analyzerSubTab = AnalyzerSubTab.FOLDERS,
          currentFolderPath = targetDir.absolutePath,
          folderEntries = entries,
          selectedFolderFilePaths = emptySet(),
          highlightedFilePath = if (target.exists()) target.absolutePath else null,
          locateTriggerId = state.locateTriggerId + 1,
          snackbarMessage = customHint ?: "已定位到原目录：$displayDir",
        )
      }
    }
  }

  /**
   * 直接用手机系统文件管理器打开当前浏览的目录。
   */
  fun openCurrentFolderInSystemManager() {
    val path = _uiState.value.currentFolderPath.ifEmpty { bridge.getExternalRootDir().absolutePath }
    val ok = bridge.openFolderInSystemManager(File(path))
    if (!ok) {
      _uiState.update { it.copy(snackbarMessage = "当前系统文件管理不支持外部直达目录，可直接在下方查看或点击打开文件") }
    }
  }

  fun navigateFolderUp(): Boolean {
    val state = _uiState.value
    val root = state.scanResult?.rootPath ?: state.storageOverview.rootPath
    if (state.currentFolderPath.isEmpty() || state.currentFolderPath == root) return false
    val parent = File(state.currentFolderPath).parent ?: return false
    if (!parent.startsWith(root)) {
      openFolder(root)
    } else {
      openFolder(parent)
    }
    return true
  }

  fun toggleFolderFileSelection(path: String) {
    _uiState.update { state ->
      val next = state.selectedFolderFilePaths.toMutableSet()
      if (!next.add(path)) next.remove(path)
      state.copy(selectedFolderFilePaths = next)
    }
  }

  // --- Delete confirmation & execution ---
  fun requestDeleteJunk() {
    val result = _uiState.value.scanResult ?: return
    val selected = _uiState.value.selectedJunkPaths
    if (selected.isEmpty()) return
    val items = result.junkGroups.flatMap { it.items }.filter { it.path in selected }
    val bytes = items.sumOf { it.sizeBytes }
    _uiState.update {
      it.copy(
        pendingDelete = PendingDeleteRequest(
          title = "确认清理 ${items.size} 项文件/空目录？",
          paths = items.map { item -> item.path },
          estimatedBytes = bytes,
          sourceTab = CleanerTab.HOME,
        ),
      )
    }
  }

  fun requestDeleteLargeFiles() {
    val result = _uiState.value.scanResult ?: return
    val selected = _uiState.value.selectedLargePaths
    if (selected.isEmpty()) return
    val items = result.largeFiles.filter { it.path in selected }
    _uiState.update {
      it.copy(
        pendingDelete = PendingDeleteRequest(
          title = "确认永久删除 ${items.size} 个大文件？",
          paths = items.map { item -> item.path },
          estimatedBytes = items.sumOf { item -> item.sizeBytes },
          sourceTab = CleanerTab.LARGE_FILES,
        ),
      )
    }
  }

  fun requestDeleteDuplicates() {
    val result = _uiState.value.scanResult ?: return
    val selected = _uiState.value.selectedDuplicatePaths
    if (selected.isEmpty()) return
    val items = result.duplicateGroups.flatMap { it.files }.filter { it.path in selected }
    _uiState.update {
      it.copy(
        pendingDelete = PendingDeleteRequest(
          title = "确认删除 ${items.size} 个重复副本？",
          paths = items.map { item -> item.path },
          estimatedBytes = items.sumOf { item -> item.sizeBytes },
          sourceTab = CleanerTab.DUPLICATES,
        ),
      )
    }
  }

  fun requestDeleteFolderFiles() {
    val selected = _uiState.value.selectedFolderFilePaths
    if (selected.isEmpty()) return
    val items = _uiState.value.folderEntries.filter { !it.isDirectory && it.path in selected }
    _uiState.update {
      it.copy(
        pendingDelete = PendingDeleteRequest(
          title = "确认删除所选的 ${items.size} 个文件？",
          paths = items.map { item -> item.path },
          estimatedBytes = items.sumOf { item -> item.sizeBytes },
          sourceTab = CleanerTab.ANALYZER,
        ),
      )
    }
  }

  fun dismissDeleteDialog() {
    _uiState.update { it.copy(pendingDelete = null) }
  }

  fun confirmDelete() {
    val request = _uiState.value.pendingDelete ?: return
    _uiState.update { it.copy(pendingDelete = null, isDeleting = true) }

    viewModelScope.launch {
      val rootDir = bridge.getExternalRootDir()
      val outcome = withContext(Dispatchers.IO) {
        scanner.deleteFiles(request.paths, rootDir)
      }

      if (outcome.deletedPaths.isNotEmpty()) {
        bridge.notifyMediaScanner(outcome.deletedPaths)
      }
      val totalCumulative = bridge.addCumulativeFreedBytes(outcome.freedBytes)
      val refreshedOverview = bridge.getStorageOverview()
      val deletedSet = outcome.deletedPaths.toSet()

      val updatedResult = _uiState.value.scanResult?.let { prev ->
        pruneDeletedFromScanResult(prev, deletedSet)
      }
      val updatedFolderEntries = if (updatedResult != null && _uiState.value.currentFolderPath.isNotEmpty()) {
        withContext(Dispatchers.IO) {
          scanner.listFolderEntries(
            File(_uiState.value.currentFolderPath),
            updatedResult.directorySizes,
            updatedResult.directoryFileCounts,
          )
        }
      } else {
        _uiState.value.folderEntries.filterNot { it.path in deletedSet }
      }

      val msg = buildString {
        append("已清理 ${outcome.deletedCount} 项，释放 ${Formatters.formatBytes(outcome.freedBytes)}")
        if (outcome.failedCount > 0) {
          append("（${outcome.failedCount} 项受系统保护未能删除）")
        }
      }

      _uiState.update { state ->
        state.copy(
          isDeleting = false,
          storageOverview = refreshedOverview,
          scanResult = updatedResult,
          selectedJunkPaths = state.selectedJunkPaths - deletedSet,
          selectedLargePaths = state.selectedLargePaths - deletedSet,
          selectedDuplicatePaths = state.selectedDuplicatePaths - deletedSet,
          selectedFolderFilePaths = state.selectedFolderFilePaths - deletedSet,
          folderEntries = updatedFolderEntries,
          cumulativeFreedBytes = totalCumulative,
          snackbarMessage = msg,
        )
      }
    }
  }

  /**
   * 点击文件时直接打开原文件；若为目录或系统无匹配应用可打开，则自动定位到其原始所在目录。
   */
  fun openFileDirectly(path: String) {
    val file = File(path)
    if (!file.exists()) {
      _uiState.update { it.copy(snackbarMessage = "该文件已不存在，可能已被移动或删除") }
      return
    }
    if (file.isDirectory) {
      locateFileInOriginalFolder(path)
      return
    }
    val opened = bridge.openFilePreview(file)
    if (!opened) {
      locateFileInOriginalFolder(
        path = path,
        customHint = "系统暂无可直接打开此格式的应用，已为你定位到原目录",
      )
    }
  }

  fun previewFile(path: String) {
    openFileDirectly(path)
  }

  fun consumeSnackbar() {
    _uiState.update { it.copy(snackbarMessage = null) }
  }

  private fun pruneDeletedFromScanResult(prev: ScanResult, deletedSet: Set<String>): ScanResult {
    if (deletedSet.isEmpty()) return prev

    val removedFileSizes = HashMap<String, Long>()
    prev.junkGroups.flatMap { it.items }.forEach {
      if (it.path in deletedSet && !it.isDirectory) removedFileSizes[it.path] = it.sizeBytes
    }
    prev.largeFiles.forEach {
      if (it.path in deletedSet) removedFileSizes[it.path] = it.sizeBytes
    }
    prev.duplicateGroups.flatMap { it.files }.forEach {
      if (it.path in deletedSet) removedFileSizes[it.path] = it.sizeBytes
    }

    val updatedDirSizes = prev.directorySizes.toMutableMap()
    val updatedDirCounts = prev.directoryFileCounts.toMutableMap()
    for ((deletedPath, size) in removedFileSizes) {
      var parent = File(deletedPath).parent
      while (parent != null && parent.length >= prev.rootPath.length) {
        if (updatedDirSizes.containsKey(parent)) {
          updatedDirSizes[parent] = ((updatedDirSizes[parent] ?: 0L) - size).coerceAtLeast(0L)
          updatedDirCounts[parent] = ((updatedDirCounts[parent] ?: 0) - 1).coerceAtLeast(0)
        }
        if (parent == prev.rootPath) break
        parent = File(parent).parent
      }
    }
    deletedSet.forEach {
      updatedDirSizes.remove(it)
      updatedDirCounts.remove(it)
    }

    val newJunkGroups = prev.junkGroups.map { group ->
      group.copy(items = group.items.filterNot { it.path in deletedSet })
    }
    val newLargeFiles = prev.largeFiles.filterNot { it.path in deletedSet }
    val newDuplicateGroups = prev.duplicateGroups.mapNotNull { group ->
      val remaining = group.files.filterNot { it.path in deletedSet }
      if (remaining.size >= 2) group.copy(files = remaining) else null
    }

    return prev.copy(
      junkGroups = newJunkGroups,
      largeFiles = newLargeFiles,
      duplicateGroups = newDuplicateGroups,
      directorySizes = updatedDirSizes,
      directoryFileCounts = updatedDirCounts,
      totalScannedFiles = (prev.totalScannedFiles - removedFileSizes.size).coerceAtLeast(0),
      totalScannedBytes = (prev.totalScannedBytes - removedFileSizes.values.sum()).coerceAtLeast(0L),
    )
  }
}
