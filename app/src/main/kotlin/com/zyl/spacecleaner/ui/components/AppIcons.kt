package com.zyl.spacecleaner.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * 极简自绘矢量图标库：避免引入 7MB+ 的 material-icons-extended 依赖，
 * 让清理软件本身极致小巧。
 */
object AppIcons {
  private fun strokeIcon(
    name: String,
    block: ImageVector.Builder.() -> Unit,
  ): ImageVector = ImageVector.Builder(
    name = name,
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f,
  ).apply(block).build()

  val CleanSparkle: ImageVector by lazy {
    strokeIcon("CleanSparkle") {
      path(
        fill = SolidColor(Color.Black),
        pathFillType = PathFillType.NonZero,
      ) {
        moveTo(12f, 2f)
        lineTo(14.3f, 8.7f)
        lineTo(21f, 11f)
        lineTo(14.3f, 13.3f)
        lineTo(12f, 20f)
        lineTo(9.7f, 13.3f)
        lineTo(3f, 11f)
        lineTo(9.7f, 8.7f)
        close()
      }
      path(fill = SolidColor(Color.Black)) {
        moveTo(19f, 3f)
        lineTo(19.8f, 5.2f)
        lineTo(22f, 6f)
        lineTo(19.8f, 6.8f)
        lineTo(19f, 9f)
        lineTo(18.2f, 6.8f)
        lineTo(16f, 6f)
        lineTo(18.2f, 5.2f)
        close()
      }
    }
  }

  val LargeFiles: ImageVector by lazy {
    strokeIcon("LargeFiles") {
      path(
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 2f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
      ) {
        moveTo(6f, 3f)
        lineTo(14f, 3f)
        lineTo(19f, 8f)
        lineTo(19f, 21f)
        lineTo(6f, 21f)
        close()
        moveTo(14f, 3f)
        lineTo(14f, 8f)
        lineTo(19f, 8f)
        moveTo(9f, 13f)
        lineTo(16f, 13f)
        moveTo(9f, 17f)
        lineTo(14f, 17f)
      }
    }
  }

  val Duplicates: ImageVector by lazy {
    strokeIcon("Duplicates") {
      path(
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 2f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
      ) {
        moveTo(9f, 9f)
        lineTo(20f, 9f)
        lineTo(20f, 20f)
        lineTo(9f, 20f)
        close()
        moveTo(5f, 15f)
        lineTo(4f, 15f)
        lineTo(4f, 4f)
        lineTo(15f, 4f)
        lineTo(15f, 5f)
      }
    }
  }

  val FolderTree: ImageVector by lazy {
    strokeIcon("FolderTree") {
      path(
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 2f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
      ) {
        moveTo(3f, 6f)
        lineTo(9f, 6f)
        lineTo(11f, 8f)
        lineTo(21f, 8f)
        lineTo(21f, 19f)
        lineTo(3f, 19f)
        close()
      }
    }
  }

  val Trash: ImageVector by lazy {
    strokeIcon("Trash") {
      path(
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 2f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
      ) {
        moveTo(4f, 6f)
        lineTo(20f, 6f)
        moveTo(9f, 6f)
        lineTo(9f, 4f)
        lineTo(15f, 4f)
        lineTo(15f, 6f)
        moveTo(6f, 6f)
        lineTo(7f, 20f)
        lineTo(17f, 20f)
        lineTo(18f, 6f)
        moveTo(10f, 10f)
        lineTo(10f, 16f)
        moveTo(14f, 10f)
        lineTo(14f, 16f)
      }
    }
  }

  val ShieldCheck: ImageVector by lazy {
    strokeIcon("ShieldCheck") {
      path(
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 2f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
      ) {
        moveTo(12f, 3f)
        lineTo(19f, 6f)
        lineTo(19f, 12f)
        curveTo(19f, 16.5f, 16f, 19.8f, 12f, 21f)
        curveTo(8f, 19.8f, 5f, 16.5f, 5f, 12f)
        lineTo(5f, 6f)
        close()
        moveTo(9f, 12f)
        lineTo(11f, 14f)
        lineTo(15.5f, 9.5f)
      }
    }
  }

  val ChevronRight: ImageVector by lazy {
    strokeIcon("ChevronRight") {
      path(
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 2.2f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
      ) {
        moveTo(9f, 6f)
        lineTo(15f, 12f)
        lineTo(9f, 18f)
      }
    }
  }

  val ChevronDown: ImageVector by lazy {
    strokeIcon("ChevronDown") {
      path(
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 2.2f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
      ) {
        moveTo(6f, 9f)
        lineTo(12f, 15f)
        lineTo(18f, 9f)
      }
    }
  }

  val ArrowBack: ImageVector by lazy {
    strokeIcon("ArrowBack") {
      path(
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 2.2f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
      ) {
        moveTo(19f, 12f)
        lineTo(5f, 12f)
        moveTo(11f, 6f)
        lineTo(5f, 12f)
        lineTo(11f, 18f)
      }
    }
  }

