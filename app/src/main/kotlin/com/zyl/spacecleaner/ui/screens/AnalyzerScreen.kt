package com.zyl.spacecleaner.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zyl.spacecleaner.model.AppStorageInfo
import com.zyl.spacecleaner.model.FolderEntry
import com.zyl.spacecleaner.ui.AnalyzerSubTab
import com.zyl.spacecleaner.ui.CleanerUiState
import com.zyl.spacecleaner.ui.components.AppIcons
import com.zyl.spacecleaner.ui.components.EmptyScanStateCard
import com.zyl.spacecleaner.ui.components.PermissionBannerCard
import com.zyl.spacecleaner.ui.components.SmallTagPill
import com.zyl.spacecleaner.ui.components.StickyCleanBar
import com.zyl.spacecleaner.ui.components.iconForFileKind
import com.zyl.spacecleaner.util.Formatters

@Composable
fun AnalyzerScreen(
  state: CleanerUiState,
  onSelectSubTab: (AnalyzerSubTab) -> Unit,
  onStartScan: () -> Unit,
  onOpenFolder: (String) -> Unit,
  onNavigateUp: () -> Unit,
  onToggleFolderFile: (String) -> Unit,
  onPreviewFile: (String) -> Unit,
  onOpenFolderInSystem: () -> Unit,
  onRequestDeleteFolderFiles: () -> Unit,
  onRequestUsagePermission: () -> Unit,
  onRefreshApps: () -> Unit,
  onOpenAppDetails: (String) -> Unit,
) {
  Column(modifier = Modifier.fillMaxSize()) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
      Text(text = "空间占比分析", style = MaterialTheme.typography.headlineMedium)
      Spacer(modifier = Modifier.height(10.dp))
      SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        AnalyzerSubTab.entries.forEachIndexed { index, subTab ->
          SegmentedButton(
            selected = state.analyzerSubTab == subTab,
            onClick = { onSelectSubTab(subTab) },
            shape = SegmentedButtonDefaults.itemShape(
              index = index,
              count = AnalyzerSubTab.entries.size,
            ),
          ) {
            Text(subTab.label)
          }
        }
      }
    }

    when (state.analyzerSubTab) {
      AnalyzerSubTab.FOLDERS -> FolderExplorerContent(
        state = state,
        onStartScan = onStartScan,
        onOpenFolder = onOpenFolder,
        onNavigateUp = onNavigateUp,
        onToggleFolderFile = onToggleFolderFile,
        onPreviewFile = onPreviewFile,
        onOpenFolderInSystem = onOpenFolderInSystem,
        onRequestDelete = onRequestDeleteFolderFiles,
      )
      AnalyzerSubTab.APPS -> AppCacheAssistantContent(
        state = state,
        onRequestUsagePermission = onRequestUsagePermission,
        onRefreshApps = onRefreshApps,
        onOpenAppDetails = onOpenAppDetails,
      )
    }
  }
}

