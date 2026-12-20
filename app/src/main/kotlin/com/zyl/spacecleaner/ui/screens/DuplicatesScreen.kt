package com.zyl.spacecleaner.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zyl.spacecleaner.model.DuplicateGroup
import com.zyl.spacecleaner.ui.CleanerUiState
import com.zyl.spacecleaner.ui.components.AppIcons
import com.zyl.spacecleaner.ui.components.EmptyScanStateCard
import com.zyl.spacecleaner.ui.components.SmallTagPill
import com.zyl.spacecleaner.ui.components.StickyCleanBar
import com.zyl.spacecleaner.ui.theme.StatusHealthy
import com.zyl.spacecleaner.ui.theme.StatusWarning
import com.zyl.spacecleaner.util.Formatters

@Composable
fun DuplicatesScreen(
  state: CleanerUiState,
  onStartScan: () -> Unit,
  onSelectAllRedundant: () -> Unit,
  onClearSelection: () -> Unit,
  onToggleSelect: (String) -> Unit,
  onPreviewFile: (String) -> Unit,
  onLocateFile: (String) -> Unit,
  onRequestDelete: () -> Unit,
) {
  val scanResult = state.scanResult
  val groups = scanResult?.duplicateGroups.orEmpty()
  val selectedFiles = groups.flatMap { it.files }.filter { it.path in state.selectedDuplicatePaths }
  val selectedBytes = selectedFiles.sumOf { it.sizeBytes }

  Column(modifier = Modifier.fillMaxSize()) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
      Text(text = "精确重复文件", style = MaterialTheme.typography.headlineMedium)
      Text(
        text = "SHA-256 字节级比对 · 点击文件直接打开，右侧按钮定位到原目录",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      if (groups.isNotEmpty()) {
        Spacer(modifier = Modifier.height(10.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Button(
            onClick = onSelectAllRedundant,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1f),
          ) {
            Text("一键选中全部冗余副本 (${Formatters.formatBytes(scanResult!!.totalDuplicateReclaimableBytes)})")
          }
          if (state.selectedDuplicatePaths.isNotEmpty()) {
            OutlinedButton(
              onClick = onClearSelection,
              shape = RoundedCornerShape(12.dp),
            ) {
              Text("清空")
            }
          }
        }
      }
    }

    if (scanResult == null) {
      EmptyScanStateCard(
        icon = AppIcons.Duplicates,
        title = "尚未进行重复文件比对",
        subtitle = "微信转发、重复下载、相册多份保存常悄悄吃掉数 GB 空间。先完成扫描即可精准识别。",
        buttonText = "立即扫描",
        onButtonClick = onStartScan,
      )
    } else if (groups.isEmpty()) {
      EmptyScanStateCard(
        icon = AppIcons.ShieldCheck,
        title = "非常干净！未发现重复文件",
        subtitle = "在 100 KB 以上的文件中未检测到字节内容完全相同的冗余副本。",
      )
    } else {
      LazyColumn(
        modifier = Modifier.weight(1f),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        items(items = groups, key = { it.sha256 }) { group ->
          DuplicateGroupCard(
            group = group,
            rootPath = scanResult.rootPath,
            selectedPaths = state.selectedDuplicatePaths,
            onToggleSelect = onToggleSelect,
            onPreviewFile = onPreviewFile,
            onLocateFile = onLocateFile,
          )
        }
        item { Spacer(modifier = Modifier.height(8.dp)) }
      }
    }

    if (selectedFiles.isNotEmpty()) {
      StickyCleanBar(
        selectedCount = selectedFiles.size,
        selectedBytes = selectedBytes,
        actionLabel = "删除副本",
        isDeleting = state.isDeleting,
        onAction = onRequestDelete,
      )
    }
  }
}

@Composable
private fun DuplicateGroupCard(
  group: DuplicateGroup,
  rootPath: String,
  selectedPaths: Set<String>,
  onToggleSelect: (String) -> Unit,
  onPreviewFile: (String) -> Unit,
  onLocateFile: (String) -> Unit,
) {
  Card(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(18.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
  ) {
    Column {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "${group.files.size} 份完全相同 · 单份 ${Formatters.formatBytes(group.fileSizeBytes)}",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
          )
          Text(
            text = "保留 1 份可释放 ${Formatters.formatBytes(group.reclaimableBytes)}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
          )
        }
        SmallTagPill(
          text = group.primaryFile.kind.label,
          containerColor = MaterialTheme.colorScheme.secondaryContainer,
          contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        )
      }

      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

      group.files.forEachIndexed { idx, file ->
        val isPrimary = idx == 0
        val checked = file.path in selectedPaths
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clickable { onPreviewFile(file.path) }
            .padding(start = 8.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Checkbox(
            checked = checked,
            onCheckedChange = { onToggleSelect(file.path) },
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
              Spacer(modifier = Modifier.width(6.dp))
              SmallTagPill(
                text = if (isPrimary) "建议保留" else "冗余副本",
                containerColor = (if (isPrimary) StatusHealthy else StatusWarning).copy(alpha = 0.14f),
                contentColor = if (isPrimary) StatusHealthy else StatusWarning,
              )
            }
            Text(
              text = "${Formatters.shortDisplayPath(file.parentPath, rootPath)} · ${Formatters.formatRelativeTime(file.lastModified)}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          IconButton(onClick = { onLocateFile(file.path) }, modifier = Modifier.size(34.dp)) {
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
}
