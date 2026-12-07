package dev.growbox.ppfd.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Lightweight Material-style vector icons to avoid pulling material-icons-extended (~14 MB).
 */
object AppIcons {
    val Sun: ImageVector by lazy {
        icon("Sun") {
            // Center sun circle
            path(fill = SolidColor(Color.Black)) {
                moveTo(12f, 7f)
                arcToRelative(5f, 5f, 0f, true, true, 0f, 10f)
                arcToRelative(5f, 5f, 0f, true, true, 0f, -10f)
                close()
            }
            // Rays
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(12f, 2f); lineTo(12f, 4f)
                moveTo(12f, 20f); lineTo(12f, 22f)
                moveTo(4.93f, 4.93f); lineTo(6.34f, 6.34f)
                moveTo(17.66f, 17.66f); lineTo(19.07f, 19.07f)
                moveTo(2f, 12f); lineTo(4f, 12f)
                moveTo(20f, 12f); lineTo(22f, 12f)
                moveTo(4.93f, 19.07f); lineTo(6.34f, 17.66f)
                moveTo(17.66f, 6.34f); lineTo(19.07f, 4.93f)
            }
        }
    }

    val Leaf: ImageVector by lazy {
        icon("Leaf") {
            path(
                fill = SolidColor(Color.Black),
                pathFillType = PathFillType.NonZero,
            ) {
                moveTo(17f, 8f)
                curveTo(8f, 10f, 5.9f, 16.17f, 3.82f, 21.34f)
                lineTo(5.71f, 22f)
                lineTo(6.66f, 19.7f)
                curveTo(7.14f, 19.87f, 7.64f, 20f, 8f, 20f)
                curveTo(19f, 20f, 22f, 3f, 22f, 3f)
                curveTo(21f, 5f, 14f, 5.25f, 9f, 6.25f)
                curveTo(4f, 7.25f, 2f, 11.5f, 2f, 13.5f)
                curveTo(2f, 15.5f, 3.75f, 17.25f, 3.75f, 17.25f)
                curveTo(7f, 8f, 17f, 8f, 17f, 8f)
                close()
            }
        }
    }

    val WaterDrop: ImageVector by lazy {
        icon("WaterDrop") {
            path(fill = SolidColor(Color.Black)) {
                moveTo(12f, 2.69f)
                lineTo(17.66f, 8.35f)
                curveTo(20.78f, 11.47f, 20.78f, 16.53f, 17.66f, 19.65f)
                curveTo(16.1f, 21.21f, 14.05f, 22f, 12f, 22f)
                reflectiveCurveTo(7.9f, 21.21f, 6.34f, 19.65f)
                curveTo(3.22f, 16.53f, 3.22f, 11.47f, 6.34f, 8.35f)
                lineTo(12f, 2.69f)
                close()
            }
        }
    }

    val Air: ImageVector by lazy {
        icon("Air") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(3f, 8f); lineTo(14.5f, 8f)
                curveTo(16.43f, 8f, 18f, 6.43f, 18f, 4.5f)
                curveTo(18f, 3.12f, 16.88f, 2f, 15.5f, 2f)
                curveTo(14.3f, 2f, 13.3f, 2.85f, 13.06f, 4f)

                moveTo(3f, 13f); lineTo(18.5f, 13f)
                curveTo(20.43f, 13f, 22f, 14.57f, 22f, 16.5f)
                curveTo(22f, 18.43f, 20.43f, 20f, 18.5f, 20f)
                curveTo(17.12f, 20f, 16f, 18.88f, 16f, 17.5f)

                moveTo(3f, 18f); lineTo(11f, 18f)
                curveTo(12.1f, 18f, 13f, 18.9f, 13f, 20f)
                curveTo(13f, 21.1f, 12.1f, 22f, 11f, 22f)
            }
        }
    }

    val Distance: ImageVector by lazy {
        icon("Distance") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(12f, 4f); lineTo(12f, 20f)
                moveTo(8f, 8f); lineTo(12f, 4f); lineTo(16f, 8f)
                moveTo(8f, 16f); lineTo(12f, 20f); lineTo(16f, 16f)
                moveTo(5f, 2f); lineTo(19f, 2f)
                moveTo(5f, 22f); lineTo(19f, 22f)
            }
        }
    }

    val Pause: ImageVector by lazy {
        icon("Pause") {
            path(fill = SolidColor(Color.Black)) {
                moveTo(6f, 5f); lineTo(10f, 5f); lineTo(10f, 19f); lineTo(6f, 19f); close()
                moveTo(14f, 5f); lineTo(18f, 5f); lineTo(18f, 19f); lineTo(14f, 19f); close()
            }
        }
    }

    val Play: ImageVector by lazy {
        icon("Play") {
            path(fill = SolidColor(Color.Black)) {
                moveTo(8f, 5f); lineTo(19f, 12f); lineTo(8f, 19f); close()
            }
        }
    }

    val Tune: ImageVector by lazy {
        icon("Tune") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(4f, 6f); lineTo(20f, 6f)
                moveTo(4f, 12f); lineTo(20f, 12f)
                moveTo(4f, 18f); lineTo(20f, 18f)
            }
            path(fill = SolidColor(Color.Black)) {
                moveTo(9f, 4f); arcToRelative(2f, 2f, 0f, true, true, 0f, 4f); arcToRelative(2f, 2f, 0f, true, true, 0f, -4f); close()
                moveTo(15f, 10f); arcToRelative(2f, 2f, 0f, true, true, 0f, 4f); arcToRelative(2f, 2f, 0f, true, true, 0f, -4f); close()
                moveTo(10f, 16f); arcToRelative(2f, 2f, 0f, true, true, 0f, 4f); arcToRelative(2f, 2f, 0f, true, true, 0f, -4f); close()
            }
        }
    }

    val Clock: ImageVector by lazy {
        icon("Clock") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(12f, 3f)
                arcToRelative(9f, 9f, 0f, true, true, -0.01f, 0f)
                close()
                moveTo(12f, 7f); lineTo(12f, 12f); lineTo(15.5f, 14f)
            }
        }
    }

    val Soil: ImageVector by lazy {
        icon("Soil") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(3f, 11f); lineTo(21f, 11f)
                moveTo(5f, 15f); lineTo(19f, 15f)
                moveTo(8f, 19f); lineTo(16f, 19f)
                moveTo(12f, 11f); lineTo(12f, 5f)
                moveTo(12f, 7f); curveTo(12f, 4.5f, 14.5f, 3.5f, 16.5f, 4f); curveTo(16f, 6.2f, 14.5f, 7.5f, 12f, 7f)
                moveTo(12f, 8f); curveTo(12f, 5.5f, 9.5f, 4.5f, 7.5f, 5f); curveTo(8f, 7.2f, 9.5f, 8.5f, 12f, 8f)
            }
        }
    }

    val ArrowDownTrend: ImageVector by lazy {
        icon("ArrowDownTrend") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(3f, 7f); lineTo(9f, 13f); lineTo(13f, 9f); lineTo(21f, 17f)
                moveTo(15f, 17f); lineTo(21f, 17f); lineTo(21f, 11f)
            }
        }
    }

    val ArrowUpTrend: ImageVector by lazy {
        icon("ArrowUpTrend") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(3f, 17f); lineTo(9f, 11f); lineTo(13f, 15f); lineTo(21f, 7f)
                moveTo(15f, 7f); lineTo(21f, 7f); lineTo(21f, 13f)
            }
        }
    }

    val Gauge: ImageVector by lazy {
        icon("Gauge") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(4.93f, 18.07f)
                arcToRelative(9f, 9f, 0f, true, true, 14.14f, 0f)
                moveTo(12f, 14f); lineTo(16.2f, 9.8f)
            }
            path(fill = SolidColor(Color.Black)) {
                moveTo(12f, 12.2f)
                arcToRelative(1.8f, 1.8f, 0f, true, true, 0f, 3.6f)
                arcToRelative(1.8f, 1.8f, 0f, true, true, 0f, -3.6f)
                close()
            }
        }
    }

    val Sparkle: ImageVector by lazy {
        icon("Sparkle") {
            path(fill = SolidColor(Color.Black)) {
                moveTo(12f, 2f)
                lineTo(14.4f, 8.6f)
                lineTo(21f, 11f)
                lineTo(14.4f, 13.4f)
                lineTo(12f, 20f)
                lineTo(9.6f, 13.4f)
                lineTo(3f, 11f)
                lineTo(9.6f, 8.6f)
                close()
            }
        }
    }

    private fun icon(name: String, block: ImageVector.Builder.() -> Unit): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply(block).build()
}
