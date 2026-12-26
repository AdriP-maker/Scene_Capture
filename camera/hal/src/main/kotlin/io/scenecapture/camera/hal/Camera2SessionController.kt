package io.scenecapture.camera.hal

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.ImageFormat
import android.graphics.Rect
import android.graphics.SurfaceTexture
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CameraMetadata
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.CaptureResult
import android.hardware.camera2.TotalCaptureResult
import android.hardware.camera2.params.MeteringRectangle
import android.hardware.camera2.params.OutputConfiguration
import android.hardware.camera2.params.SessionConfiguration
import android.media.ImageReader
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.util.Range
import android.view.Surface
import android.view.SurfaceHolder
import androidx.core.content.ContextCompat
import io.scenecapture.core.exposure.Ev
import io.scenecapture.core.optics.Fov
import io.scenecapture.core.thermal.ThermalBudget
import io.scenecapture.core.thermal.ThermalLevel
import io.scenecapture.core.vision.SceneAnalysisResult
import io.scenecapture.core.vision.SceneLightAnalyzer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.Executor

/**
 * Controlador Camera2 real con:
 * - `HandlerThread` dedicado para evitar bloquear el main thread.
 * - Reconciliación idempotente con generación (`openGeneration`) para evitar dobles aperturas.
 * - Modo headless de medición mediante `ImageReader` YUV (para pestaña `Exposímetro`).
 * - Cascada de 3 niveles de bloqueo de lente físico (`PHYSICAL_STREAM_ON_LOGICAL` →
 *   `DIRECT_PHYSICAL_CAMERA_ID` → `ZOOM_RATIO_WATCHDOG_FALLBACK`).
 * - Lectura priorizada de `TotalCaptureResult.getPhysicalCameraResults()`.
 * - Medición puntual (`CONTROL_AE_REGIONS` 12 % central).
 * - Limitación de tasa de UI y pausa automática según `ThermalBudget`.
 */
