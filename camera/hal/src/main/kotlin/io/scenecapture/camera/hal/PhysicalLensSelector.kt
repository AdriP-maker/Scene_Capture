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
    ): PhysicalLensSelection? {
        val valid = lenses.filter { it.hfovDeg > 0.1 && it.vfovDeg > 0.1 }
        if (valid.isEmpty()) return null

        if (pinnedKey != null) {
            val pinned = valid.firstOrNull { it.selectionKey() == pinnedKey }
            if (pinned != null) {
                return PhysicalLensSelection(
                    lens = pinned,
                    mapping = FrameMapping.mapSimulatedToHardwareFov(
                        simulatedHfovDeg = simulatedHfovDeg,
                        simulatedVfovDeg = simulatedVfovDeg,
                        hardwareHfovDeg = pinned.hfovDeg,
                        hardwareVfovDeg = pinned.vfovDeg,
                    ),
                    isManuallyPinned = true,
                )
            }
        }

        val candidates = valid.map { lens ->
            lens to FrameMapping.mapSimulatedToHardwareFov(
                simulatedHfovDeg = simulatedHfovDeg,
                simulatedVfovDeg = simulatedVfovDeg,
                hardwareHfovDeg = lens.hfovDeg,
                hardwareVfovDeg = lens.vfovDeg,
            )
        }

        val fitting = candidates
            .filter { (_, mapping) -> mapping is FrameMappingResult.FitsInsideHardware }
            .minByOrNull { (lens, _) -> lens.hfovDeg }

        if (fitting != null) {
            return PhysicalLensSelection(
                lens = fitting.first,
                mapping = fitting.second,
                isManuallyPinned = false,
            )
        }

        val widest = candidates.maxBy { (lens, _) -> lens.hfovDeg }
        return PhysicalLensSelection(
            lens = widest.first,
            mapping = widest.second,
            isManuallyPinned = false,
        )
    }
}
