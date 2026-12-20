package com.zyl.spacecleaner.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zyl.spacecleaner.model.CleanableFile
import com.zyl.spacecleaner.model.JunkCategory
import com.zyl.spacecleaner.model.JunkGroup
import com.zyl.spacecleaner.ui.AnalyzerSubTab
import com.zyl.spacecleaner.ui.CleanerTab
import com.zyl.spacecleaner.ui.CleanerUiState
import com.zyl.spacecleaner.ui.components.AppIcons
import com.zyl.spacecleaner.ui.components.PermissionBannerCard
import com.zyl.spacecleaner.ui.components.SmallTagPill
import com.zyl.spacecleaner.ui.components.StickyCleanBar
import com.zyl.spacecleaner.ui.components.StorageRingGauge
import com.zyl.spacecleaner.ui.theme.StatusCritical
import com.zyl.spacecleaner.ui.theme.StatusHealthy
import com.zyl.spacecleaner.ui.theme.StatusWarning
import com.zyl.spacecleaner.util.Formatters

@Composable
fun HomeCleanerScreen(
  state: CleanerUiState,
  onRequestStoragePermission: () -> Unit,
  onStartScan: () -> Unit,
  onCancelScan: () -> Unit,
  onOpenSystemStorage: () -> Unit,
  onJumpToTab: (CleanerTab, AnalyzerSubTab?) -> Unit,
  onToggleCategoryExpand: (JunkCategory) -> Unit,
  onToggleCategorySelectAll: (JunkCategory) -> Unit,
  onToggleJunkItem: (String) -> Unit,
  onPreviewFile: (String) -> Unit,
  onLocateFile: (String) -> Unit,
  onRequestDeleteJunk: () -> Unit,
) {
  val scanResult = state.scanResult
  val selectedItems = scanResult?.junkGroups
    ?.flatMap { it.items }
    ?.filter { it.path in state.selectedJunkPaths }
    .orEmpty()
  val selectedBytes = selectedItems.sumOf { it.sizeBytes }

  Column(modifier = Modifier.fillMaxSize()) {
    LazyColumn(
      modifier = Modifier.weight(1f),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      // 顶部标题与系统存储直达
      item(key = "header") {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column {
            Text(
              text = "轻清空间",
              style = MaterialTheme.typography.headlineMedium,
            )
            val subtitle = if (state.cumulativeFreedBytes > 0L) {
              "累计为你腾出 ${Formatters.formatBytes(state.cumulativeFreedBytes)}"
            } else {
              "轻量纯净 · 零广告 · 防误删保护"
            }
            Text(
              text = subtitle,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          OutlinedButton(
            onClick = onOpenSystemStorage,
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
          ) {
            Icon(
              imageVector = AppIcons.SettingsGear,
              contentDescription = null,
              modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text("系统存储", style = MaterialTheme.typography.labelMedium)
          }
        }
      }

      // 存储健康仪表盘卡片
      item(key = "storage_hero") {
        StorageHeroCard(
          state = state,
          onStartScan = onStartScan,
          onCancelScan = onCancelScan,
          onRequestStoragePermission = onRequestStoragePermission,
        )
      }

      // 权限提示（未授权时展示）
      if (!state.hasStoragePermission) {
        item(key = "permission_banner") {
          PermissionBannerCard(
            title = "需要“所有文件访问权限”",
            description = "Android 11+ 系统要求授予全文件管理权限后，才能扫描残留安装包、相册缩略图缓存、超大文件和重复文件。本软件完全离线运行，绝不联网上传任何数据。",
            buttonText = "去开启存储权限",
            onAction = onRequestStoragePermission,
          )
        }
      }

      // 扫描中实时进度条
      if (state.isScanning) {
        item(key = "scan_progress") {
          Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
          ) {
            Column(modifier = Modifier.padding(16.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = state.scanProgress.phase.label,
                  style = MaterialTheme.typography.titleSmall,
                  color = MaterialTheme.colorScheme.primary,
                )
                Text(
                  text = "已扫 ${state.scanProgress.scannedFiles} 个文件",
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Spacer(modifier = Modifier.height(10.dp))
              LinearProgressIndicator(
                modifier = Modifier
                  .fillMaxWidth()
                  .height(6.dp)
                  .clip(RoundedCornerShape(3.dp)),
              )
              Spacer(modifier = Modifier.height(8.dp))
              Text(
                text = state.scanProgress.currentPath.ifEmpty { "正在分析目录…" },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }

      // 快捷空间体检概览（4 个入口）
      item(key = "quick_grid") {
        QuickSummaryGrid(
          state = state,
          onJumpToTab = onJumpToTab,
        )
      }

      // 垃圾分类明细列表
      if (scanResult != null) {
        item(key = "junk_section_header") {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(top = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "可清理项明细",
              style = MaterialTheme.typography.titleMedium,
            )
            Text(
              text = "扫描耗时 ${(scanResult.durationMs / 1000.0).let { String.format(java.util.Locale.US, "%.1fs", it) }}",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        scanResult.junkGroups.forEach { group ->
          item(key = "junk_${group.category.name}") {
            JunkCategoryCard(
              group = group,
              rootPath = scanResult.rootPath,
              expanded = group.category in state.expandedJunkCategories,
              selectedPaths = state.selectedJunkPaths,
              onToggleExpand = { onToggleCategoryExpand(group.category) },
              onToggleSelectAll = { onToggleCategorySelectAll(group.category) },
              onToggleItem = onToggleJunkItem,
              onPreviewFile = onPreviewFile,
              onLocateFile = onLocateFile,
            )
          }
        }
      }

      item(key = "bottom_spacer") {
        Spacer(modifier = Modifier.height(8.dp))
      }
    }

    if (selectedItems.isNotEmpty()) {
      StickyCleanBar(
        selectedCount = selectedItems.size,
        selectedBytes = selectedBytes,
        actionLabel = "立即清理",
        isDeleting = state.isDeleting,
        onAction = onRequestDeleteJunk,
      )
    }
  }
}

@Composable
private fun StorageHeroCard(
  state: CleanerUiState,
  onStartScan: () -> Unit,
  onCancelScan: () -> Unit,
  onRequestStoragePermission: () -> Unit,
) {
  val overview = state.storageOverview
  val statusText = when {
    overview.isCriticalLow -> "存储告急 · 建议立即清理"
    overview.isWarningLow -> "空间偏紧 · 可释放冗余文件"
    else -> "存储状态良好"
  }
  val statusColor = when {
    overview.isCriticalLow -> StatusCritical
    overview.isWarningLow -> StatusWarning
    else -> StatusHealthy
  }

  Card(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(24.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
  ) {
    Column(modifier = Modifier.padding(20.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        StorageRingGauge(overview = overview, size = 118.dp)
        Spacer(modifier = Modifier.width(18.dp))
        Column(modifier = Modifier.weight(1f)) {
          SmallTagPill(
            text = statusText,
            containerColor = statusColor.copy(alpha = 0.14f),
            contentColor = statusColor,
          )
          Spacer(modifier = Modifier.height(8.dp))
          Text(
            text = "剩余 ${Formatters.formatBytes(overview.freeBytes)}",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
          )
          Spacer(modifier = Modifier.height(4.dp))
          Text(
            text = "已用 ${Formatters.formatBytes(overview.usedBytes)} / 共 ${Formatters.formatBytes(overview.totalBytes)}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          if (state.lastScanTimeMs > 0L) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
              text = "上次扫描：${Formatters.formatRelativeTime(state.lastScanTimeMs)}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(16.dp))

      if (state.isScanning) {
        OutlinedButton(
          onClick = onCancelScan,
          modifier = Modifier
            .fillMaxWidth()
            .height(46.dp),
          shape = RoundedCornerShape(14.dp),
        ) {
          Text("停止扫描")
        }
      } else {
        Button(
          onClick = if (state.hasStoragePermission) onStartScan else onRequestStoragePermission,
          modifier = Modifier
            .fillMaxWidth()
            .height(48.dp),
          shape = RoundedCornerShape(14.dp),
          colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
        ) {
          Icon(
            imageVector = AppIcons.CleanSparkle,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = when {
              !state.hasStoragePermission -> "授权并开始体检"
              state.scanResult == null -> "一键全盘扫描"
              else -> "重新深度扫描"
            },
            style = MaterialTheme.typography.labelLarge,
          )
        }
      }
    }
  }
}

@Composable
private fun QuickSummaryGrid(
  state: CleanerUiState,
  onJumpToTab: (CleanerTab, AnalyzerSubTab?) -> Unit,
) {
  val result = state.scanResult
  val largeCount = result?.largeFiles?.size ?: 0
  val largeBytes = result?.totalLargeFilesBytes ?: 0L
  val dupBytes = result?.totalDuplicateReclaimableBytes ?: 0L
  val dupGroups = result?.duplicateGroups?.size ?: 0
  val appCacheTotal = state.appStorageList.sumOf { it.cacheBytes }

  Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      QuickMetricTile(
        modifier = Modifier.weight(1f),
        icon = AppIcons.LargeFiles,
        title = "超大文件",
        value = if (result != null) Formatters.formatBytes(largeBytes) else "待扫描",
        caption = if (result != null) "$largeCount 个 ≥10MB 文件" else "揪出隐藏大视频",
        onClick = { onJumpToTab(CleanerTab.LARGE_FILES, null) },
      )
      QuickMetricTile(
        modifier = Modifier.weight(1f),
        icon = AppIcons.Duplicates,
        title = "重复文件",
        value = if (result != null) Formatters.formatBytes(dupBytes) else "待扫描",
        caption = if (result != null) "$dupGroups 组可省空间" else "SHA-256 精确去重",
        onClick = { onJumpToTab(CleanerTab.DUPLICATES, null) },
      )
    }
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      QuickMetricTile(
        modifier = Modifier.weight(1f),
        icon = AppIcons.FolderTree,
        title = "目录占比",
        value = if (result != null) "${result.directorySizes.size} 目录" else "待扫描",
        caption = "定位谁吃掉了空间",
        onClick = { onJumpToTab(CleanerTab.ANALYZER, AnalyzerSubTab.FOLDERS) },
      )
      QuickMetricTile(
        modifier = Modifier.weight(1f),
        icon = AppIcons.AppsGrid,
        title = "应用缓存",
        value = if (appCacheTotal > 0L) Formatters.formatBytes(appCacheTotal) else "查看排行",
        caption = "一键直达系统清缓存",
        onClick = { onJumpToTab(CleanerTab.ANALYZER, AnalyzerSubTab.APPS) },
      )
    }
  }
}

@Composable
private fun QuickMetricTile(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  title: String,
  value: String,
  caption: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Card(
    modifier = modifier.clickable(onClick = onClick),
    shape = RoundedCornerShape(18.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
  ) {
    Column(modifier = Modifier.padding(14.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(20.dp),
        )
        Icon(
          imageVector = AppIcons.ChevronRight,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(16.dp),
        )
      }
      Spacer(modifier = Modifier.height(10.dp))
      Text(
        text = title,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Spacer(modifier = Modifier.height(2.dp))
      Text(
        text = value,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Spacer(modifier = Modifier.height(2.dp))
      Text(
        text = caption,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun JunkCategoryCard(
  group: JunkGroup,
  rootPath: String,
  expanded: Boolean,
  selectedPaths: Set<String>,
  onToggleExpand: () -> Unit,
  onToggleSelectAll: () -> Unit,
  onToggleItem: (String) -> Unit,
  onPreviewFile: (String) -> Unit,
  onLocateFile: (String) -> Unit,
) {
  val selectedInGroup = group.items.count { it.path in selectedPaths }
  val allSelected = group.items.isNotEmpty() && selectedInGroup == group.items.size
  val badgeColor = if (group.category.defaultSelected) StatusHealthy else StatusWarning

  Card(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(18.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
  ) {
    Column {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clickable(enabled = group.items.isNotEmpty(), onClick = onToggleExpand)
          .padding(start = 8.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Checkbox(
          checked = allSelected,
          enabled = group.items.isNotEmpty(),
          onCheckedChange = { onToggleSelectAll() },
        )
        Column(modifier = Modifier.weight(1f)) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
              text = group.category.title,
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.SemiBold,
            )
            Spacer(modifier = Modifier.width(6.dp))
            SmallTagPill(
              text = group.category.safetyBadge,
              containerColor = badgeColor.copy(alpha = 0.14f),
              contentColor = badgeColor,
            )
          }
          Spacer(modifier = Modifier.height(2.dp))
          Text(
            text = if (group.items.isEmpty()) "未发现需清理项" else "${group.count} 项 · ${group.category.subtitle}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
          Text(
            text = if (group.category == JunkCategory.EMPTY_FOLDERS) "${group.count} 个" else Formatters.formatBytes(group.totalBytes),
            style = MaterialTheme.typography.titleSmall,
            color = if (group.items.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
          )
          if (group.items.isNotEmpty()) {
            Icon(
              imageVector = if (expanded) AppIcons.ChevronDown else AppIcons.ChevronRight,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(18.dp),
            )
          }
        }
      }

      if (expanded && group.items.isNotEmpty()) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        val previewItems = group.items.take(40)
        previewItems.forEach { file ->
          JunkFileRow(
            file = file,
            rootPath = rootPath,
            checked = file.path in selectedPaths,
            onToggle = { onToggleItem(file.path) },
            onOpen = { onPreviewFile(file.path) },
            onLocate = { onLocateFile(file.path) },
          )
        }
        if (group.items.size > previewItems.size) {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .background(MaterialTheme.colorScheme.surfaceContainerLow)
              .padding(horizontal = 16.dp, vertical = 8.dp),
          ) {
            Text(
              text = "其余 ${group.items.size - previewItems.size} 项体积较小已折叠，勾选分类复选框可一并清理",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun JunkFileRow(
  file: CleanableFile,
  rootPath: String,
  checked: Boolean,
  onToggle: () -> Unit,
  onOpen: () -> Unit,
  onLocate: () -> Unit,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clickable(onClick = onOpen)
      .padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Checkbox(
      checked = checked,
      onCheckedChange = { onToggle() },
    )
    Column(modifier = Modifier.weight(1f)) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
          text = file.name,
          style = MaterialTheme.typography.bodyLarge,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f, fill = false),
        )
        if (!file.tag.isNullOrBlank()) {
          Spacer(modifier = Modifier.width(6.dp))
          SmallTagPill(
            text = file.tag,
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
          )
        }
      }
      Text(
        text = Formatters.shortDisplayPath(file.parentPath, rootPath),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
    Spacer(modifier = Modifier.width(8.dp))
    Text(
      text = if (file.isDirectory) "空目录" else Formatters.formatBytes(file.sizeBytes),
      style = MaterialTheme.typography.labelMedium,
      fontWeight = FontWeight.SemiBold,
    )
    IconButton(onClick = onLocate, modifier = Modifier.size(34.dp)) {
      Icon(
        imageVector = AppIcons.LocateTarget,
        contentDescription = "定位到原目录",
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(17.dp),
      )
    }
  }
}