class Camera2SessionController(
    context: Context,
) : CameraController {
    private val appContext = context.applicationContext
    private val manager = appContext.getSystemService(Context.CAMERA_SERVICE) as CameraManager

    private val _sessionState = MutableStateFlow<CameraSessionState>(CameraSessionState.Idle)
    override val sessionState: StateFlow<CameraSessionState> = _sessionState.asStateFlow()

    private val _sceneAnalysis = MutableStateFlow<SceneAnalysisResult?>(null)
    val sceneAnalysis: StateFlow<SceneAnalysisResult?> = _sceneAnalysis.asStateFlow()

    private var handlerThread: HandlerThread? = null
    private var backgroundHandler: Handler? = null
    private var backgroundExecutor: Executor? = null

    private var cameraDevice: CameraDevice? = null
    private var captureSession: CameraCaptureSession? = null
    private var activeSurfaceHolder: SurfaceHolder? = null
    private var activeExternalSurface: Surface? = null
    private var externalStreamSizeCallback: ((Int, Int) -> Unit)? = null
    private var desiredLens: PhysicalLensInfo? = null
    private var headlessMeteringEnabled: Boolean = false
    private var headlessImageReader: ImageReader? = null
    private var sceneAnalysisEnabled: Boolean = false
    private var analysisRotationProvider: () -> Int = { 0 }
    private var analysisImageReader: ImageReader? = null
    private var analysisReusableBuffer: ByteArray? = null
    private var lastAnalysisMs: Long = 0L
    private var disableAnalysisForCurrentSession: Boolean = false
    private var activeLens: PhysicalLensInfo? = null
    private var activeStrategy: PhysicalLockStrategy? = null
    private var activeStream: SelectedPreviewStream? = null
    private var activeCropArray: Rect? = null
    private var activeTargetSignature: String? = null
    private var isOpening: Boolean = false
    private var openGeneration: Int = 0

    private var spotMetering: Boolean = false
    private var manualFocusDiopters: Float? = null
    private var thermalBudget: ThermalBudget = ThermalBudget.forLevel(ThermalLevel.NOMINAL)
    private var lastFrameEmitMs: Long = 0L

    private val lock = Any()

    fun attachSurface(holder: SurfaceHolder) {
        synchronized(lock) {
            activeSurfaceHolder = holder
        }
        reconcileSession()
    }

    fun detachSurface(holder: SurfaceHolder? = null) {
        var cleared = false
        synchronized(lock) {
            if (holder == null || activeSurfaceHolder === holder) {
                activeSurfaceHolder = null
                cleared = true
            }
        }
        if (cleared) reconcileSession()
    }

    fun attachExternalSurface(surface: Surface, onStreamSize: (Int, Int) -> Unit) {
        synchronized(lock) {
            activeExternalSurface = surface
            externalStreamSizeCallback = onStreamSize
        }
        reconcileSession()
    }

    fun detachExternalSurface(surface: Surface? = null) {
        var cleared = false
        synchronized(lock) {
            if (surface == null || activeExternalSurface === surface) {
                activeExternalSurface = null
                externalStreamSizeCallback = null
                cleared = true
            }
        }
        if (cleared) reconcileSession()
    }

    fun setSceneAnalysisEnabled(enabled: Boolean, rotationDegProvider: () -> Int = { 0 }) {
        val changed: Boolean
        synchronized(lock) {
            changed = sceneAnalysisEnabled != enabled
            sceneAnalysisEnabled = enabled
            analysisRotationProvider = rotationDegProvider
            if (!enabled) {
                _sceneAnalysis.value = null
                disableAnalysisForCurrentSession = false
            }
        }
        if (changed) {
            reconcileSession()
        }
    }

    fun setHeadlessMetering(enabled: Boolean, lens: PhysicalLensInfo?) {
        synchronized(lock) {
            headlessMeteringEnabled = enabled
            if (lens != null) {
                desiredLens = lens
            }
        }
        reconcileSession()
    }

    fun updateSettings(
        spotMetering: Boolean = this.spotMetering,
        manualFocusDiopters: Float? = this.manualFocusDiopters,
        budget: ThermalBudget = this.thermalBudget,
    ) {
        val shouldPause = budget.pauseCamera
        val wasPaused = thermalBudget.pauseCamera
        val analysisAvailabilityChanged = (budget.analysisMaxFps > 0) != (thermalBudget.analysisMaxFps > 0)
        val changed = spotMetering != this.spotMetering ||
            manualFocusDiopters != this.manualFocusDiopters ||
            budget.targetFpsMax != this.thermalBudget.targetFpsMax ||
            budget.targetFpsMin != this.thermalBudget.targetFpsMin
        this.spotMetering = spotMetering
        this.manualFocusDiopters = manualFocusDiopters
        this.thermalBudget = budget

        if (shouldPause) {
            closeInternal(keepDesired = true)
            _sceneAnalysis.value = null
            _sessionState.value = CameraSessionState.PausedThermal
            return
        }

        if (budget.analysisMaxFps <= 0) {
            _sceneAnalysis.value = null
        }

        if (wasPaused || (analysisAvailabilityChanged && sceneAnalysisEnabled)) {
            reconcileSession()
            return
        }

        if (changed && cameraDevice != null && captureSession != null) {
            startRepeatingRequest()
        }
    }

    fun selectBestStreamFor(lens: PhysicalLensInfo): SelectedPreviewStream {
        val targetId = lens.physicalCameraId ?: lens.logicalCameraId
        val chars = runCatching { manager.getCameraCharacteristics(targetId) }.getOrNull()
            ?: runCatching { manager.getCameraCharacteristics(lens.logicalCameraId) }.getOrNull()
        val map = chars?.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
        val sizes = map?.getOutputSizes(SurfaceHolder::class.java)
            ?.map { PreviewDimensions(it.width, it.height) }
            ?: map?.getOutputSizes(SurfaceTexture::class.java)
                ?.map { PreviewDimensions(it.width, it.height) }
            ?: map?.getOutputSizes(ImageFormat.YUV_420_888)
                ?.map { PreviewDimensions(it.width, it.height) }
            ?: emptyList()
        return PreviewSizeSelector.chooseBestSize(
            availableSizes = sizes,
            lens = lens,
            maxWidth = thermalBudget.maxPreviewWidth,
            maxHeight = thermalBudget.maxPreviewHeight,
        )
    }

    private fun selectHeadlessMeteringStreamFor(lens: PhysicalLensInfo): SelectedPreviewStream {
        val targetId = lens.physicalCameraId ?: lens.logicalCameraId
        val chars = runCatching { manager.getCameraCharacteristics(targetId) }.getOrNull()
            ?: runCatching { manager.getCameraCharacteristics(lens.logicalCameraId) }.getOrNull()
        val map = chars?.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
        val sizes = map?.getOutputSizes(ImageFormat.YUV_420_888)
            ?.map { PreviewDimensions(it.width, it.height) }
            .orEmpty()
        val smallestEligible = sizes
            .filter { maxOf(it.width, it.height) >= 320 && minOf(it.width, it.height) >= 240 }
            .minByOrNull { it.area }
            ?: sizes.minByOrNull { it.area }
            ?: PreviewDimensions(640, 480)
        return PreviewSizeSelector.chooseBestSize(
            availableSizes = listOf(smallestEligible),
            lens = lens,
            maxWidth = maxOf(smallestEligible.width, 640),
            maxHeight = maxOf(smallestEligible.height, 480),
        )
    }

    override fun lockAndOpen(lens: PhysicalLensInfo) {
        synchronized(lock) {
            desiredLens = lens
        }
        reconcileSession()
    }

    private fun reconcileSession() {
        val lens: PhysicalLensInfo?
        val holder: SurfaceHolder?
        val externalSurface: Surface?
        val externalSizeCb: ((Int, Int) -> Unit)?
        val headless: Boolean
        val wantAnalysis: Boolean
        synchronized(lock) {
            lens = desiredLens
            holder = activeSurfaceHolder
            externalSurface = activeExternalSurface
            externalSizeCb = externalStreamSizeCallback
            headless = headlessMeteringEnabled
            wantAnalysis = sceneAnalysisEnabled && thermalBudget.analysisMaxFps > 0 && !disableAnalysisForCurrentSession
        }

        if (thermalBudget.pauseCamera) {
            closeInternal(keepDesired = true)
            _sessionState.value = CameraSessionState.PausedThermal
            return
        }

        val granted = ContextCompat.checkSelfPermission(appContext, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        if (!granted) {
            closeInternal(keepDesired = true)
            _sessionState.value = if (holder != null || externalSurface != null || headless) {
                CameraSessionState.Error("Permiso CAMERA requerido")
            } else {
                CameraSessionState.Idle
            }
            return
        }

        val validExternal = externalSurface?.takeIf { it.isValid }
        val validHolderSurface = holder?.surface?.takeIf { it.isValid }
        val useExternal = validExternal != null && lens != null
        val useHolder = !useExternal && validHolderSurface != null && lens != null
        val usePreview = useExternal || useHolder
        val useHeadless = !usePreview && headless && lens != null

        if (!usePreview && !useHeadless) {
            closeInternal(keepDesired = lens != null)
            return
        }

        val selectedLens = lens!!
        val stream = if (usePreview) {
            selectBestStreamFor(selectedLens)
        } else {
            selectHeadlessMeteringStreamFor(selectedLens)
        }
        val useAnalysis = usePreview && wantAnalysis
        val targetSurfaceTag = when {
            useExternal -> "external:${System.identityHashCode(validExternal)}"
            useHolder -> "preview:${System.identityHashCode(validHolderSurface)}"
            else -> "headless"
        }
        val signature = "${selectedLens.selectionKey()}|$targetSurfaceTag|${stream.width}x${stream.height}|a=$useAnalysis"

        synchronized(lock) {
            if (signature == activeTargetSignature && (cameraDevice != null || isOpening)) {
                return
            }
        }

        closeInternal(keepDesired = true)
        ensureBackgroundThread()

        val gen: Int
        val targetSurface: Surface
        if (useExternal && validExternal != null) {
            externalSizeCb?.invoke(stream.width, stream.height)
            targetSurface = validExternal
        } else if (useHolder && holder != null && validHolderSurface != null) {
            holder.setFixedSize(stream.width, stream.height)
            targetSurface = validHolderSurface
        } else {
            val handler = backgroundHandler ?: return
            val reader = ImageReader.newInstance(stream.width, stream.height, ImageFormat.YUV_420_888, 2)
            reader.setOnImageAvailableListener({ r ->
                r.acquireLatestImage()?.close()
            }, handler)
            synchronized(lock) {
                headlessImageReader = reader
            }
            targetSurface = reader.surface
        }

        val analysisSurface: Surface? = if (useAnalysis) {
            val handler = backgroundHandler
            if (handler != null) {
                val reader = ImageReader.newInstance(320, 240, ImageFormat.YUV_420_888, 2)
                reader.setOnImageAvailableListener({ r ->
                    val image = r.acquireLatestImage() ?: return@setOnImageAvailableListener
                    try {
                        val maxFps = thermalBudget.analysisMaxFps
                        if (maxFps <= 0 || !sceneAnalysisEnabled) return@setOnImageAvailableListener
                        val now = SystemClock.elapsedRealtime()
                        val minIntervalMs = 1000L / maxFps.coerceAtLeast(1)
                        if (now - lastAnalysisMs < minIntervalMs) return@setOnImageAvailableListener
                        lastAnalysisMs = now

                        val plane = image.planes[0]
                        val byteBuf = plane.buffer
                        val needed = byteBuf.remaining()
                        var buf = analysisReusableBuffer
                        if (buf == null || buf.size < needed) {
                            buf = ByteArray(needed)
                            analysisReusableBuffer = buf
                        }
                        byteBuf.get(buf, 0, needed)
                        val rot = runCatching { analysisRotationProvider() }.getOrDefault(0)
                        val result = SceneLightAnalyzer.analyzeYPlane(
                            yPlane = buf,
                            width = image.width,
                            height = image.height,
                            rowStride = plane.rowStride,
                            rotationCwDeg = rot,
                            timestampMs = now,
                        )
                        _sceneAnalysis.value = result
                    } catch (_: Throwable) {
                        // Descarta frames transitorios o de formato atípico sin interrumpir el visor.
                    } finally {
                        image.close()
                    }
                }, handler)
                synchronized(lock) {
                    analysisImageReader = reader
                }
                reader.surface
            } else {
                null
            }
        } else {
            null
        }

        synchronized(lock) {
            openGeneration += 1
            gen = openGeneration
            activeLens = selectedLens
            activeStream = stream
            activeTargetSignature = signature
            isOpening = true
        }

        val startStrategy = when {
            selectedLens.physicalCameraId != null && selectedLens.hardwareSupportTier.supportsFullPhysicalControl ->
                PhysicalLockStrategy.PHYSICAL_STREAM_ON_LOGICAL
            selectedLens.isDirectlyOpenable && selectedLens.physicalCameraId != null ->
                PhysicalLockStrategy.DIRECT_PHYSICAL_CAMERA_ID
            else -> PhysicalLockStrategy.ZOOM_RATIO_WATCHDOG_FALLBACK
        }
        openWithStrategy(gen, selectedLens, startStrategy, targetSurface, analysisSurface, stream)
    }

    @SuppressLint("MissingPermission")
    private fun openWithStrategy(
        gen: Int,
        lens: PhysicalLensInfo,
        strategy: PhysicalLockStrategy,
        surface: Surface,
        analysisSurface: Surface?,
        stream: SelectedPreviewStream,
    ) {
        val handler = backgroundHandler ?: return
        val cameraIdToOpen = if (strategy == PhysicalLockStrategy.DIRECT_PHYSICAL_CAMERA_ID && lens.physicalCameraId != null) {
            lens.physicalCameraId
        } else {
            lens.logicalCameraId
        }
        synchronized(lock) {
            if (gen != openGeneration) return
            activeStrategy = strategy
            activeCropArray = runCatching {
                manager.getCameraCharacteristics(cameraIdToOpen)
                    .get(CameraCharacteristics.SENSOR_INFO_ACTIVE_ARRAY_SIZE)
            }.getOrNull()
        }

        try {
            manager.openCamera(
                cameraIdToOpen,
                object : CameraDevice.StateCallback() {
                    override fun onOpened(device: CameraDevice) {
                        val stale = synchronized(lock) {
                            if (gen != openGeneration) {
                                true
                            } else {
                                cameraDevice = device
                                false
                            }
                        }
                        if (stale) {
                            device.close()
                            return
                        }
                        createSessionForStrategy(gen, device, lens, strategy, surface, analysisSurface, stream)
                    }

                    override fun onDisconnected(device: CameraDevice) {
                        device.close()
                        val matches = synchronized(lock) {
                            if (gen == openGeneration && cameraDevice == device) {
                                cameraDevice = null
                                isOpening = false
                                activeTargetSignature = null
                                true
                            } else {
                                false
                            }
                        }
                        if (matches) {
                            _sessionState.value = CameraSessionState.Idle
                        }
                    }

                    override fun onError(device: CameraDevice, error: Int) {
                        device.close()
                        val stale = synchronized(lock) {
                            if (cameraDevice == device) cameraDevice = null
                            gen != openGeneration
                        }
                        if (stale) return
                        fallbackFrom(gen, lens, strategy, surface, analysisSurface, stream, "Camera2 error $error")
                    }
                },
                handler,
            )
        } catch (e: Exception) {
            val stale = synchronized(lock) { gen != openGeneration }
            if (!stale) {
                fallbackFrom(gen, lens, strategy, surface, analysisSurface, stream, e.message ?: "openCamera failed")
            }
        }
    }

    private fun createSessionForStrategy(
        gen: Int,
        device: CameraDevice,
        lens: PhysicalLensInfo,
        strategy: PhysicalLockStrategy,
        surface: Surface,
        analysisSurface: Surface?,
        stream: SelectedPreviewStream,
    ) {
        val executor = backgroundExecutor ?: return
        val outputs = mutableListOf(
            OutputConfiguration(surface).apply {
                if (strategy == PhysicalLockStrategy.PHYSICAL_STREAM_ON_LOGICAL && lens.physicalCameraId != null) {
                    setPhysicalCameraId(lens.physicalCameraId)
                }
            }
        )
        if (analysisSurface != null && analysisSurface.isValid) {
            outputs += OutputConfiguration(analysisSurface).apply {
                if (strategy == PhysicalLockStrategy.PHYSICAL_STREAM_ON_LOGICAL && lens.physicalCameraId != null) {
                    setPhysicalCameraId(lens.physicalCameraId)
                }
            }
        }
        val sessionConfig = SessionConfiguration(
            SessionConfiguration.SESSION_REGULAR,
            outputs,
            executor,
            object : CameraCaptureSession.StateCallback() {
                override fun onConfigured(session: CameraCaptureSession) {
                    val stale = synchronized(lock) {
                        if (gen != openGeneration || cameraDevice != device) {
                            true
                        } else {
                            captureSession = session
                            isOpening = false
                            false
                        }
                    }
                    if (stale) {
                        session.close()
                        return
                    }
                    _sessionState.value = CameraSessionState.Open(
                        lens = lens,
                        lockStrategy = strategy,
                        stream = stream,
                    )
                    startRepeatingRequest()
                }

                override fun onConfigureFailed(session: CameraCaptureSession) {
                    session.close()
                    val stale = synchronized(lock) { gen != openGeneration }
                    if (stale) return
                    if (analysisSurface != null) {
                        // Reintenta una vez solo con preview para no bloquear dispositivos LIMITED o emuladores.
                        synchronized(lock) { disableAnalysisForCurrentSession = true }
                        createSessionForStrategy(gen, device, lens, strategy, surface, null, stream)
                        return
                    }
                    fallbackFrom(gen, lens, strategy, surface, null, stream, "onConfigureFailed")
                }
            },
        )

        val supported = try {
            device.isSessionConfigurationSupported(sessionConfig)
        } catch (_: IllegalArgumentException) {
            false
        } catch (_: UnsupportedOperationException) {
            true
        }

        if (!supported && analysisSurface != null) {
            synchronized(lock) { disableAnalysisForCurrentSession = true }
            createSessionForStrategy(gen, device, lens, strategy, surface, null, stream)
            return
        }

        if (!supported && strategy == PhysicalLockStrategy.PHYSICAL_STREAM_ON_LOGICAL) {
            device.close()
            synchronized(lock) {
                if (cameraDevice == device) cameraDevice = null
            }
            fallbackFrom(gen, lens, strategy, surface, null, stream, "Configuración de stream físico no soportada")
            return
        }

        try {
            device.createCaptureSession(sessionConfig)
        } catch (e: Exception) {
            device.close()
            synchronized(lock) {
                if (cameraDevice == device) cameraDevice = null
            }
            fallbackFrom(gen, lens, strategy, surface, analysisSurface, stream, e.message ?: "createCaptureSession failed")
        }
    }

    private fun fallbackFrom(
        gen: Int,
        lens: PhysicalLensInfo,
        failedStrategy: PhysicalLockStrategy,
        surface: Surface,
        analysisSurface: Surface?,
        stream: SelectedPreviewStream,
        reason: String,
    ) {
        val next = when (failedStrategy) {
            PhysicalLockStrategy.PHYSICAL_STREAM_ON_LOGICAL ->
                if (lens.isDirectlyOpenable && lens.physicalCameraId != null) {
                    PhysicalLockStrategy.DIRECT_PHYSICAL_CAMERA_ID
                } else {
                    PhysicalLockStrategy.ZOOM_RATIO_WATCHDOG_FALLBACK
                }

            PhysicalLockStrategy.DIRECT_PHYSICAL_CAMERA_ID ->
                PhysicalLockStrategy.ZOOM_RATIO_WATCHDOG_FALLBACK

            PhysicalLockStrategy.ZOOM_RATIO_WATCHDOG_FALLBACK -> null
        }

        val stillCurrent = synchronized(lock) { gen == openGeneration }
        if (!stillCurrent) return

        if (next != null && surface.isValid) {
            openWithStrategy(gen, lens, next, surface, analysisSurface, stream)
        } else {
            synchronized(lock) {
                isOpening = false
                activeTargetSignature = null
            }
            _sessionState.value = CameraSessionState.Error(reason)
        }
    }

    private fun startRepeatingRequest() {
        val device: CameraDevice
        val session: CameraCaptureSession
        val lens: PhysicalLensInfo
        val surface: Surface
        val analysisSurface: Surface?
        val strategy: PhysicalLockStrategy?
        val cropArray: Rect?
        val handler: Handler
        val gen: Int
        synchronized(lock) {
            device = cameraDevice ?: return
            session = captureSession ?: return
            lens = activeLens ?: return
            surface = activeExternalSurface?.takeIf { it.isValid }
                ?: activeSurfaceHolder?.surface?.takeIf { it.isValid }
                ?: headlessImageReader?.surface?.takeIf { it.isValid }
                ?: return
            analysisSurface = if (!disableAnalysisForCurrentSession) {
                analysisImageReader?.surface?.takeIf { it.isValid }
            } else {
                null
            }
            strategy = activeStrategy
            cropArray = activeCropArray
            handler = backgroundHandler ?: return
            gen = openGeneration
        }

        try {
            val builder = device.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW)
            builder.addTarget(surface)
            if (analysisSurface != null) {
                builder.addTarget(analysisSurface)
            }
            builder.set(CaptureRequest.CONTROL_MODE, CameraMetadata.CONTROL_MODE_AUTO)
            builder.set(CaptureRequest.CONTROL_AE_EXPOSURE_COMPENSATION, 0)

            // Rango de FPS controlado por gobernador térmico
            val chars = runCatching { manager.getCameraCharacteristics(device.id) }.getOrNull()
            val fpsRanges = chars?.get(CameraCharacteristics.CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES)
            chooseFpsRange(fpsRanges, thermalBudget.targetFpsMin, thermalBudget.targetFpsMax)?.let {
                builder.set(CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE, it)
            }

            // Enfoque manual o continuo
            val manualDiopters = manualFocusDiopters
            if (manualDiopters != null && lens.supportsManualSensor) {
                builder.set(CaptureRequest.CONTROL_AF_MODE, CameraMetadata.CONTROL_AF_MODE_OFF)
                builder.set(
                    CaptureRequest.LENS_FOCUS_DISTANCE,
                    manualDiopters.coerceIn(0f, lens.minFocusDiopters ?: manualDiopters),
                )
            } else {
                builder.set(CaptureRequest.CONTROL_AF_MODE, CameraMetadata.CONTROL_AF_MODE_CONTINUOUS_PICTURE)
            }

            // Medición puntual central (12 % del active array) si está activa y soportada
            val maxAeRegions = chars?.get(CameraCharacteristics.CONTROL_MAX_REGIONS_AE) ?: 0
            if (spotMetering && maxAeRegions > 0 && cropArray != null) {
                val halfW = (cropArray.width() * 0.06f).toInt().coerceAtLeast(1)
                val halfH = (cropArray.height() * 0.06f).toInt().coerceAtLeast(1)
                val cx = cropArray.centerX()
                val cy = cropArray.centerY()
                val spot = Rect(
                    (cx - halfW).coerceAtLeast(cropArray.left),
                    (cy - halfH).coerceAtLeast(cropArray.top),
                    (cx + halfW).coerceAtMost(cropArray.right),
                    (cy + halfH).coerceAtMost(cropArray.bottom),
                )
                builder.set(
                    CaptureRequest.CONTROL_AE_REGIONS,
                    arrayOf(MeteringRectangle(spot, MeteringRectangle.METERING_WEIGHT_MAX)),
                )
            }

            // Fijar zoom 1.0x en modo fallback lógico (API 30+: CONTROL_ZOOM_RATIO)
            if (strategy == PhysicalLockStrategy.ZOOM_RATIO_WATCHDOG_FALLBACK) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    builder.set(CaptureRequest.CONTROL_ZOOM_RATIO, 1.0f)
                } else if (cropArray != null) {
                    builder.set(CaptureRequest.SCALER_CROP_REGION, cropArray)
                }
            }

            session.setRepeatingRequest(
                builder.build(),
                object : CameraCaptureSession.CaptureCallback() {
                    override fun onCaptureCompleted(
                        session: CameraCaptureSession,
                        request: CaptureRequest,
                        result: TotalCaptureResult,
                    ) {
                        emitFrameMeta(gen, result)
                    }
                },
                handler,
            )
        } catch (e: Exception) {
            val stillCurrent = synchronized(lock) { gen == openGeneration }
            if (stillCurrent) {
                _sessionState.value = CameraSessionState.Error(e.message ?: "Error al iniciar preview")
            }
        }
    }

    private fun emitFrameMeta(gen: Int, total: TotalCaptureResult) {
        val now = SystemClock.elapsedRealtime()
        val minIntervalMs = (1000L / thermalBudget.uiFrameUpdateHz.coerceAtLeast(1))
        if (now - lastFrameEmitMs < minIntervalMs) return
        lastFrameEmitMs = now

        val lens: PhysicalLensInfo
        val stream: SelectedPreviewStream
        val strategy: PhysicalLockStrategy
        synchronized(lock) {
            if (gen != openGeneration) return
            lens = activeLens ?: return
            stream = activeStream ?: return
            strategy = activeStrategy ?: return
        }

        val physicalId = lens.physicalCameraId
        val activePhysReported = total.get(CaptureResult.LOGICAL_MULTI_CAMERA_ACTIVE_PHYSICAL_ID)
        val physResult: CaptureResult? = if (physicalId != null) {
            total.physicalCameraResults[physicalId]
        } else {
            null
        }
        val source: CaptureResult = physResult ?: total

        val focal = source.get(CaptureResult.LENS_FOCAL_LENGTH) ?: lens.primaryFocalMm
        val focusDiopters = source.get(CaptureResult.LENS_FOCUS_DISTANCE)
        val aperture = source.get(CaptureResult.LENS_APERTURE) ?: lens.apertures.firstOrNull()
        val expTimeNs = source.get(CaptureResult.SENSOR_EXPOSURE_TIME)
        val iso = source.get(CaptureResult.SENSOR_SENSITIVITY)
        val postRawBoost = source.get(CaptureResult.CONTROL_POST_RAW_SENSITIVITY_BOOST) ?: 100

        val ev100 = if (aperture != null && aperture > 0f && expTimeNs != null && expTimeNs > 0L && iso != null && iso > 0) {
            Ev.computeEv100(
                aperture = aperture.toDouble(),
                shutterSeconds = expTimeNs.toDouble() / 1_000_000_000.0,
                isoSensitivity = iso,
                postRawBoost = postRawBoost,
            )
        } else {
            null
        }

        // Recalcula FOV del stream con la focal real por frame (focus breathing)
        val streamAspect = stream.width.toDouble() / stream.height.toDouble().coerceAtLeast(1.0)
        val sensorW = lens.activeSensorWidthMm.toDouble().coerceAtLeast(1.0)
        val sensorH = lens.activeSensorHeightMm.toDouble().coerceAtLeast(1.0)
        val sensorAspect = sensorW / sensorH
        val effW = if (streamAspect >= sensorAspect) sensorW else sensorH * streamAspect
        val effH = if (streamAspect >= sensorAspect) sensorW / streamAspect else sensorH
        val streamHfov = Fov.rectilinearFovDeg(effW, focal.toDouble().coerceAtLeast(0.5))
        val streamVfov = Fov.rectilinearFovDeg(effH, focal.toDouble().coerceAtLeast(0.5))

        val lockIntact = when {
            strategy != PhysicalLockStrategy.ZOOM_RATIO_WATCHDOG_FALLBACK -> true
            physicalId == null || activePhysReported == null -> true
            else -> activePhysReported == physicalId
        }

        val meta = CameraFrameMeta(
            activePhysicalCameraId = activePhysReported ?: physicalId ?: lens.logicalCameraId,
            focalLengthMm = focal,
            focusDistanceDiopters = focusDiopters,
            aperture = aperture,
            exposureTimeNs = expTimeNs,
            isoSensitivity = iso,
            postRawBoost = postRawBoost,
            ev100 = ev100,
            streamHfovDeg = streamHfov,
            streamVfovDeg = streamVfov,
            lensLockIntact = lockIntact,
            timestampMs = now,
        )

        val stillCurrent = synchronized(lock) { gen == openGeneration }
        if (stillCurrent) {
            _sessionState.value = CameraSessionState.Open(
                lens = lens,
                lockStrategy = strategy,
                stream = stream,
                lastFrame = meta,
            )
        }
    }

    private fun chooseFpsRange(
        ranges: Array<Range<Int>>?,
        minTarget: Int,
        maxTarget: Int,
    ): Range<Int>? {
        if (ranges.isNullOrEmpty() || maxTarget <= 0) return null
        return ranges.minByOrNull { range ->
            kotlin.math.abs(range.upper - maxTarget) * 10 + kotlin.math.abs(range.lower - minTarget)
        }
    }

    private fun closeInternal(keepDesired: Boolean) {
        val oldSession: CameraCaptureSession?
        val oldDevice: CameraDevice?
        val oldReader: ImageReader?
        val oldAnalysisReader: ImageReader?
        synchronized(lock) {
            openGeneration += 1
            oldSession = captureSession
            oldDevice = cameraDevice
            oldReader = headlessImageReader
            oldAnalysisReader = analysisImageReader
            captureSession = null
            cameraDevice = null
            headlessImageReader = null
            analysisImageReader = null
            activeLens = null
            activeStrategy = null
            activeStream = null
            activeTargetSignature = null
            isOpening = false
            if (!keepDesired) {
                desiredLens = null
            }
        }
        try {
            oldSession?.stopRepeating()
        } catch (_: Exception) {
        }
        try {
            oldSession?.close()
        } catch (_: Exception) {
        }
        try {
            oldDevice?.close()
        } catch (_: Exception) {
        }
        try {
            oldReader?.close()
        } catch (_: Exception) {
        }
        try {
            oldAnalysisReader?.close()
        } catch (_: Exception) {
        }
        _sceneAnalysis.value = null
        if (_sessionState.value is CameraSessionState.Open) {
            _sessionState.value = CameraSessionState.Idle
        }
    }

    override fun close() {
        synchronized(lock) {
            headlessMeteringEnabled = false
        }
        closeInternal(keepDesired = false)
    }

    fun release() {
        close()
        handlerThread?.quitSafely()
        handlerThread = null
        backgroundHandler = null
        backgroundExecutor = null
    }

    private fun ensureBackgroundThread() {
        if (handlerThread != null) return
        val thread = HandlerThread("SceneCaptureCam2").also { it.start() }
        val handler = Handler(thread.looper)
        handlerThread = thread
        backgroundHandler = handler
        backgroundExecutor = Executor { runnable -> handler.post(runnable) }
    }
}
