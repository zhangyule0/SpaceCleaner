package com.zyl.spacecleaner.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.zyl.spacecleaner.ui.components.AppIcons
import com.zyl.spacecleaner.ui.components.ConfirmDeleteDialog
import com.zyl.spacecleaner.ui.screens.AnalyzerScreen
import com.zyl.spacecleaner.ui.screens.DuplicatesScreen
import com.zyl.spacecleaner.ui.screens.HomeCleanerScreen
import com.zyl.spacecleaner.ui.screens.LargeFilesScreen

@Composable
fun SpaceCleanerApp(
  viewModel: CleanerViewModel = viewModel(),
) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val context = LocalContext.current
  val snackbarHostState = remember { SnackbarHostState() }

  // Android 8~10 运行时存储权限申请器
  val legacyPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestMultiplePermissions(),
  ) {
    viewModel.refreshSystemState(autoScanIfFirstGrant = true)
  }

  val requestStoragePermission: () -> Unit = {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      runCatching {
        context.startActivity(viewModel.bridge.createAllFilesPermissionIntent())
      }.onFailure {
        runCatching {
          context.startActivity(viewModel.bridge.createFallbackAllFilesIntent())
        }
      }
    } else {
      legacyPermissionLauncher.launch(
        arrayOf(
          Manifest.permission.READ_EXTERNAL_STORAGE,
          Manifest.permission.WRITE_EXTERNAL_STORAGE,
        ),
      )
    }
  }

  // 从系统设置页返回时自动刷新权限和剩余空间，首次授权后自动开始扫描
  LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
    viewModel.refreshSystemState(autoScanIfFirstGrant = true)
  }

  LaunchedEffect(state.snackbarMessage) {
    val msg = state.snackbarMessage
    if (msg != null) {
      snackbarHostState.showSnackbar(msg)
      viewModel.consumeSnackbar()
    }
  }

  // 在目录分析子文件夹内按系统返回键时返回上一级目录
  val rootPath = state.scanResult?.rootPath ?: state.storageOverview.rootPath
  BackHandler(
    enabled = state.activeTab == CleanerTab.ANALYZER &&
      state.analyzerSubTab == AnalyzerSubTab.FOLDERS &&
      state.currentFolderPath.isNotEmpty() &&
      state.currentFolderPath != rootPath,
  ) {
    viewModel.navigateFolderUp()
  }

  Scaffold(
    modifier = Modifier.fillMaxSize(),
    containerColor = MaterialTheme.colorScheme.background,
    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    bottomBar = {
      NavigationBar {
        CleanerTab.entries.forEach { tab ->
          val icon = when (tab) {
            CleanerTab.HOME -> AppIcons.CleanSparkle
            CleanerTab.LARGE_FILES -> AppIcons.LargeFiles
            CleanerTab.DUPLICATES -> AppIcons.Duplicates
            CleanerTab.ANALYZER -> AppIcons.FolderTree
          }
          NavigationBarItem(
            selected = state.activeTab == tab,
            onClick = { viewModel.selectTab(tab) },
            icon = {
              Icon(
                imageVector = icon,
                contentDescription = tab.label,
                modifier = Modifier.size(22.dp),
              )
            },
            label = { Text(tab.label) },
          )
        }
      }
    },
  ) { innerPadding ->
    Box(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding),
    ) {
      when (state.activeTab) {
        CleanerTab.HOME -> HomeCleanerScreen(
          state = state,
          onRequestStoragePermission = requestStoragePermission,
          onStartScan = viewModel::startFullScan,
          onCancelScan = viewModel::cancelScan,
          onOpenSystemStorage = {
            runCatching { context.startActivity(viewModel.bridge.createSystemStorageIntent()) }
          },
          onJumpToTab = { tab, subTab ->
            if (subTab != null) viewModel.selectAnalyzerSubTab(subTab)
            viewModel.selectTab(tab)
          },
          onToggleCategoryExpand = viewModel::toggleCategoryExpand,
          onToggleCategorySelectAll = viewModel::toggleCategorySelectAll,
          onToggleJunkItem = viewModel::toggleJunkItem,
          onPreviewFile = viewModel::openFileDirectly,
          onLocateFile = { path -> viewModel.locateFileInOriginalFolder(path) },
          onRequestDeleteJunk = viewModel::requestDeleteJunk,
        )

        CleanerTab.LARGE_FILES -> LargeFilesScreen(
          state = state,
          onStartScan = {
            if (state.hasStoragePermission) viewModel.startFullScan() else requestStoragePermission()
          },
          onSetMinMb = viewModel::setLargeFileMinMb,
          onSetKindFilter = viewModel::setLargeFileKindFilter,
          onToggleSelect = viewModel::toggleLargeFileSelection,
          onPreviewFile = viewModel::openFileDirectly,
          onLocateFile = { path -> viewModel.locateFileInOriginalFolder(path) },
          onRequestDelete = viewModel::requestDeleteLargeFiles,
        )

        CleanerTab.DUPLICATES -> DuplicatesScreen(
          state = state,
          onStartScan = {
            if (state.hasStoragePermission) viewModel.startFullScan() else requestStoragePermission()
          },
          onSelectAllRedundant = viewModel::selectAllRedundantDuplicates,
          onClearSelection = viewModel::clearDuplicateSelection,
          onToggleSelect = viewModel::toggleDuplicateSelection,
          onPreviewFile = viewModel::openFileDirectly,
          onLocateFile = { path -> viewModel.locateFileInOriginalFolder(path) },
          onRequestDelete = viewModel::requestDeleteDuplicates,
        )

        CleanerTab.ANALYZER -> AnalyzerScreen(
          state = state,
          onSelectSubTab = viewModel::selectAnalyzerSubTab,
          onStartScan = {
            if (state.hasStoragePermission) viewModel.startFullScan() else requestStoragePermission()
          },
          onOpenFolder = { path -> viewModel.openFolder(path) },
          onNavigateUp = { viewModel.navigateFolderUp() },
          onToggleFolderFile = viewModel::toggleFolderFileSelection,
          onPreviewFile = viewModel::openFileDirectly,
          onOpenFolderInSystem = viewModel::openCurrentFolderInSystemManager,
          onRequestDeleteFolderFiles = viewModel::requestDeleteFolderFiles,
          onRequestUsagePermission = {
            runCatching { context.startActivity(viewModel.bridge.createUsageAccessIntent()) }
          },
          onRefreshApps = viewModel::loadAppStorage,
          onOpenAppDetails = { pkg ->
            runCatching { context.startActivity(viewModel.bridge.createAppDetailsIntent(pkg)) }
          },
        )
      }
    }
  }

  val pending = state.pendingDelete
  if (pending != null) {
    ConfirmDeleteDialog(
      request = pending,
      onConfirm = viewModel::confirmDelete,
      onDismiss = viewModel::dismissDeleteDialog,
    )
  }
}
