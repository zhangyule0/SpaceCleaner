package com.zyl.spacecleaner.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.zyl.spacecleaner.model.FileKind
import com.zyl.spacecleaner.model.StorageOverview
import com.zyl.spacecleaner.ui.PendingDeleteRequest
import com.zyl.spacecleaner.ui.theme.StatusCritical
import com.zyl.spacecleaner.ui.theme.StatusHealthy
import com.zyl.spacecleaner.ui.theme.StatusWarning
import com.zyl.spacecleaner.util.Formatters

@Composable
fun StorageRingGauge(
  overview: StorageOverview,
  modifier: Modifier = Modifier,
  size: Dp = 128.dp,
) {
  val animatedRatio by animateFloatAsState(
    targetValue = overview.usageRatio,
    animationSpec = tween(durationMillis = 650),
    label = "storageRatio",
  )
  val activeColor = when {
    overview.isCriticalLow -> StatusCritical
    overview.isWarningLow -> StatusWarning
    else -> StatusHealthy
  }
  val trackColor = MaterialTheme.colorScheme.surfaceVariant

  Box(
    modifier = modifier.size(size),
    contentAlignment = Alignment.Center,
  ) {
    Canvas(modifier = Modifier.size(size)) {
      val strokePx = 12.dp.toPx()
      val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
      val topLeft = Offset(strokePx / 2f, strokePx / 2f)

      drawArc(
        color = trackColor,
        startAngle = 140f,
        sweepAngle = 260f,
        useCenter = false,
        topLeft = topLeft,
        size = arcSize,
        style = Stroke(width = strokePx, cap = StrokeCap.Round),
      )

      drawArc(
        color = activeColor,
        startAngle = 140f,
        sweepAngle = 260f * animatedRatio,
        useCenter = false,
        topLeft = topLeft,
        size = arcSize,
        style = Stroke(width = strokePx, cap = StrokeCap.Round),
      )
    }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
      Text(
        text = "${overview.usedPercent}%",
        style = MaterialTheme.typography.headlineMedium,
        color = activeColor,
      )
      Text(
        text = "已使用",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
fun PermissionBannerCard(
  title: String,
  description: String,
  buttonText: String,
  onAction: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Card(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(18.dp),
    colors = CardDefaults.cardColors(
      containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
    ),
  ) {
    Column(modifier = Modifier.padding(16.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
          imageVector = AppIcons.ShieldCheck,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onTertiaryContainer,
          modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = title,
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.onTertiaryContainer,
        )
      }
      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text = description,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.9f),
      )
      Spacer(modifier = Modifier.height(12.dp))
      Button(
        onClick = onAction,
        shape = RoundedCornerShape(12.dp),
      ) {
        Text(buttonText)
      }
    }
  }
}

@Composable
fun StickyCleanBar(
  selectedCount: Int,
  selectedBytes: Long,
  actionLabel: String,
  isDeleting: Boolean,
  onAction: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier.fillMaxWidth(),
    tonalElevation = 6.dp,
    shadowElevation = 8.dp,
    color = MaterialTheme.colorScheme.surfaceContainerLowest,
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = "已选 $selectedCount 项",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
          text = if (selectedBytes > 0L) "预计释放 ${Formatters.formatBytes(selectedBytes)}" else "清理选中空目录",
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.primary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Spacer(modifier = Modifier.width(12.dp))
      Button(
        onClick = onAction,
        enabled = selectedCount > 0 && !isDeleting,
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
          containerColor = MaterialTheme.colorScheme.primary,
        ),
      ) {
        if (isDeleting) {
          CircularProgressIndicator(
            modifier = Modifier.size(16.dp),
            strokeWidth = 2.dp,
            color = MaterialTheme.colorScheme.onPrimary,
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text("清理中…")
        } else {
          Icon(
            imageVector = AppIcons.Trash,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(actionLabel)
        }
      }
    }
  }
}

@Composable
fun ConfirmDeleteDialog(
  request: PendingDeleteRequest,
  onConfirm: () -> Unit,
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    icon = {
      Icon(
        imageVector = AppIcons.WarningTriangle,
        contentDescription = null,
        tint = StatusWarning,
      )
    },
    title = { Text(text = request.title) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (request.estimatedBytes > 0L) {
          Text(
            text = "预计可释放空间：${Formatters.formatBytes(request.estimatedBytes)}",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
          )
        }
        Text(
          text = "文件删除后无法从回收站恢复，请确认已核对勾选内容（系统关键目录与聊天数据库已自动排除保护）。",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    },
    confirmButton = {
      Button(
        onClick = onConfirm,
        colors = ButtonDefaults.buttonColors(
          containerColor = MaterialTheme.colorScheme.error,
          contentColor = MaterialTheme.colorScheme.onError,
        ),
      ) {
        Text("确认删除")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("取消")
      }
    },
  )
}

@Composable
fun EmptyScanStateCard(
  icon: ImageVector,
  title: String,
  subtitle: String,
  buttonText: String? = null,
  onButtonClick: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  Card(
    modifier = modifier
      .fillMaxWidth()
      .padding(16.dp),
    shape = RoundedCornerShape(20.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 24.dp, vertical = 36.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Box(
        modifier = Modifier
          .size(56.dp)
          .clip(CircleShape)
          .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onPrimaryContainer,
          modifier = Modifier.size(28.dp),
        )
      }
      Spacer(modifier = Modifier.height(14.dp))
      Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
      )
      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      if (buttonText != null && onButtonClick != null) {
        Spacer(modifier = Modifier.height(18.dp))
        OutlinedButton(
          onClick = onButtonClick,
          shape = RoundedCornerShape(12.dp),
        ) {
          Text(buttonText)
        }
      }
    }
  }
}

@Composable
fun SmallTagPill(
  text: String,
  containerColor: Color,
  contentColor: Color,
  modifier: Modifier = Modifier,
) {
  Box(
    modifier = modifier
      .clip(RoundedCornerShape(6.dp))
      .background(containerColor)
      .padding(horizontal = 6.dp, vertical = 2.dp),
  ) {
    Text(
      text = text,
      style = MaterialTheme.typography.labelSmall,
      color = contentColor,
      fontWeight = FontWeight.Medium,
      maxLines = 1,
    )
  }
}

fun iconForFileKind(kind: FileKind): ImageVector = when (kind) {
  FileKind.VIDEO -> AppIcons.VideoPlay
  FileKind.IMAGE -> AppIcons.ImagePhoto
  FileKind.APK -> AppIcons.AppsGrid
  else -> AppIcons.LargeFiles
}
