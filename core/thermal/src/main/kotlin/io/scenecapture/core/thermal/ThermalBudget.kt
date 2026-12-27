package io.scenecapture.core.thermal

/**
 * Niveles del gobernador térmico de Scene Capture alineados con `PowerManager.THERMAL_STATUS_*`.
 */
enum class ThermalLevel(val severity: Int, val labelEs: String, val labelEn: String) {
    NOMINAL(0, "Nominal", "Nominal"),
    LIGHT(1, "Templado", "Light"),
    MODERATE(2, "Moderado", "Moderate"),
    SEVERE(3, "Alto", "Severe"),
    CRITICAL(4, "Crítico", "Critical"),
}

/** Presupuesto operativo vigente aplicado a Camera2, renderizado y tasa de refresco de UI. */
data class ThermalBudget(
    val level: ThermalLevel,
    val targetFpsMin: Int,
    val targetFpsMax: Int,
    val maxPreviewWidth: Int,
    val maxPreviewHeight: Int,
    val uiFrameUpdateHz: Int,
    val pauseCamera: Boolean,
    val powerSaveActive: Boolean = false,
    val allowGpuOverlays: Boolean = true,
    val analysisMaxFps: Int = 5,
    val allowBokehPreview: Boolean = true,
) {
    companion object {
        fun forLevel(level: ThermalLevel, powerSaveActive: Boolean = false): ThermalBudget {
            val effectiveLevel = if (powerSaveActive && level.severity < ThermalLevel.MODERATE.severity) {
                ThermalLevel.MODERATE
            } else {
                level
            }
            val allowBokeh = level.severity < ThermalLevel.MODERATE.severity ||
                (level == ThermalLevel.MODERATE && !powerSaveActive)
            return when (effectiveLevel) {
                ThermalLevel.NOMINAL -> ThermalBudget(
                    level = level,
                    targetFpsMin = 30,
                    targetFpsMax = 30,
                    maxPreviewWidth = 1920,
                    maxPreviewHeight = 1080,
                    uiFrameUpdateHz = 15,
                    pauseCamera = false,
                    powerSaveActive = powerSaveActive,
                    allowGpuOverlays = true,
                    analysisMaxFps = 5,
                    allowBokehPreview = allowBokeh,
                )

                ThermalLevel.LIGHT -> ThermalBudget(
                    level = level,
                    targetFpsMin = 30,
                    targetFpsMax = 30,
                    maxPreviewWidth = 1920,
                    maxPreviewHeight = 1080,
                    uiFrameUpdateHz = 15,
                    pauseCamera = false,
                    powerSaveActive = powerSaveActive,
                    allowGpuOverlays = true,
                    analysisMaxFps = 3,
                    allowBokehPreview = allowBokeh,
                )

                ThermalLevel.MODERATE -> ThermalBudget(
                    level = level,
                    targetFpsMin = 15,
                    targetFpsMax = 24,
                    maxPreviewWidth = 1280,
                    maxPreviewHeight = 720,
                    uiFrameUpdateHz = 8,
                    pauseCamera = false,
                    powerSaveActive = powerSaveActive,
                    allowGpuOverlays = true,
                    analysisMaxFps = 2,
                    allowBokehPreview = allowBokeh,
                )

                ThermalLevel.SEVERE -> ThermalBudget(
                    level = level,
                    targetFpsMin = 15,
                    targetFpsMax = 15,
                    maxPreviewWidth = 1280,
                    maxPreviewHeight = 720,
                    uiFrameUpdateHz = 4,
                    pauseCamera = false,
                    powerSaveActive = powerSaveActive,
                    allowGpuOverlays = false,
                    analysisMaxFps = 0,
                    allowBokehPreview = allowBokeh,
                )

                ThermalLevel.CRITICAL -> ThermalBudget(
                    level = level,
                    targetFpsMin = 0,
                    targetFpsMax = 0,
                    maxPreviewWidth = 1280,
                    maxPreviewHeight = 720,
                    uiFrameUpdateHz = 1,
                    pauseCamera = true,
                    powerSaveActive = powerSaveActive,
                    allowGpuOverlays = false,
                    analysisMaxFps = 0,
                    allowBokehPreview = allowBokeh,
                )
            }
        }
    }
}

/**
 * Máquina de estados pura (testeable en JVM) con subida inmediata e histéresis de 30 s al enfriar.
 */
class ThermalGovernorPolicy(
    private val cooldownHysteresisMs: Long = COOLDOWN_HYSTERESIS_MS,
) {
    var currentLevel: ThermalLevel = ThermalLevel.NOMINAL
        private set

    private var lastElevatedOrStepMs: Long = Long.MIN_VALUE

    fun evaluate(
        osThermalLevel: ThermalLevel,
        thermalHeadroom: Float?,
        powerSaveActive: Boolean,
        nowMs: Long,
    ): ThermalBudget {
        val candidateLevel = if (
            thermalHeadroom != null &&
            !thermalHeadroom.isNaN() &&
            thermalHeadroom >= HEADROOM_LIGHT_THRESHOLD &&
            osThermalLevel.severity < ThermalLevel.LIGHT.severity
        ) {
            ThermalLevel.LIGHT
        } else {
            osThermalLevel
        }

        if (candidateLevel.severity > currentLevel.severity) {
            // Degradación inmediata para proteger batería/temperatura.
            currentLevel = candidateLevel
            lastElevatedOrStepMs = nowMs
        } else if (candidateLevel.severity < currentLevel.severity) {
            val elapsed = if (lastElevatedOrStepMs == Long.MIN_VALUE) {
                cooldownHysteresisMs
            } else {
                nowMs - lastElevatedOrStepMs
            }
            if (elapsed >= cooldownHysteresisMs) {
                currentLevel = candidateLevel
                lastElevatedOrStepMs = nowMs
            }
        }

        return ThermalBudget.forLevel(currentLevel, powerSaveActive = powerSaveActive)
    }

    /** Permite al usuario reanudar manualmente desde `CRITICAL` si el SO ya enfrió. */
    fun forceResumeFromCritical(
        osThermalLevel: ThermalLevel,
        powerSaveActive: Boolean,
        nowMs: Long,
    ): ThermalBudget {
        if (currentLevel == ThermalLevel.CRITICAL && osThermalLevel.severity < ThermalLevel.CRITICAL.severity) {
            currentLevel = osThermalLevel
            lastElevatedOrStepMs = nowMs
        }
        return ThermalBudget.forLevel(currentLevel, powerSaveActive = powerSaveActive)
    }

    companion object {
        const val COOLDOWN_HYSTERESIS_MS = 30_000L
        const val HEADROOM_LIGHT_THRESHOLD = 0.85f
    }
}
