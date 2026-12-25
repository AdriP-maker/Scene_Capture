package io.scenecapture.core.optics

import kotlin.math.max
import kotlin.math.tan

/** Resultado de proyectar el FOV simulado sobre el FOV real del lente físico del teléfono. */
sealed interface FrameMappingResult {
    val widthRatio: Double
    val heightRatio: Double

    /** El encuadre simulado cabe íntegramente dentro de la vista del lente físico. */
    data class FitsInsideHardware(
        override val widthRatio: Double,
        override val heightRatio: Double,
    ) : FrameMappingResult

    /** El lente simulado es más angular que el hardware disponible en el teléfono. */
    data class HardwareFovExceeded(
        override val widthRatio: Double,
        override val heightRatio: Double,
        val missingHorizontalDeg: Double,
        val missingVerticalDeg: Double,
    ) : FrameMappingResult
}

object FrameMapping {
    /**
     * Calcula la relación de escala por eje `r = tan(FOV_sim / 2) / tan(FOV_hw / 2)`.
     * Cuando `r > 1` en algún eje, reporta los grados faltantes con transparencia.
     */
    fun mapSimulatedToHardwareFov(
        simulatedHfovDeg: Double,
        simulatedVfovDeg: Double,
        hardwareHfovDeg: Double,
        hardwareVfovDeg: Double,
    ): FrameMappingResult {
        require(
            simulatedHfovDeg in 0.1..179.0 &&
                simulatedVfovDeg in 0.1..179.0 &&
                hardwareHfovDeg in 0.1..179.0 &&
                hardwareVfovDeg in 0.1..179.0
        ) {
            "Los ángulos FOV deben estar en (0.1, 179.0) grados"
        }
        val widthRatio = tan(Math.toRadians(simulatedHfovDeg / 2.0)) /
            tan(Math.toRadians(hardwareHfovDeg / 2.0))
        val heightRatio = tan(Math.toRadians(simulatedVfovDeg / 2.0)) /
            tan(Math.toRadians(hardwareVfovDeg / 2.0))

        return if (widthRatio <= 1.0 && heightRatio <= 1.0) {
            FrameMappingResult.FitsInsideHardware(widthRatio = widthRatio, heightRatio = heightRatio)
        } else {
            FrameMappingResult.HardwareFovExceeded(
                widthRatio = widthRatio,
                heightRatio = heightRatio,
                missingHorizontalDeg = max(0.0, simulatedHfovDeg - hardwareHfovDeg),
                missingVerticalDeg = max(0.0, simulatedVfovDeg - hardwareVfovDeg),
            )
        }
    }
}
