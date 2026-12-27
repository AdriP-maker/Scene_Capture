package io.scenecapture.app.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Sistema propio de iconos vectoriales con trazo uniforme de 1.8 dp (cero glifos Unicode sueltos).
 */
object OpticalIcons {
    private val StrokeBrush = SolidColor(Color.White)

    val Viewfinder: ImageVector by lazy {
        ImageVector.Builder(
            name = "OpticalViewfinder",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = StrokeBrush,
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                // Esquinas de encuadre
                moveTo(3.5f, 8.5f); lineTo(3.5f, 5f); lineTo(7f, 5f)
                moveTo(17f, 5f); lineTo(20.5f, 5f); lineTo(20.5f, 8.5f)
                moveTo(20.5f, 15.5f); lineTo(20.5f, 19f); lineTo(17f, 19f)
                moveTo(7f, 19f); lineTo(3.5f, 19f); lineTo(3.5f, 15.5f)
                // Punto y cruz central
                moveTo(12f, 9.5f); lineTo(12f, 14.5f)
                moveTo(9.5f, 12f); lineTo(14.5f, 12f)
            }
        }.build()
    }

    val LightAndSun: ImageVector by lazy {
        ImageVector.Builder(
            name = "OpticalLightAndSun",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = StrokeBrush,
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                // Sol central
                moveTo(16f, 12f)
                arcTo(4f, 4f, 0f, isMoreThanHalf = true, isPositiveArc = true, 8f, 12f)
                arcTo(4f, 4f, 0f, isMoreThanHalf = true, isPositiveArc = true, 16f, 12f)
                // Rayos cardinales y diagonales
                moveTo(12f, 3.5f); lineTo(12f, 5.5f)
                moveTo(12f, 18.5f); lineTo(12f, 20.5f)
                moveTo(3.5f, 12f); lineTo(5.5f, 12f)
                moveTo(18.5f, 12f); lineTo(20.5f, 12f)
                moveTo(6.1f, 6.1f); lineTo(7.5f, 7.5f)
                moveTo(16.5f, 16.5f); lineTo(17.9f, 17.9f)
                moveTo(17.9f, 6.1f); lineTo(16.5f, 7.5f)
                moveTo(7.5f, 16.5f); lineTo(6.1f, 17.9f)
            }
        }.build()
    }

    val CameraBag: ImageVector by lazy {
        ImageVector.Builder(
            name = "OpticalCameraBag",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = StrokeBrush,
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                // Cuerpo de cámara
                moveTo(4f, 8.5f)
                lineTo(7.5f, 8.5f)
                lineTo(9f, 6f)
                lineTo(15f, 6f)
                lineTo(16.5f, 8.5f)
                lineTo(20f, 8.5f)
                lineTo(20f, 18.5f)
                lineTo(4f, 18.5f)
                close()
                // Montura circular
                moveTo(15.2f, 13.3f)
                arcTo(3.2f, 3.2f, 0f, isMoreThanHalf = true, isPositiveArc = true, 8.8f, 13.3f)
                arcTo(3.2f, 3.2f, 0f, isMoreThanHalf = true, isPositiveArc = true, 15.2f, 13.3f)
            }
        }.build()
    }

    val ToolsLayers: ImageVector by lazy {
        ImageVector.Builder(
            name = "OpticalToolsLayers",
            defaultWidth = 20.dp,
            defaultHeight = 20.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = StrokeBrush,
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(4f, 7f); lineTo(20f, 7f)
                moveTo(8f, 4.8f); lineTo(8f, 9.2f)
                moveTo(4f, 12f); lineTo(20f, 12f)
                moveTo(15.5f, 9.8f); lineTo(15.5f, 14.2f)
                moveTo(4f, 17f); lineTo(20f, 17f)
                moveTo(10.5f, 14.8f); lineTo(10.5f, 19.2f)
            }
        }.build()
    }

    val OpticsRuler: ImageVector by lazy {
        ImageVector.Builder(
            name = "OpticalRuler",
            defaultWidth = 20.dp,
            defaultHeight = 20.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = StrokeBrush,
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(3.5f, 9f); lineTo(20.5f, 9f); lineTo(20.5f, 16.5f); lineTo(3.5f, 16.5f); close()
                moveTo(7.5f, 9f); lineTo(7.5f, 13f)
                moveTo(12f, 9f); lineTo(12f, 14.2f)
                moveTo(16.5f, 9f); lineTo(16.5f, 13f)
            }
        }.build()
    }

    val HelpCircle: ImageVector by lazy {
        ImageVector.Builder(
            name = "OpticalHelpCircle",
            defaultWidth = 20.dp,
            defaultHeight = 20.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = StrokeBrush,
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(21f, 12f)
                arcTo(9f, 9f, 0f, isMoreThanHalf = true, isPositiveArc = true, 3f, 12f)
                arcTo(9f, 9f, 0f, isMoreThanHalf = true, isPositiveArc = true, 21f, 12f)
                moveTo(9.8f, 9.5f)
                arcTo(2.3f, 2.3f, 0f, isMoreThanHalf = false, isPositiveArc = true, 14.3f, 10.2f)
                lineTo(12f, 12.2f)
                lineTo(12f, 13.5f)
                moveTo(12f, 16.8f); lineTo(12.01f, 16.8f)
            }
        }.build()
    }

    val ChevronDown: ImageVector by lazy {
        ImageVector.Builder(
            name = "OpticalChevronDown",
            defaultWidth = 16.dp,
            defaultHeight = 16.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = StrokeBrush,
                strokeLineWidth = 2.1f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(6.5f, 9.5f); lineTo(12f, 15f); lineTo(17.5f, 9.5f)
            }
        }.build()
    }

    val ChevronUp: ImageVector by lazy {
        ImageVector.Builder(
            name = "OpticalChevronUp",
            defaultWidth = 16.dp,
            defaultHeight = 16.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = StrokeBrush,
                strokeLineWidth = 2.1f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(6.5f, 14.5f); lineTo(12f, 9f); lineTo(17.5f, 14.5f)
            }
        }.build()
    }

    val ChevronRight: ImageVector by lazy {
        ImageVector.Builder(
            name = "OpticalChevronRight",
            defaultWidth = 16.dp,
            defaultHeight = 16.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = StrokeBrush,
                strokeLineWidth = 2.0f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(9.5f, 6.5f); lineTo(15f, 12f); lineTo(9.5f, 17.5f)
            }
        }.build()
    }

    val Plus: ImageVector by lazy {
        ImageVector.Builder(
            name = "OpticalPlus",
            defaultWidth = 20.dp,
            defaultHeight = 20.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = StrokeBrush,
                strokeLineWidth = 2.2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(12f, 5f); lineTo(12f, 19f)
                moveTo(5f, 12f); lineTo(19f, 12f)
            }
        }.build()
    }

    val CloseX: ImageVector by lazy {
        ImageVector.Builder(
            name = "OpticalCloseX",
            defaultWidth = 18.dp,
            defaultHeight = 18.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = StrokeBrush,
                strokeLineWidth = 2.0f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(6.5f, 6.5f); lineTo(17.5f, 17.5f)
                moveTo(17.5f, 6.5f); lineTo(6.5f, 17.5f)
            }
        }.build()
    }

    val MoreHorizontal: ImageVector by lazy {
        ImageVector.Builder(
            name = "OpticalMoreHorizontal",
            defaultWidth = 20.dp,
            defaultHeight = 20.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(fill = StrokeBrush) {
                moveTo(7.2f, 12f)
                arcTo(1.5f, 1.5f, 0f, isMoreThanHalf = true, isPositiveArc = true, 4.2f, 12f)
                arcTo(1.5f, 1.5f, 0f, isMoreThanHalf = true, isPositiveArc = true, 7.2f, 12f)
                moveTo(13.5f, 12f)
                arcTo(1.5f, 1.5f, 0f, isMoreThanHalf = true, isPositiveArc = true, 10.5f, 12f)
                arcTo(1.5f, 1.5f, 0f, isMoreThanHalf = true, isPositiveArc = true, 13.5f, 12f)
                moveTo(19.8f, 12f)
                arcTo(1.5f, 1.5f, 0f, isMoreThanHalf = true, isPositiveArc = true, 16.8f, 12f)
                arcTo(1.5f, 1.5f, 0f, isMoreThanHalf = true, isPositiveArc = true, 19.8f, 12f)
            }
        }.build()
    }

    val ApertureIris: ImageVector by lazy {
        ImageVector.Builder(
            name = "OpticalApertureIris",
            defaultWidth = 16.dp,
            defaultHeight = 16.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = StrokeBrush,
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(21f, 12f)
                arcTo(9f, 9f, 0f, isMoreThanHalf = true, isPositiveArc = true, 3f, 12f)
                arcTo(9f, 9f, 0f, isMoreThanHalf = true, isPositiveArc = true, 21f, 12f)
                moveTo(14.31f, 8f); lineTo(20.05f, 17.94f)
                moveTo(9.69f, 8f); lineTo(21.17f, 8f)
                moveTo(7.38f, 12f); lineTo(13.12f, 2.06f)
                moveTo(9.69f, 16f); lineTo(3.95f, 6.06f)
                moveTo(14.31f, 16f); lineTo(2.83f, 16f)
                moveTo(16.62f, 12f); lineTo(10.88f, 21.94f)
            }
        }.build()
    }

    val ExportUpload: ImageVector by lazy {
        ImageVector.Builder(
            name = "OpticalExportUpload",
            defaultWidth = 16.dp,
            defaultHeight = 16.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = StrokeBrush,
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(12f, 15f); lineTo(12f, 4f)
                moveTo(8f, 8f); lineTo(12f, 4f); lineTo(16f, 8f)
                moveTo(5f, 14f); lineTo(5f, 19f); lineTo(19f, 19f); lineTo(19f, 14f)
            }
        }.build()
    }

    val ImportDownload: ImageVector by lazy {
        ImageVector.Builder(
            name = "OpticalImportDownload",
            defaultWidth = 16.dp,
            defaultHeight = 16.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = StrokeBrush,
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(12f, 4f); lineTo(12f, 15f)
                moveTo(8f, 11f); lineTo(12f, 15f); lineTo(16f, 11f)
                moveTo(5f, 14f); lineTo(5f, 19f); lineTo(19f, 19f); lineTo(19f, 14f)
            }
        }.build()
    }
}
