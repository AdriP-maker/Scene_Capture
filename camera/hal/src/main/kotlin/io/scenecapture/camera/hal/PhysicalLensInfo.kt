package io.scenecapture.camera.hal

import io.scenecapture.core.optics.Equivalence
import io.scenecapture.core.optics.Fov

/** Estrategia de bloqueo de lente físico ordenada de mayor a menor fiabilidad. */
enum class PhysicalLockStrategy(val labelEs: String) {
    /** Stream físico dentro de cámara lógica (`OutputConfiguration.setPhysicalCameraId`). */
    PHYSICAL_STREAM_ON_LOGICAL("Stream físico en cámara lógica"),

    /** Apertura directa del ID físico si el OEM lo expone en `cameraIdList`. */
    DIRECT_PHYSICAL_CAMERA_ID("Apertura directa de ID físico"),

    /** Cámara lógica con `CONTROL_ZOOM_RATIO` fijo + vigilante `ACTIVE_PHYSICAL_ID`. */
    ZOOM_RATIO_WATCHDOG_FALLBACK("Respaldo por zoom + vigilancia activa"),
}

/** Estado de calibración de `LENS_FOCUS_DISTANCE`. */
enum class FocusCalibrationState(val labelEs: String) {
    CALIBRATED("Calibrado"),
    APPROXIMATE("Aproximado"),
    UNCALIBRATED("Sin calibrar"),
    UNKNOWN("Desconocido"),
}

/** Parámetros reales extraídos directamente de `CameraCharacteristics` para cada lente físico. */
data class PhysicalLensInfo(
    val logicalCameraId: String,
    val physicalCameraId: String?,
    val isLogicalMultiCameraChild: Boolean,
    val facingBack: Boolean,
    val focalLengthsMm: List<Float>,
    val activeSensorWidthMm: Float,
    val activeSensorHeightMm: Float,
    val apertures: List<Float>,
    val minFocusDiopters: Float?,
    val focusCalibration: FocusCalibrationState,
    val isoMin: Int?,
    val isoMax: Int?,
    val exposureTimeMinNs: Long?,
    val exposureTimeMaxNs: Long?,
    val hardwareSupportTier: HardwareSupportTier,
    val supportsManualSensor: Boolean,
    val supportsRaw: Boolean,
    val supportsDepthOutput: Boolean,
    val lockStrategy: PhysicalLockStrategy,
    val isDirectlyOpenable: Boolean,
    val sensorOrientationDeg: Int = 90,
) {
    val primaryFocalMm: Float get() = focalLengthsMm.firstOrNull() ?: 0f

    val hfovDeg: Double
        get() = if (primaryFocalMm > 0f && activeSensorWidthMm > 0f) {
            Fov.rectilinearFovDeg(activeSensorWidthMm.toDouble(), primaryFocalMm.toDouble())
        } else {
            0.0
        }

    val vfovDeg: Double
        get() = if (primaryFocalMm > 0f && activeSensorHeightMm > 0f) {
            Fov.rectilinearFovDeg(activeSensorHeightMm.toDouble(), primaryFocalMm.toDouble())
        } else {
            0.0
        }

    val equivalentFocal35Mm: Double
        get() = if (primaryFocalMm > 0f && activeSensorWidthMm > 0f && activeSensorHeightMm > 0f) {
            val crop = Fov.cropFactor(activeSensorWidthMm.toDouble(), activeSensorHeightMm.toDouble())
            Equivalence.equivalentFocalMm(primaryFocalMm.toDouble(), crop)
        } else {
            0.0
        }

    val displayName: String
        get() = when {
            equivalentFocal35Mm in 10.0..20.0 -> "Ultra gran angular"
            equivalentFocal35Mm in 21.0..35.0 -> "Principal (wide)"
            equivalentFocal35Mm > 35.0 -> "Teleobjetivo"
            else -> "Sensor físico"
        }
}

/** Resultado completo del sondeo del dispositivo actual. */
data class DeviceCameraReport(
    val manufacturer: String,
    val model: String,
    val androidSdk: Int,
    val overallTier: HardwareSupportTier,
    val backLenses: List<PhysicalLensInfo>,
    val hasLogicalMultiCamera: Boolean,
    val probeWarning: String? = null,
) {
    /** Lente trasero más angular disponible para comparar el marco FOV simulado. */
    val widestBackLens: PhysicalLensInfo?
        get() = backLenses.maxByOrNull { it.hfovDeg }

    /** Lente principal aproximado (~24–28 mm eq. 35 mm). */
    val mainBackLens: PhysicalLensInfo?
        get() = backLenses.minByOrNull { kotlin.math.abs(it.equivalentFocal35Mm - 26.0) }
}
