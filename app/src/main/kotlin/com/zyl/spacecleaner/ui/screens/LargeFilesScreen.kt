package com.zyl.spacecleaner.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zyl.spacecleaner.model.CleanableFile
import com.zyl.spacecleaner.model.FileKind
import com.zyl.spacecleaner.ui.CleanerUiState
import com.zyl.spacecleaner.ui.components.AppIcons
import com.zyl.spacecleaner.ui.components.EmptyScanStateCard
import com.zyl.spacecleaner.ui.components.SmallTagPill
import com.zyl.spacecleaner.ui.components.StickyCleanBar
import com.zyl.spacecleaner.ui.components.iconForFileKind
import com.zyl.spacecleaner.util.Formatters

@Composable
fun LargeFilesScreen(
  state: CleanerUiState,
  onStartScan: () -> Unit,
  onSetMinMb: (Int) -> Unit,
  onSetKindFilter: (FileKind?) -> Unit,
  onToggleSelect: (String) -> Unit,
  onPreviewFile: (String) -> Unit,
  onLocateFile: (String) -> Unit,
  onRequestDelete: () -> Unit,
) {
  val scanResult = state.scanResult
  val minBytes = state.largeFileMinMb * 1024L * 1024L
  val filteredFiles = scanResult?.largeFiles
    ?.filter { file ->
      file.sizeBytes >= minBytes && (state.largeFileKindFilter == null || file.kind == state.largeFileKindFilter)
    }
    .orEmpty()

  val selectedItems = scanResult?.largeFiles?.filter { it.path in state.selectedLargePaths }.orEmpty()
  val selectedBytes = selectedItems.sumOf { it.sizeBytes }

  Column(modifier = Modifier.fillMaxSize()) {
    // 顶部标题与筛选条
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(text = "超大文件雷达", style = MaterialTheme.typography.headlineMedium)
        if (scanResult != null) {
          Text(
            text = "${filteredFiles.size} 项 · ${Formatters.formatBytes(filteredFiles.sumOf { it.sizeBytes })}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
          )
        }
      }
      Text(
        text = "点击文件直接打开，右侧按钮定位到原目录，左侧勾选删除",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Spacer(modifier = Modifier.height(8.dp))

      // 大小阈值筛选
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        listOf(10, 50, 100, 500).forEach { mb ->
          FilterChip(
            selected = state.largeFileMinMb == mb,
            onClick = { onSetMinMb(mb) },
            label = { Text("≥ $mb MB") },
          )
        }
      }

      // 类型筛选
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        FilterChip(
          selected = state.largeFileKindFilter == null,
          onClick = { onSetKindFilter(null) },
          label = { Text("全部类型") },
        )
        listOf(
          FileKind.VIDEO,
          FileKind.ARCHIVE,
          FileKind.APK,
          FileKind.IMAGE,
          FileKind.DOCUMENT,
          FileKind.OTHER,
        ).forEach { kind ->
          FilterChip(
            selected = state.largeFileKindFilter == kind,
            onClick = { onSetKindFilter(if (state.largeFileKindFilter == kind) null else kind) },
            label = { Text(kind.label) },
          )
        }
      }
    }

    if (scanResult == null) {
      EmptyScanStateCard(
        icon = AppIcons.LargeFiles,
        title = "尚未扫描手机存储",
        subtitle = "全盘扫描后会按体积从大到小列出视频、压缩包、安装包等占用空间大户，支持点击预览后再删除。",
        buttonText = if (state.hasStoragePermission) "立即扫描" else "返回首页授权",
        onButtonClick = onStartScan,
      )
    } else if (filteredFiles.isEmpty()) {
      EmptyScanStateCard(
        icon = AppIcons.ShieldCheck,
        title = "当前条件下没有超大文件",
        subtitle = "可以调低体积阈值（如 ≥10 MB）或切换文件类型查看。",
      )
    } else {
      LazyColumn(
        modifier = Modifier.weight(1f),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        items(items = filteredFiles, key = { it.path }) { file ->
          LargeFileCard(
            file = file,
            rootPath = scanResult.rootPath,
            checked = file.path in state.selectedLargePaths,
            onToggle = { onToggleSelect(file.path) },
            onOpen = { onPreviewFile(file.path) },
            onLocate = { onLocateFile(file.path) },
          )
        }
        item { Spacer(modifier = Modifier.height(8.dp)) }
      }
    }

    if (selectedItems.isNotEmpty()) {
      StickyCleanBar(
        selectedCount = selectedItems.size,
        selectedBytes = selectedBytes,
        actionLabel = "删除所选",
        isDeleting = state.isDeleting,
        onAction = onRequestDelete,
      )
    }
  }
}

@Composable
private fun LargeFileCard(
  file: CleanableFile,
  rootPath: String,
  checked: Boolean,
  onToggle: () -> Unit,
  onOpen: () -> Unit,
  onLocate: () -> Unit,
) {
  Card(
    modifier = Modifier
      .fillMaxWidth()
      .clickable(onClick = onOpen),
    shape = RoundedCornerShape(16.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(start = 6.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Checkbox(
        checked = checked,
        onCheckedChange = { onToggle() },
      )
      Icon(
        imageVector = iconForFileKind(file.kind),
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(22.dp),
      )
      Spacer(modifier = Modifier.width(10.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = file.name,
          style = MaterialTheme.typography.titleSmall,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          SmallTagPill(
            text = file.kind.label,
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
          )
          Text(
            text = Formatters.formatRelativeTime(file.lastModified),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
          text = Formatters.shortDisplayPath(file.parentPath, rootPath),
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Spacer(modifier = Modifier.width(8.dp))
      Column(horizontalAlignment = Alignment.End) {
        Text(
          text = Formatters.formatBytes(file.sizeBytes),
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.primary,
        )
        IconButton(onClick = onLocate, modifier = Modifier.size(32.dp)) {
          Icon(
            imageVector = AppIcons.LocateTarget,
            contentDescription = "定位到原目录",
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(17.dp),
          )
        }
      }
    }
  }
}