@Composable
private fun FolderExplorerContent(
  state: CleanerUiState,
  onStartScan: () -> Unit,
  onOpenFolder: (String) -> Unit,
  onNavigateUp: () -> Unit,
  onToggleFolderFile: (String) -> Unit,
  onPreviewFile: (String) -> Unit,
  onOpenFolderInSystem: () -> Unit,
  onRequestDelete: () -> Unit,
) {
  val scanResult = state.scanResult
  if (scanResult == null && state.folderEntries.isEmpty()) {
    EmptyScanStateCard(
      icon = AppIcons.FolderTree,
      title = "逐层透视手机空间去向",
      subtitle = "完成扫描后，这里会像电脑 TreeSize 一样按体积从大到小列出每个文件夹，支持逐级点进去揪出隐藏的空间大户。",
      buttonText = "立即扫描",
      onButtonClick = onStartScan,
    )
    return
  }

  val rootPath = scanResult?.rootPath ?: state.storageOverview.rootPath
  val isAtRoot = state.currentFolderPath == rootPath || state.currentFolderPath.isEmpty()
  val currentDirTotal = (scanResult?.directorySizes?.get(state.currentFolderPath)
    ?: state.folderEntries.sumOf { it.sizeBytes }).coerceAtLeast(1L)
  val selectedFiles = state.folderEntries.filter { !it.isDirectory && it.path in state.selectedFolderFilePaths }
  val listState = rememberLazyListState()

  LaunchedEffect(state.highlightedFilePath, state.locateTriggerId, state.folderEntries) {
    val target = state.highlightedFilePath ?: return@LaunchedEffect
    val idx = state.folderEntries.indexOfFirst { it.path == target }
    if (idx >= 0) {
      listState.animateScrollToItem(idx)
    }
  }

  Column(modifier = Modifier.fillMaxSize()) {
    // 当前路径栏 + 一键调用系统文件管理打开此目录
    Card(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 4.dp),
      shape = RoundedCornerShape(14.dp),
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        if (!isAtRoot) {
          IconButton(onClick = onNavigateUp, modifier = Modifier.size(34.dp)) {
            Icon(
              imageVector = AppIcons.ArrowBack,
              contentDescription = "返回上级",
              modifier = Modifier.size(20.dp),
            )
          }
          Spacer(modifier = Modifier.width(4.dp))
        } else {
          Spacer(modifier = Modifier.width(8.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = Formatters.shortDisplayPath(state.currentFolderPath, rootPath),
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          val dirTotalDisplay = scanResult?.directorySizes?.get(state.currentFolderPath)
            ?: state.folderEntries.sumOf { it.sizeBytes }
          Text(
            text = "当前目录共 ${Formatters.formatBytes(dirTotalDisplay)} · ${state.folderEntries.size} 项（点击文件直开）",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Spacer(modifier = Modifier.width(6.dp))
        OutlinedButton(
          onClick = onOpenFolderInSystem,
          shape = RoundedCornerShape(10.dp),
          contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
        ) {
          Icon(
            imageVector = AppIcons.OpenExternal,
            contentDescription = null,
            modifier = Modifier.size(14.dp),
          )
          Spacer(modifier = Modifier.width(4.dp))
          Text("系统打开", style = MaterialTheme.typography.labelSmall)
        }
      }
    }

    LazyColumn(
      state = listState,
      modifier = Modifier.weight(1f),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      items(items = state.folderEntries, key = { it.path }) { entry ->
        val share = (entry.sizeBytes.toDouble() / currentDirTotal.toDouble()).toFloat().coerceIn(0f, 1f)
        FolderEntryCard(
          entry = entry,
          share = share,
          checked = !entry.isDirectory && entry.path in state.selectedFolderFilePaths,
          isHighlighted = entry.path == state.highlightedFilePath,
          onToggleSelect = { onToggleFolderFile(entry.path) },
          onPrimaryClick = {
            if (entry.isDirectory) onOpenFolder(entry.path)
            else onPreviewFile(entry.path)
          },
        )
      }
      item { Spacer(modifier = Modifier.height(8.dp)) }
    }

    if (selectedFiles.isNotEmpty()) {
      StickyCleanBar(
        selectedCount = selectedFiles.size,
        selectedBytes = selectedFiles.sumOf { it.sizeBytes },
        actionLabel = "删除文件",
        isDeleting = state.isDeleting,
        onAction = onRequestDelete,
      )
    }
  }
}

@Composable
private fun FolderEntryCard(
  entry: FolderEntry,
  share: Float,
  checked: Boolean,
  isHighlighted: Boolean,
  onToggleSelect: () -> Unit,
  onPrimaryClick: () -> Unit,
) {
  Card(
    modifier = Modifier
      .fillMaxWidth()
      .clickable(onClick = onPrimaryClick),
    shape = RoundedCornerShape(14.dp),
    border = if (isHighlighted) BorderStroke(1.8.dp, MaterialTheme.colorScheme.primary) else null,
    colors = CardDefaults.cardColors(
      containerColor = if (isHighlighted) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
      } else {
        MaterialTheme.colorScheme.surfaceContainerLowest
      },
    ),
  ) {
    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        if (!entry.isDirectory) {
          Checkbox(
            checked = checked,
            onCheckedChange = { onToggleSelect() },
            modifier = Modifier.size(34.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
        }
        Icon(
          imageVector = if (entry.isDirectory) AppIcons.FolderTree else iconForFileKind(entry.kind),
          contentDescription = null,
          tint = if (entry.isDirectory) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
          modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
              text = entry.name,
              style = MaterialTheme.typography.titleSmall,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f, fill = false),
            )
            if (isHighlighted) {
              Spacer(modifier = Modifier.width(6.dp))
              SmallTagPill(
                text = "当前定位",
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
              )
            }
          }
          Text(
            text = if (entry.isDirectory) "${entry.fileCount} 个文件" else "${entry.kind.label} · ${Formatters.formatRelativeTime(entry.lastModified)}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = Formatters.formatBytes(entry.sizeBytes),
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.primary,
        )
        Spacer(modifier = Modifier.width(4.dp))
        Icon(
          imageVector = if (entry.isDirectory) AppIcons.ChevronRight else AppIcons.OpenExternal,
          contentDescription = if (entry.isDirectory) "进入目录" else "直接打开",
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(16.dp),
        )
      }
      Spacer(modifier = Modifier.height(6.dp))
      LinearProgressIndicator(
        progress = { share },
        modifier = Modifier
          .fillMaxWidth()
          .height(5.dp)
          .clip(RoundedCornerShape(3.dp)),
      )
    }
  }
}

