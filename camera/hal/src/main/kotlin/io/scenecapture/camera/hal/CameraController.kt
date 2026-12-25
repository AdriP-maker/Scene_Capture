package io.scenecapture.camera.hal

import kotlinx.coroutines.flow.StateFlow

/** Metadatos ópticos y de exposición emitidos por frame desde Camera2. */
data class CameraFrameMeta(
    val activePhysicalCameraId: String?,
    val focalLengthMm: Float,
    val focusDistanceDiopters: Float?,
    val aperture: Float?,
    val exposureTimeNs: Long?,
    val isoSensitivity: Int?,
    val postRawBoost: Int = 100,
    val ev100: Double? = null,
    val streamHfovDeg: Double = 0.0,
    val streamVfovDeg: Double = 0.0,
    val lensLockIntact: Boolean = true,
    val timestampMs: Long = 0L,
)

/** Estado del ciclo de vida de la sesión de cámara. */
sealed interface CameraSessionState {
    data object Idle : CameraSessionState
    data object PausedThermal : CameraSessionState
    data class Open(
        val lens: PhysicalLensInfo,
        val lockStrategy: PhysicalLockStrategy,
        val stream: SelectedPreviewStream,
        val lastFrame: CameraFrameMeta? = null,
    ) : CameraSessionState
    data class Error(val message: String) : CameraSessionState
}

/** Contrato desacoplado de sesión Camera2 con bloqueo físico en cascada. */
interface CameraController {
    val sessionState: StateFlow<CameraSessionState>
    fun lockAndOpen(lens: PhysicalLensInfo)
    fun close()
}
