package io.scenecapture.camera.hal

import android.hardware.camera2.CameraCharacteristics

/**
 * Clasificación explícita de soporte según Camera2 API.
 * Ojo: las constantes de Android NO son ordinales:
 * LIMITED=0, FULL=1, LEGACY=2, LEVEL_3=3, EXTERNAL=4.
 */
enum class HardwareSupportTier(val labelEs: String, val supportsFullPhysicalControl: Boolean) {
    LEVEL_3("LEVEL_3 (soporte completo + RAW)", true),
    FULL("FULL (soporte completo)", true),
    BASIC_LIMITED("LIMITED (modo básico: FOV/DoF y EV aprox.)", false),
    UNSUPPORTED("No soportado para cámara en vivo", false),
    ;

    companion object {
        fun fromHardwareLevel(level: Int?): HardwareSupportTier = when (level) {
            CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_3 -> LEVEL_3
            CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_FULL -> FULL
            CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_LIMITED -> BASIC_LIMITED
            CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_LEGACY,
            CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_EXTERNAL,
            null,
            -> UNSUPPORTED
            else -> UNSUPPORTED
        }
    }
}