  val OpenExternal: ImageVector by lazy {
    strokeIcon("OpenExternal") {
      path(
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 2f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
      ) {
        moveTo(14f, 4f)
        lineTo(20f, 4f)
        lineTo(20f, 10f)
        moveTo(20f, 4f)
        lineTo(11f, 13f)
        moveTo(18f, 14f)
        lineTo(18f, 19f)
        lineTo(5f, 19f)
        lineTo(5f, 6f)
        lineTo(10f, 6f)
      }
    }
  }

  val SettingsGear: ImageVector by lazy {
    strokeIcon("SettingsGear") {
      path(
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 2f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
      ) {
        moveTo(12f, 8.5f)
        curveTo(13.93f, 8.5f, 15.5f, 10.07f, 15.5f, 12f)
        curveTo(15.5f, 13.93f, 13.93f, 15.5f, 12f, 15.5f)
        curveTo(10.07f, 15.5f, 8.5f, 13.93f, 8.5f, 12f)
        curveTo(8.5f, 10.07f, 10.07f, 8.5f, 12f, 8.5f)
        close()
        moveTo(12f, 3f)
        lineTo(12f, 5.5f)
        moveTo(12f, 18.5f)
        lineTo(12f, 21f)
        moveTo(3f, 12f)
        lineTo(5.5f, 12f)
        moveTo(18.5f, 12f)
        lineTo(21f, 12f)
        moveTo(5.6f, 5.6f)
        lineTo(7.4f, 7.4f)
        moveTo(16.6f, 16.6f)
        lineTo(18.4f, 18.4f)
        moveTo(18.4f, 5.6f)
        lineTo(16.6f, 7.4f)
        moveTo(7.4f, 16.6f)
        lineTo(5.6f, 18.4f)
      }
    }
  }

  val WarningTriangle: ImageVector by lazy {
    strokeIcon("WarningTriangle") {
      path(
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 2f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
      ) {
        moveTo(12f, 4f)
        lineTo(21f, 19f)
        lineTo(3f, 19f)
        close()
        moveTo(12f, 10f)
        lineTo(12f, 14f)
        moveTo(12f, 17f)
        lineTo(12.01f, 17f)
      }
    }
  }

  val VideoPlay: ImageVector by lazy {
    strokeIcon("VideoPlay") {
      path(
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 2f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
      ) {
        moveTo(4f, 6f)
        lineTo(20f, 6f)
        lineTo(20f, 18f)
        lineTo(4f, 18f)
        close()
        moveTo(10f, 9.5f)
        lineTo(15f, 12f)
        lineTo(10f, 14.5f)
        close()
      }
    }
  }

  val ImagePhoto: ImageVector by lazy {
    strokeIcon("ImagePhoto") {
      path(
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 2f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
      ) {
        moveTo(4f, 5f)
        lineTo(20f, 5f)
        lineTo(20f, 19f)
        lineTo(4f, 19f)
        close()
        moveTo(4f, 15f)
        lineTo(9f, 11f)
        lineTo(13f, 14.5f)
        lineTo(16f, 12f)
        lineTo(20f, 16f)
      }
    }
  }

  val AppsGrid: ImageVector by lazy {
    strokeIcon("AppsGrid") {
      path(
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 2f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
      ) {
        moveTo(4f, 4f); lineTo(10f, 4f); lineTo(10f, 10f); lineTo(4f, 10f); close()
        moveTo(14f, 4f); lineTo(20f, 4f); lineTo(20f, 10f); lineTo(14f, 10f); close()
        moveTo(4f, 14f); lineTo(10f, 14f); lineTo(10f, 20f); lineTo(4f, 20f); close()
        moveTo(14f, 14f); lineTo(20f, 14f); lineTo(20f, 20f); lineTo(14f, 20f); close()
      }
    }
  }

  val LocateTarget: ImageVector by lazy {
    strokeIcon("LocateTarget") {
      path(
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 2f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
      ) {
        moveTo(12f, 6f)
        curveTo(15.31f, 6f, 18f, 8.69f, 18f, 12f)
        curveTo(18f, 15.31f, 15.31f, 18f, 12f, 18f)
        curveTo(8.69f, 18f, 6f, 15.31f, 6f, 12f)
        curveTo(6f, 8.69f, 8.69f, 6f, 12f, 6f)
        close()
        moveTo(12f, 2f); lineTo(12f, 5f)
        moveTo(12f, 19f); lineTo(12f, 22f)
        moveTo(2f, 12f); lineTo(5f, 12f)
        moveTo(19f, 12f); lineTo(22f, 12f)
      }
      path(fill = SolidColor(Color.Black)) {
        moveTo(12f, 10.2f)
        curveTo(12.99f, 10.2f, 13.8f, 11.01f, 13.8f, 12f)
        curveTo(13.8f, 12.99f, 12.99f, 13.8f, 12f, 13.8f)
        curveTo(11.01f, 13.8f, 10.2f, 12.99f, 10.2f, 12f)
        curveTo(10.2f, 11.01f, 11.01f, 10.2f, 12f, 10.2f)
        close()
      }
    }
  }
}
