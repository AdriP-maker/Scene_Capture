package io.scenecapture.camera.hal

import io.scenecapture.core.optics.FrameMapping
import io.scenecapture.core.optics.FrameMappingResult

/** Clave estable para identificar un lente físico en preferencias. */
fun PhysicalLensInfo.selectionKey(): String = physicalCameraId ?: logicalCameraId

/** Resultado de elegir el lente físico óptimo para un FOV simulado. */
data class PhysicalLensSelection(
    val lens: PhysicalLensInfo,
    val mapping: FrameMappingResult,
    val isManuallyPinned: Boolean,
)

object PhysicalLensSelector {
    /**
     * Selecciona el mejor lente físico trasero:
     * 1. Si `pinnedKey` coincide con algún lente, lo usa y reporta su `FrameMappingResult`.
     * 2. En automático, elige el lente de **menor HFOV (mayor focal)** en el que aún quepa
     *    el marco simulado (`r_H <= 1 && r_V <= 1`) para maximizar área útil y nitidez.
     * 3. Si ningún lente cubre el FOV simulado, devuelve el más angular disponible junto con
     *    `HardwareFovExceeded` indicando los grados faltantes.
     */
    fun selectOptimalLens(
        lenses: List<PhysicalLensInfo>,
        simulatedHfovDeg: Double,
        simulatedVfovDeg: Double,
        pinnedKey: String? = null,
        swapHardwareAxes: Boolean = false,
    ): PhysicalLensSelection? {
        val valid = lenses.filter { it.hfovDeg > 0.1 && it.vfovDeg > 0.1 }
        if (valid.isEmpty()) return null

        fun hwHfov(lens: PhysicalLensInfo): Double = if (swapHardwareAxes) lens.vfovDeg else lens.hfovDeg
        fun hwVfov(lens: PhysicalLensInfo): Double = if (swapHardwareAxes) lens.hfovDeg else lens.vfovDeg

        if (pinnedKey != null) {
            val pinned = valid.firstOrNull { it.selectionKey() == pinnedKey }
            if (pinned != null) {
                return PhysicalLensSelection(
                    lens = pinned,
                    mapping = FrameMapping.mapSimulatedToHardwareFov(
                        simulatedHfovDeg = simulatedHfovDeg,
                        simulatedVfovDeg = simulatedVfovDeg,
                        hardwareHfovDeg = hwHfov(pinned),
                        hardwareVfovDeg = hwVfov(pinned),
                    ),
                    isManuallyPinned = true,
                )
            }
        }

        val candidates = valid.map { lens ->
            lens to FrameMapping.mapSimulatedToHardwareFov(
                simulatedHfovDeg = simulatedHfovDeg,
                simulatedVfovDeg = simulatedVfovDeg,
                hardwareHfovDeg = hwHfov(lens),
                hardwareVfovDeg = hwVfov(lens),
            )
        }

        val fitting = candidates
            .filter { (_, mapping) -> mapping is FrameMappingResult.FitsInsideHardware }
            .minByOrNull { (lens, _) -> hwHfov(lens) }

        if (fitting != null) {
            return PhysicalLensSelection(
                lens = fitting.first,
                mapping = fitting.second,
                isManuallyPinned = false,
            )
        }

        val widest = candidates.maxBy { (lens, _) -> hwHfov(lens) }
        return PhysicalLensSelection(
            lens = widest.first,
            mapping = widest.second,
            isManuallyPinned = false,
        )
    }
}