@Composable
private fun AppCacheAssistantContent(
  state: CleanerUiState,
  onRequestUsagePermission: () -> Unit,
  onRefreshApps: () -> Unit,
  onOpenAppDetails: (String) -> Unit,
) {
  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    if (!state.hasUsagePermission) {
      item(key = "usage_perm") {
        PermissionBannerCard(
          title = "开启“使用情况访问权限”查看精确缓存大小",
          description = "未 Root 的安卓系统不允许第三方 App 直接清空其他应用的私有缓存；开启此权限后可精确按缓存从大到小排序，点击右侧按钮一键直达系统「清除缓存」页面。",
          buttonText = "去开启使用情况权限",
          onAction = onRequestUsagePermission,
        )
      }
    } else {
      item(key = "apps_summary") {
        val totalCache = state.appStorageList.sumOf { it.cacheBytes }
        Card(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(16.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "用户应用可清缓存合计 ${Formatters.formatBytes(totalCache)}",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
              )
              Text(
                text = "点击任意应用「去清缓存」直达系统设置页",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
              )
            }
            OutlinedButton(
              onClick = onRefreshApps,
              shape = RoundedCornerShape(10.dp),
              contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
            ) {
              Text("刷新", style = MaterialTheme.typography.labelMedium)
            }
          }
        }
      }
    }

    if (state.isLoadingApps) {
      item(key = "loading_apps") {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 32.dp),
          horizontalArrangement = Arrangement.Center,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
          Spacer(modifier = Modifier.width(10.dp))
          Text("正在读取各应用缓存占用…")
        }
      }
    } else {
      items(items = state.appStorageList, key = { it.packageName }) { app ->
        AppStorageCard(
          app = app,
          onOpenDetails = { onOpenAppDetails(app.packageName) },
        )
      }
    }

    item { Spacer(modifier = Modifier.height(12.dp)) }
  }
}

@Composable
private fun AppStorageCard(
  app: AppStorageInfo,
  onOpenDetails: () -> Unit,
) {
  Card(
    modifier = Modifier
      .fillMaxWidth()
      .clickable(onClick = onOpenDetails),
    shape = RoundedCornerShape(16.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 14.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = app.appName,
          style = MaterialTheme.typography.titleSmall,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(2.dp))
        if (app.hasExactStats) {
          Text(
            text = "缓存 ${Formatters.formatBytes(app.cacheBytes)} · 数据 ${Formatters.formatBytes(app.dataBytes)} · 本体 ${Formatters.formatBytes(app.appBytes)}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        } else {
          Text(
            text = app.packageName,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
      Spacer(modifier = Modifier.width(10.dp))
      OutlinedButton(
        onClick = onOpenDetails,
        shape = RoundedCornerShape(10.dp),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
      ) {
        Text(
          text = if (app.hasExactStats && app.cacheBytes > 0L) "清 ${Formatters.formatBytes(app.cacheBytes)}" else "去清缓存",
          style = MaterialTheme.typography.labelMedium,
        )
      }
    }
  }
}
