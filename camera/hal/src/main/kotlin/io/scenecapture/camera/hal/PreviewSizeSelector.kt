package io.scenecapture.camera.hal

import io.scenecapture.core.optics.Fov
import kotlin.math.abs

data class PreviewDimensions(val width: Int, val height: Int) {
    val aspect: Double get() = if (height > 0) width.toDouble() / height.toDouble() else 4.0 / 3.0
    val area: Int get() = width * height
}

/** Resolución de preview elegida y su FOV efectivo real tras el recorte de relación de aspecto. */
data class SelectedPreviewStream(
    val width: Int,
    val height: Int,
    val streamHfovDeg: Double,
    val streamVfovDeg: Double,
)

object PreviewSizeSelector {
    /**
     * Selecciona la resolución `<= maxWidth x maxHeight` que minimice la pérdida de FOV
     * por recorte de relación de aspecto respecto al sensor físico y calcula el FOV real del stream.
     */
    fun chooseBestSize(
        availableSizes: List<PreviewDimensions>,
        lens: PhysicalLensInfo,
        maxWidth: Int,
        maxHeight: Int,
    ): SelectedPreviewStream {
        val sensorW = lens.activeSensorWidthMm.toDouble().coerceAtLeast(1.0)
        val sensorH = lens.activeSensorHeightMm.toDouble().coerceAtLeast(1.0)
        val sensorAspect = sensorW / sensorH
        val focal = lens.primaryFocalMm.toDouble().coerceAtLeast(1.0)

        val eligible = availableSizes.filter { size ->
            val longSide = maxOf(size.width, size.height)
            val shortSide = minOf(size.width, size.height)
            longSide <= maxOf(maxWidth, maxHeight) && shortSide <= minOf(maxWidth, maxHeight)
        }.ifEmpty {
            availableSizes.sortedBy { it.area }.take(1)
        }

        val chosen = eligible.minWithOrNull(
            compareBy<PreviewDimensions> { abs(it.aspect - sensorAspect) }
                .thenByDescending { it.area }
        ) ?: PreviewDimensions(1280, 960)

        val streamAspect = chosen.aspect
        val effectiveW: Double
        val effectiveH: Double
        if (streamAspect >= sensorAspect) {
            // Stream más panorámico que el sensor (ej. 16:9 sobre 4:3): se recorta altura.
            effectiveW = sensorW
            effectiveH = sensorW / streamAspect
        } else {
            // Stream más alto que el sensor: se recorta anchura.
            effectiveH = sensorH
            effectiveW = sensorH * streamAspect
        }

        return SelectedPreviewStream(
            width = chosen.width,
            height = chosen.height,
            streamHfovDeg = Fov.rectilinearFovDeg(effectiveW, focal),
            streamVfovDeg = Fov.rectilinearFovDeg(effectiveH, focal),
        )
    }
}
