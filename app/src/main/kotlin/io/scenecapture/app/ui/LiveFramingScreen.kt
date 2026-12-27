package io.scenecapture.app.ui

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.view.Surface
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import io.scenecapture.app.R
import io.scenecapture.camera.hal.Camera2SessionController
import io.scenecapture.camera.hal.CameraSessionState
import io.scenecapture.camera.hal.DeviceCameraReport
import io.scenecapture.camera.hal.LevelReading
import io.scenecapture.camera.hal.PhysicalLensSelector
import io.scenecapture.camera.hal.selectionKey
import io.scenecapture.core.astro.LightPhase
import io.scenecapture.core.astro.SolarCalculator
import io.scenecapture.core.catalog.CameraSpec
import java.time.Instant
import io.scenecapture.core.catalog.CompatibleLens
import io.scenecapture.core.data.AspectMask
import io.scenecapture.core.data.CompositionGuide
import io.scenecapture.core.data.SimulatedFrameOrientation
import io.scenecapture.core.data.UserPreferences
import io.scenecapture.core.data.ViewfinderOverlayMode
import io.scenecapture.core.exposure.CameraExposureLimits
import io.scenecapture.core.exposure.ExposureMode
import io.scenecapture.core.exposure.ExposureSolver
import io.scenecapture.core.optics.BokehPhysics
import io.scenecapture.core.optics.CircleOfConfusion
import io.scenecapture.core.optics.Diffraction
import io.scenecapture.core.optics.Dof
import io.scenecapture.core.optics.Equivalence
import io.scenecapture.core.optics.Fov
import io.scenecapture.core.optics.FrameMapping
import io.scenecapture.core.optics.FrameMappingResult
import io.scenecapture.core.thermal.ThermalBudget
import io.scenecapture.core.thermal.ThermalLevel
import io.scenecapture.core.vision.FramingBalance
import io.scenecapture.core.vision.LightingDirection
import io.scenecapture.core.vision.LightingQuality
import io.scenecapture.core.vision.SceneAnalysisResult
import io.scenecapture.core.vision.SubjectRoi
import io.scenecapture.render.gl.GlCameraPreviewView
import io.scenecapture.render.gl.ViewfinderShaderMode
import kotlin.math.abs

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LiveFramingScreen(
    camera: CameraSpec,
    entry: CompatibleLens,
    focalMm: Double,
    aperture: Double,
    focusDistanceM: Double,
    onFocalChange: (Double) -> Unit,
    onApertureChange: (Double) -> Unit,
    onFocusDistanceChange: (Double) -> Unit,
    prefs: UserPreferences,
    onGuideChange: (CompositionGuide) -> Unit,
    onAspectChange: (AspectMask) -> Unit,
    onFrameOrientationChange: (SimulatedFrameOrientation) -> Unit,
    onSafeZonesToggle: (Boolean) -> Unit,
    onSpotMeteringToggle: (Boolean) -> Unit,
    onPinLens: (String?) -> Unit,
    onOverlayModeChange: (ViewfinderOverlayMode) -> Unit,
    onSceneAssistToggle: (Boolean) -> Unit,
    sceneAnalysis: SceneAnalysisResult?,
    report: DeviceCameraReport,
    hasCameraPermission: Boolean,
    isResumed: Boolean,
    onRequestPermission: () -> Unit,
    sessionState: CameraSessionState,
    cameraController: Camera2SessionController,
    levelReading: LevelReading,
    thermalBudget: ThermalBudget,
    onResumeFromThermal: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var controlsExpanded by remember { mutableStateOf(false) }
    var tapFocusNorm by remember { mutableStateOf<Offset?>(null) }
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val displayRotationDeg = remember(configuration.orientation) { context.getDisplayRotationDeg() }
    val isDevicePortrait = configuration.orientation != Configuration.ORIENTATION_LANDSCAPE

    val sensorW: Double
    val sensorH: Double
    if (entry.requiresCropMode && !camera.cropModes.isNullOrEmpty()) {
        sensorW = camera.cropModes!!.first().widthMm
        sensorH = camera.cropModes!!.first().heightMm
    } else {
        sensorW = camera.sensor.widthMm
        sensorH = camera.sensor.heightMm
    }

    val effectiveOptics = Equivalence.applyAdapter(focalMm, aperture, entry.effectiveOpticalFactor)
    val crop = Fov.cropFactor(sensorW, sensorH)
    val cocMm = CircleOfConfusion.computeMm(sensorW, sensorH, prefs.cocCriterion, camera.sensor.cocMmOverride)
    val fov = Fov.computeFov(
        widthMm = sensorW,
        heightMm = sensorH,
        focalMm = effectiveOptics.focalMm,
        projection = entry.lens.toLensProjection(),
        anamorphicSqueeze = entry.lens.anamorphicSqueeze,
    )
    val eqFocal35 = Equivalence.equivalentFocalMm(effectiveOptics.focalMm, crop)
    val eqDofF = Equivalence.equivalentDofAperture(effectiveOptics.aperture, crop)
    val dof = Dof.computeDof(effectiveOptics.focalMm, effectiveOptics.aperture, cocMm, focusDistanceM * 1000.0)
    val diffLimited = Diffraction.isDiffractionLimited(effectiveOptics.aperture, cocMm)

    val simPortrait = when (prefs.frameOrientation) {
        SimulatedFrameOrientation.LANDSCAPE -> false
        SimulatedFrameOrientation.PORTRAIT -> true
        SimulatedFrameOrientation.FOLLOW_DEVICE -> isDevicePortrait
    }
    val simScreenHfov = if (simPortrait) fov.verticalDeg else fov.horizontalDeg
    val simScreenVfov = if (simPortrait) fov.horizontalDeg else fov.verticalDeg

    val initialSensorOrientation = prefs.pinnedPhysicalLensKey?.let { key ->
        report.backLenses.firstOrNull { it.selectionKey() == key }?.sensorOrientationDeg
    } ?: report.mainBackLens?.sensorOrientationDeg ?: 90
    val initialRelRotation = ((initialSensorOrientation - displayRotationDeg) % 360 + 360) % 360
    val initialSwapsHwAxes = initialRelRotation == 90 || initialRelRotation == 270

    val selectedLensInfo = PhysicalLensSelector.selectOptimalLens(
        lenses = report.backLenses,
        simulatedHfovDeg = simScreenHfov,
        simulatedVfovDeg = simScreenVfov,
        pinnedKey = prefs.pinnedPhysicalLensKey,
        swapHardwareAxes = initialSwapsHwAxes,
    )

    val selectedSensorOrientation = selectedLensInfo?.lens?.sensorOrientationDeg ?: initialSensorOrientation
    val relRotation = ((selectedSensorOrientation - displayRotationDeg) % 360 + 360) % 360
    val swapsHwAxes = relRotation == 90 || relRotation == 270

    val bokehThrottled = prefs.overlayMode == ViewfinderOverlayMode.BOKEH_PREVIEW && !thermalBudget.allowBokehPreview
    val effectiveOverlayMode = when {
        !thermalBudget.allowGpuOverlays -> ViewfinderOverlayMode.OFF
        bokehThrottled -> ViewfinderOverlayMode.OFF
        else -> prefs.overlayMode
    }
    val effectiveSceneAssist = prefs.sceneAssistEnabled && thermalBudget.analysisMaxFps > 0
    val assistThrottled = (prefs.overlayMode != ViewfinderOverlayMode.OFF && !thermalBudget.allowGpuOverlays) ||
        (prefs.sceneAssistEnabled && thermalBudget.analysisMaxFps == 0)
    val activeSubjectRoi = if (effectiveSceneAssist) sceneAnalysis?.subjectRoi else null
    val focusCenterX = tapFocusNorm?.x
        ?: activeSubjectRoi?.let { (it.left + it.right) * 0.5f }
        ?: 0.5f
    val focusCenterY = tapFocusNorm?.y
        ?: activeSubjectRoi?.let { (it.top + it.bottom) * 0.5f }
        ?: 0.5f
    val bokehParams = remember(
        effectiveOptics.focalMm,
        effectiveOptics.aperture,
        sensorW,
        cocMm,
        focusDistanceM,
        entry.lens.anamorphicSqueeze,
        focusCenterX,
        focusCenterY,
        tapFocusNorm,
        activeSubjectRoi,
    ) {
        BokehPhysics.compute(
            focalMm = effectiveOptics.focalMm,
            aperture = effectiveOptics.aperture,
            sensorWidthMm = sensorW,
            cocMm = cocMm,
            focusDistanceM = focusDistanceM,
            anamorphicSqueeze = entry.lens.anamorphicSqueeze,
            focusCenterX = focusCenterX,
            focusCenterY = focusCenterY,
            roiWidthNorm = if (tapFocusNorm == null) activeSubjectRoi?.let { it.right - it.left } else null,
            roiHeightNorm = if (tapFocusNorm == null) activeSubjectRoi?.let { it.bottom - it.top } else null,
        )
    }

    LaunchedEffect(effectiveSceneAssist, relRotation, isResumed, hasCameraPermission) {
        cameraController.setSceneAnalysisEnabled(
            enabled = isResumed && hasCameraPermission && effectiveSceneAssist,
            rotationDegProvider = { relRotation },
        )
    }
    DisposableEffect(Unit) {
        onDispose {
            cameraController.setSceneAnalysisEnabled(false)
        }
    }

    // Única fuente de apertura/conmutación: evita la doble apertura paralela con surfaceCreated.
    LaunchedEffect(
        hasCameraPermission,
        selectedLensInfo?.lens?.selectionKey(),
        thermalBudget.pauseCamera,
        isResumed,
    ) {
        if (isResumed && hasCameraPermission && selectedLensInfo != null && !thermalBudget.pauseCamera) {
            cameraController.lockAndOpen(selectedLensInfo.lens)
        }
    }

    val activeOpen = sessionState as? CameraSessionState.Open
    val liveMeta = activeOpen?.lastFrame
    val streamHfov = liveMeta?.streamHfovDeg?.takeIf { it > 1.0 }
        ?: activeOpen?.stream?.streamHfovDeg?.takeIf { it > 1.0 }
        ?: selectedLensInfo?.lens?.hfovDeg
        ?: 69.0
    val streamVfov = liveMeta?.streamVfovDeg?.takeIf { it > 1.0 }
        ?: activeOpen?.stream?.streamVfovDeg?.takeIf { it > 1.0 }
        ?: selectedLensInfo?.lens?.vfovDeg
        ?: 52.0

    val rawStreamW = activeOpen?.stream?.width?.takeIf { it > 0 } ?: 4
    val rawStreamH = activeOpen?.stream?.height?.takeIf { it > 0 } ?: 3
    val uprightAspect = if (swapsHwAxes) {
        rawStreamH.toFloat() / rawStreamW.toFloat()
    } else {
        rawStreamW.toFloat() / rawStreamH.toFloat()
    }

    val hwScreenHfov = if (swapsHwAxes) streamVfov else streamHfov
    val hwScreenVfov = if (swapsHwAxes) streamHfov else streamVfov

    val mapping = FrameMapping.mapSimulatedToHardwareFov(
        simulatedHfovDeg = simScreenHfov,
        simulatedVfovDeg = simScreenVfov,
        hardwareHfovDeg = hwScreenHfov,
        hardwareVfovDeg = hwScreenVfov,
    )
    val lockIntact = liveMeta?.lensLockIntact ?: true

    val limits = CameraExposureLimits(
        minIso = camera.iso?.nativeMin ?: 100,
        maxIso = camera.iso?.nativeMax ?: 12800,
        fastestShutterS = camera.shutter?.mechanicalFastestS ?: 0.00025,
        slowestShutterS = camera.shutter?.slowestS ?: 30.0,
    )
    val quickRec = liveMeta?.ev100?.let { ev ->
        ExposureSolver.solve(
            ev100 = ev,
            mode = ExposureMode.AperturePriority(aperture = aperture, targetIso = limits.minIso),
            limits = limits,
        )
    }

    val minF = entry.lens.maxAperture.maxFNumberAt(focalMm)
    val maxF = entry.lens.minAperture ?: 22.0
    val thermalLabel = stringResource(
        when (thermalBudget.level) {
            ThermalLevel.NOMINAL -> R.string.thermal_nominal
            ThermalLevel.LIGHT -> R.string.thermal_light
            ThermalLevel.MODERATE -> R.string.thermal_moderate
            ThermalLevel.SEVERE -> R.string.thermal_severe
            ThermalLevel.CRITICAL -> R.string.thermal_critical
        }
    )

    BoxWithConstraints(modifier = modifier.fillMaxSize().background(Color(0xFF0B0D10))) {
        val containerAspect = maxWidth / maxHeight.coerceAtLeast(1.dp)
        val matchHeightFirst = containerAspect > uprightAspect
        val largeFont = configuration.fontScale >= 1.5f
        val hudMaxHeight = when {
            controlsExpanded -> maxHeight * 0.66f
            largeFont -> maxHeight * 0.54f
            else -> maxHeight * 0.44f
        }

        // 1. Viewport óptico con relación de aspecto real 1:1 (sin estiramiento) + overlay alineado
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .aspectRatio(uprightAspect, matchHeightConstraintsFirst = matchHeightFirst)
                .pointerInput(effectiveOverlayMode) {
                    if (effectiveOverlayMode == ViewfinderOverlayMode.BOKEH_PREVIEW) {
                        detectTapGestures { offset ->
                            val w = size.width.toFloat().coerceAtLeast(1f)
                            val h = size.height.toFloat().coerceAtLeast(1f)
                            tapFocusNorm = Offset(
                                x = (offset.x / w).coerceIn(0.05f, 0.95f),
                                y = (offset.y / h).coerceIn(0.05f, 0.95f),
                            )
                        }
                    }
                },
        ) {
            if (hasCameraPermission && selectedLensInfo != null && !thermalBudget.pauseCamera) {
                if (effectiveOverlayMode == ViewfinderOverlayMode.OFF) {
                    var holderRef by remember { mutableStateOf<SurfaceHolder?>(null) }
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            SurfaceView(ctx).apply {
                                holder.addCallback(
                                    object : SurfaceHolder.Callback {
                                        override fun surfaceCreated(holder: SurfaceHolder) {
                                            holderRef = holder
                                            cameraController.attachSurface(holder)
                                        }

                                        override fun surfaceChanged(
                                            holder: SurfaceHolder,
                                            format: Int,
                                            width: Int,
                                            height: Int,
                                        ) = Unit

                                        override fun surfaceDestroyed(holder: SurfaceHolder) {
                                            if (holderRef === holder) {
                                                holderRef = null
                                                cameraController.detachSurface(holder)
                                            }
                                        }
                                    }
                                )
                            }
                        },
                    )
                    DisposableEffect(Unit) {
                        onDispose {
                            val current = holderRef
                            holderRef = null
                            if (current != null) {
                                cameraController.detachSurface(current)
                            }
                        }
                    }
                } else {
                    val shaderMode = effectiveOverlayMode.toShaderMode()
                    var glSurfaceRef by remember { mutableStateOf<Surface?>(null) }
                    var glViewRef by remember { mutableStateOf<GlCameraPreviewView?>(null) }
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            lateinit var view: GlCameraPreviewView
                            view = GlCameraPreviewView(ctx) { surface ->
                                glSurfaceRef = surface
                                cameraController.attachExternalSurface(surface) { w, h ->
                                    view.updateBufferSize(w, h)
                                }
                            }
                            view.setShaderMode(shaderMode)
                            view.setBokehParams(
                                blurStrength = bokehParams.blurStrength,
                                anamorphicScaleX = bokehParams.anamorphicScaleX,
                                focusCenterX = bokehParams.focusCenterX,
                                focusCenterY = bokehParams.focusCenterY,
                                focusRadiusX = bokehParams.focusRadiusX,
                                focusRadiusY = bokehParams.focusRadiusY,
                            )
                            glViewRef = view
                            view
                        },
                        update = { view ->
                            view.setShaderMode(shaderMode)
                            view.setBokehParams(
                                blurStrength = bokehParams.blurStrength,
                                anamorphicScaleX = bokehParams.anamorphicScaleX,
                                focusCenterX = bokehParams.focusCenterX,
                                focusCenterY = bokehParams.focusCenterY,
                                focusRadiusX = bokehParams.focusRadiusX,
                                focusRadiusY = bokehParams.focusRadiusY,
                            )
                        },
                    )
                    DisposableEffect(Unit) {
                        onDispose {
                            val surface = glSurfaceRef
                            glSurfaceRef = null
                            if (surface != null) {
                                cameraController.detachExternalSurface(surface)
                            }
                            glViewRef?.release()
                            glViewRef = null
                        }
                    }
                }
            }

            FramingOverlayCanvas(
                mapping = mapping,
                guide = prefs.compositionGuide,
                aspectMask = prefs.aspectMask,
                showSafeZones = prefs.showSafeZones,
                showSpotReticle = prefs.spotMetering,
                showHorizonLevel = hasCameraPermission && !thermalBudget.pauseCamera,
                levelReading = levelReading,
                lockIntact = lockIntact,
                subjectRoi = activeSubjectRoi,
                bokehFocusTarget = if (effectiveOverlayMode == ViewfinderOverlayMode.BOKEH_PREVIEW) {
                    Offset(bokehParams.focusCenterX, bokehParams.focusCenterY)
                } else {
                    null
                },
                modifier = Modifier.fillMaxSize(),
            )
        }

        // 2. Callout central sobre el overlay (el nivel nunca se dibuja encima del botón)
        if (thermalBudget.pauseCamera) {
            Surface(
                color = Color(0xE6111317),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.align(Alignment.Center).padding(24.dp),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(20.dp),
                ) {
                    Text(
                        stringResource(R.string.visor_thermal_paused),
                        color = MaterialTheme.colorScheme.error,
                    )
                    Button(onClick = onResumeFromThermal) {
                        Text(stringResource(R.string.action_resume_camera))
                    }
                }
            }
        } else if (!hasCameraPermission || selectedLensInfo == null) {
            Surface(
                color = Color(0xD9111317),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.align(Alignment.Center).padding(24.dp),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                ) {
                    Text(
                        stringResource(R.string.visor_simulated_canvas),
                        color = Color(0xFFB0BAC9),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    if (!hasCameraPermission) {
                        Button(onClick = onRequestPermission) {
                            Text(stringResource(R.string.action_grant_camera))
                        }
                    }
                }
            }
        }

        // 3. Barra superior de estado (lente bloqueado, térmico, ahorro de batería y avisos)
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val lensBadge = selectedLensInfo?.let {
                    val lockIcon = if (lockIntact && it.lens.hardwareSupportTier.supportsFullPhysicalControl) "●" else "○"
                    "$lockIcon ${it.lens.displayName} ${fmt(it.lens.equivalentFocal35Mm, 0)}\u00A0mm"
                } ?: report.overallTier.labelEs
                StatusPill(
                    text = "$lensBadge · ${report.overallTier.name}",
                    bg = Color(0xCC111317),
                    fg = Color(0xFFECEFF4),
                )
                val thermalColor = when {
                    thermalBudget.level == ThermalLevel.SEVERE || thermalBudget.level == ThermalLevel.CRITICAL -> Color(0xFFFF6B6B)
                    thermalBudget.level == ThermalLevel.MODERATE || thermalBudget.powerSaveActive -> Color(0xFFF5A623)
                    thermalBudget.level == ThermalLevel.LIGHT -> Color(0xFF56B4E9)
                    else -> Color(0xFF4CAF50)
                }
                val powerSaveSuffix = if (thermalBudget.powerSaveActive) {
                    " · ${stringResource(R.string.visor_power_save_badge)}"
                } else {
                    ""
                }
                StatusPill(
                    text = "$thermalLabel · ${thermalBudget.targetFpsMax}\u00A0fps$powerSaveSuffix",
                    bg = Color(0xCC111317),
                    fg = thermalColor,
                )
                val minuteBucket = remember { System.currentTimeMillis() / 60_000L }
                val solarPos = remember(prefs.observerLatDeg, prefs.observerLonDeg, minuteBucket) {
                    SolarCalculator.solarPosition(Instant.now(), prefs.observerLatDeg, prefs.observerLonDeg)
                }
                val solarPhaseLabel = stringResource(
                    when (solarPos.phase) {
                        LightPhase.DAYLIGHT -> R.string.sun_phase_day
                        LightPhase.GOLDEN_HOUR -> R.string.sun_phase_golden
                        LightPhase.BLUE_HOUR -> R.string.sun_phase_blue
                        LightPhase.NAUTICAL_TWILIGHT, LightPhase.ASTRONOMICAL_TWILIGHT -> R.string.sun_phase_twilight
                        LightPhase.NIGHT -> R.string.sun_phase_night
                    }
                )
                val solarFg = when (solarPos.phase) {
                    LightPhase.GOLDEN_HOUR -> Color(0xFFF5A623)
                    LightPhase.BLUE_HOUR -> Color(0xFF56B4E9)
                    LightPhase.DAYLIGHT -> Color(0xFFECEFF4)
                    else -> Color(0xFF9AA5B4)
                }
                StatusPill(
                    text = "☀ ${ltrIsolate("${fmt(solarPos.elevationDeg, 0)}° · ${fmt(solarPos.azimuthDeg, 0)}°\u00A0${solarPos.compass8}")} · $solarPhaseLabel",
                    bg = Color(0xCC111317),
                    fg = solarFg,
                )
            }

            if (mapping is FrameMappingResult.HardwareFovExceeded) {
                StatusPill(
                    text = stringResource(
                        R.string.visor_fov_exceeded,
                        mapping.missingHorizontalDeg,
                        mapping.missingVerticalDeg,
                    ),
                    bg = Color(0xDD4A1414),
                    fg = Color(0xFFFFB4B4),
                )
            }

            if (!lockIntact) {
                StatusPill(
                    text = stringResource(R.string.visor_lens_unlocked),
                    bg = Color(0xDD5A3B00),
                    fg = Color(0xFFFFE082),
                )
            }

            if (hasCameraPermission && !thermalBudget.pauseCamera && levelReading.available && levelReading.isLevel) {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    StatusPill(
                        text = "${stringResource(R.string.visor_level_ok)} ${ltrIsolate("${fmt(levelReading.rollDeg.toDouble(), 1)}°")}",
                        bg = Color(0xCC103A1B),
                        fg = Color(0xFF81C784),
                    )
                }
            }

            if (effectiveOverlayMode == ViewfinderOverlayMode.FALSE_COLOR) {
                Surface(
                    color = Color(0xCC111317),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("visor_ire_legend"),
                ) {
                    Text(
                        text = stringResource(R.string.visor_ire_legend),
                        color = Color(0xFFECEFF4),
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }

            if (effectiveOverlayMode == ViewfinderOverlayMode.BOKEH_PREVIEW) {
                Surface(
                    color = Color(0xCC111317),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("visor_bokeh_pill"),
                ) {
                    Text(
                        text = stringResource(
                            R.string.visor_bokeh_pill,
                            ltrIsolate(fmt(bokehParams.blurDiskMm, 2)),
                            ltrIsolate(fmt(effectiveOptics.aperture, 1)),
                        ),
                        color = Color(0xFFF5A623),
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }

            if (bokehThrottled && thermalBudget.allowGpuOverlays) {
                StatusPill(
                    text = stringResource(R.string.visor_thermal_bokeh_paused),
                    bg = Color(0xDD5A3B00),
                    fg = Color(0xFFFFE082),
                )
            }

            if (assistThrottled) {
                StatusPill(
                    text = stringResource(R.string.visor_thermal_assist_paused),
                    bg = Color(0xDD5A3B00),
                    fg = Color(0xFFFFE082),
                )
            }

            if (effectiveSceneAssist) {
                SceneAssistCard(
                    analysis = sceneAnalysis,
                    modifier = Modifier.testTag("visor_scene_assist_card"),
                )
            }
        }

        // 4. HUD inferior compacto (seguro hasta 200% font_scale) + panel desplegable de controles
        Surface(
            color = Color(0xE6111317),
            shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .heightIn(max = hudMaxHeight),
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("visor_controls_header")
                        .clickable { controlsExpanded = !controlsExpanded },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            "${camera.brand} ${camera.model} · ${fmt(focalMm, 0)}\u00A0mm f/${fmt(aperture, 1)}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            "eq.\u00A0${fmt(eqFocal35, 0)}\u00A0mm · DoF\u00A0eq.\u00A0f/${fmt(eqDofF, 1)} · " +
                                "FOV\u00A0${fmt(fov.horizontalDeg, 1)}°×${fmt(fov.verticalDeg, 1)}°",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        if (controlsExpanded) "▼\u00A0${stringResource(R.string.visor_controls_toggle)}"
                        else "▲\u00A0${stringResource(R.string.visor_controls_toggle)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary,
                        maxLines = 1,
                        softWrap = false,
                    )
                }

                // Métricas DoF + EV que refluyen limpiamente en fuentes grandes
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    HudMetric("H", formatMeters(dof.hyperfocalMm / 1000.0).replace(" ", "\u00A0"))
                    HudMetric("Dn", formatMeters(dof.nearLimitMm / 1000.0).replace(" ", "\u00A0"))
                    HudMetric("Df", if (dof.isInfiniteFar) "∞" else formatMeters(dof.farLimitMm / 1000.0).replace(" ", "\u00A0"))
                    HudMetric("EV100", liveMeta?.ev100?.let { fmt(it, 1) } ?: "—")
                    if (quickRec != null) {
                        val shutterNbsp = quickRec.shutterLabel.replace(" ", "\u00A0")
                        HudMetric(stringResource(R.string.visor_hud_sug), "$shutterNbsp\u00A0·\u00A0ISO\u00A0${quickRec.iso}")
                    }
                }

                if (diffLimited) {
                    Text(
                        text = stringResource(
                            R.string.optics_diffraction_warn,
                            Diffraction.airyDiskMm(effectiveOptics.aperture) * 1000.0,
                            cocMm * 1000.0,
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }

                AnimatedVisibility(visible = controlsExpanded) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Spacer(Modifier.height(2.dp))
                        if (entry.lens.focalLengthMm.min < entry.lens.focalLengthMm.max) {
                            Text(
                                stringResource(R.string.visor_focal_label, fmt(focalMm, 0)),
                                style = MaterialTheme.typography.labelSmall,
                            )
                            Slider(
                                value = focalMm.toFloat(),
                                onValueChange = { onFocalChange(it.toDouble()) },
                                valueRange = entry.lens.focalLengthMm.min.toFloat()..entry.lens.focalLengthMm.max.toFloat(),
                                modifier = Modifier.edgeSafeSlider().testTag("visor_focal_slider"),
                            )
                        }
                        Text(
                            stringResource(R.string.visor_aperture_label, fmt(aperture, 1), fmt(minF, 1)),
                            style = MaterialTheme.typography.labelSmall,
                        )
                        Slider(
                            value = aperture.toFloat().coerceIn(minF.toFloat(), maxF.toFloat()),
                            onValueChange = { onApertureChange(it.toDouble()) },
                            valueRange = minF.toFloat()..maxF.toFloat(),
                            modifier = Modifier.edgeSafeSlider().testTag("visor_aperture_slider"),
                        )
                        Text(
                            stringResource(R.string.visor_focus_label, ltrIsolate(formatMeters(focusDistanceM))),
                            style = MaterialTheme.typography.labelSmall,
                        )
                        Slider(
                            value = focusDistanceM.toFloat().coerceIn(entry.lens.minFocusDistanceM.toFloat(), 20f),
                            onValueChange = { onFocusDistanceChange(it.toDouble()) },
                            valueRange = entry.lens.minFocusDistanceM.toFloat()..20f,
                            modifier = Modifier.edgeSafeSlider().testTag("visor_focus_slider"),
                        )

                        // Orientación del encuadre simulado (cuerpo horizontal/vertical/auto)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                stringResource(R.string.visor_frame_orientation),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            SimulatedFrameOrientation.entries.forEach { orient ->
                                val label = when (orient) {
                                    SimulatedFrameOrientation.LANDSCAPE -> stringResource(R.string.frame_orient_landscape)
                                    SimulatedFrameOrientation.PORTRAIT -> stringResource(R.string.frame_orient_portrait)
                                    SimulatedFrameOrientation.FOLLOW_DEVICE -> stringResource(R.string.frame_orient_auto)
                                }
                                FilterChip(
                                    selected = prefs.frameOrientation == orient,
                                    onClick = { onFrameOrientationChange(orient) },
                                    label = { Text(label, maxLines = 1, softWrap = false) },
                                )
                            }
                        }

                        // Selector de guía y aspecto
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            CompositionGuide.entries.forEach { guide ->
                                val label = when (guide) {
                                    CompositionGuide.NONE -> stringResource(R.string.guide_none)
                                    CompositionGuide.RULE_OF_THIRDS -> stringResource(R.string.guide_thirds)
                                    CompositionGuide.GOLDEN_RATIO -> stringResource(R.string.guide_golden)
                                    CompositionGuide.DIAGONALS -> stringResource(R.string.guide_diagonals)
                                    CompositionGuide.CENTER_CROSS -> stringResource(R.string.guide_center)
                                }
                                FilterChip(
                                    selected = prefs.compositionGuide == guide,
                                    onClick = { onGuideChange(guide) },
                                    label = { Text(label, maxLines = 1, softWrap = false) },
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            AspectMask.entries.forEach { mask ->
                                val label = when (mask) {
                                    AspectMask.SENSOR_NATIVE -> stringResource(R.string.aspect_native)
                                    AspectMask.CINE_239 -> "2.39:1"
                                    AspectMask.CINE_185 -> "1.85:1"
                                    AspectMask.VIDEO_16_9 -> "16:9"
                                    AspectMask.PORTRAIT_4_5 -> "4:5"
                                }
                                FilterChip(
                                    selected = prefs.aspectMask == mask,
                                    onClick = { onAspectChange(mask) },
                                    label = { Text(label, maxLines = 1, softWrap = false) },
                                )
                            }
                            FilterChip(
                                selected = prefs.showSafeZones,
                                onClick = { onSafeZonesToggle(!prefs.showSafeZones) },
                                label = { Text(stringResource(R.string.visor_safe_zones), maxLines = 1, softWrap = false) },
                            )
                            FilterChip(
                                selected = prefs.spotMetering,
                                onClick = { onSpotMeteringToggle(!prefs.spotMetering) },
                                label = { Text(stringResource(R.string.visor_spot), maxLines = 1, softWrap = false) },
                            )
                        }

                        // Asistencia GPU (OpenGL ES 3.0): Peaking / Zebras / False Color
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                stringResource(R.string.visor_gpu_label),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.align(Alignment.CenterVertically),
                            )
                            val gpuModes = listOf(
                                Triple(ViewfinderOverlayMode.OFF, R.string.visor_shader_off, "visor_shader_off"),
                                Triple(ViewfinderOverlayMode.FOCUS_PEAKING, R.string.visor_shader_peaking, "visor_shader_peaking"),
                                Triple(ViewfinderOverlayMode.ZEBRAS, R.string.visor_shader_zebras, "visor_shader_zebras"),
                                Triple(ViewfinderOverlayMode.FALSE_COLOR, R.string.visor_shader_false_color, "visor_shader_false_color"),
                                Triple(ViewfinderOverlayMode.BOKEH_PREVIEW, R.string.visor_shader_bokeh, "visor_shader_bokeh"),
                            )
                            gpuModes.forEach { (mode, labelRes, tag) ->
                                FilterChip(
                                    selected = prefs.overlayMode == mode,
                                    onClick = { onOverlayModeChange(mode) },
                                    modifier = Modifier.testTag(tag),
                                    label = { Text(stringResource(labelRes), maxLines = 1, softWrap = false) },
                                )
                            }
                        }

                        // Análisis de escena en vivo (histograma 32-bins, luz y balance de encuadre)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("visor_scene_assist_toggle")
                                .toggleable(
                                    value = prefs.sceneAssistEnabled,
                                    role = Role.Switch,
                                    onValueChange = onSceneAssistToggle,
                                )
                                .padding(vertical = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                stringResource(R.string.visor_scene_assist_toggle),
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White,
                            )
                            Switch(checked = prefs.sceneAssistEnabled, onCheckedChange = null)
                        }

                        // Selector de lente físico (Auto vs fijado manual)
                        if (report.backLenses.size > 1) {
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                FilterChip(
                                    selected = prefs.pinnedPhysicalLensKey == null,
                                    onClick = { onPinLens(null) },
                                    label = { Text(stringResource(R.string.visor_lock_auto), maxLines = 1, softWrap = false) },
                                )
                                report.backLenses.forEach { pl ->
                                    val key = pl.selectionKey()
                                    FilterChip(
                                        selected = prefs.pinnedPhysicalLensKey == key,
                                        onClick = { onPinLens(key) },
                                        label = { Text("${fmt(pl.equivalentFocal35Mm, 0)}\u00A0mm", maxLines = 1, softWrap = false) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun Context.getDisplayRotationDeg(): Int {
    val rot = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        display?.rotation
    } else {
        @Suppress("DEPRECATION")
        (getSystemService(Context.WINDOW_SERVICE) as WindowManager).defaultDisplay.rotation
    }
    return when (rot) {
        Surface.ROTATION_90 -> 90
        Surface.ROTATION_180 -> 180
        Surface.ROTATION_270 -> 270
        else -> 0
    }
}

@Composable
private fun FramingOverlayCanvas(
    mapping: FrameMappingResult,
    guide: CompositionGuide,
    aspectMask: AspectMask,
    showSafeZones: Boolean,
    showSpotReticle: Boolean,
    showHorizonLevel: Boolean,
    levelReading: LevelReading,
    lockIntact: Boolean,
    subjectRoi: SubjectRoi?,
    bokehFocusTarget: Offset?,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val exceeded = mapping is FrameMappingResult.HardwareFovExceeded
        val rw = mapping.widthRatio.toFloat().coerceIn(0.1f, 1.0f)
        val rh = mapping.heightRatio.toFloat().coerceIn(0.1f, 1.0f)

        val frameW = if (mapping.widthRatio > 1.0) w * 0.98f else w * rw
        val frameH = if (mapping.heightRatio > 1.0) h * 0.98f else h * rh
        val left = (w - frameW) / 2f
        val top = (h - frameH) / 2f
        val right = left + frameW
        val bottom = top + frameH

        // Máscara exterior semitransparente alrededor del marco simulado
        val maskColor = Color(0x88000000)
        drawRect(color = maskColor, topLeft = Offset.Zero, size = Size(w, top))
        drawRect(color = maskColor, topLeft = Offset(0f, bottom), size = Size(w, h - bottom))
        drawRect(color = maskColor, topLeft = Offset(0f, top), size = Size(left, frameH))
        drawRect(color = maskColor, topLeft = Offset(right, top), size = Size(w - right, frameH))

        val borderColor = when {
            !lockIntact -> Color(0xFFFFB74D)
            exceeded -> Color(0xFFFF6B6B)
            else -> Color(0xFFF5A623)
        }
        val stroke = if (exceeded) {
            Stroke(width = 3f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(16f, 10f), 0f))
        } else {
            Stroke(width = 3f)
        }
        drawRect(
            color = borderColor,
            topLeft = Offset(left, top),
            size = Size(frameW, frameH),
            style = stroke,
        )

        // Máscara de aspecto cinematográfico dentro del marco
        val maskRatio = aspectMask.ratio
        if (maskRatio != null) {
            val frameAspect = frameW / frameH.coerceAtLeast(1f)
            if (maskRatio > frameAspect) {
                val targetH = frameW / maskRatio.toFloat()
                val bar = (frameH - targetH) / 2f
                drawRect(Color(0x99000000), Offset(left, top), Size(frameW, bar))
                drawRect(Color(0x99000000), Offset(left, bottom - bar), Size(frameW, bar))
            } else {
                val targetW = frameH * maskRatio.toFloat()
                val bar = (frameW - targetW) / 2f
                drawRect(Color(0x99000000), Offset(left, top), Size(bar, frameH))
                drawRect(Color(0x99000000), Offset(right - bar, top), Size(bar, frameH))
            }
        }

        // Guías de composición
        val guideColor = Color(0x77FFFFFF)
        when (guide) {
            CompositionGuide.NONE -> Unit
            CompositionGuide.RULE_OF_THIRDS -> {
                for (i in 1..2) {
                    val x = left + frameW * (i / 3f)
                    val y = top + frameH * (i / 3f)
                    drawLine(guideColor, Offset(x, top), Offset(x, bottom), 1.5f)
                    drawLine(guideColor, Offset(left, y), Offset(right, y), 1.5f)
                }
            }
            CompositionGuide.GOLDEN_RATIO -> {
                val phi = 0.381966f
                drawLine(guideColor, Offset(left + frameW * phi, top), Offset(left + frameW * phi, bottom), 1.5f)
                drawLine(guideColor, Offset(left + frameW * (1f - phi), top), Offset(left + frameW * (1f - phi), bottom), 1.5f)
                drawLine(guideColor, Offset(left, top + frameH * phi), Offset(right, top + frameH * phi), 1.5f)
                drawLine(guideColor, Offset(left, top + frameH * (1f - phi)), Offset(right, top + frameH * (1f - phi)), 1.5f)
            }
            CompositionGuide.DIAGONALS -> {
                drawLine(guideColor, Offset(left, top), Offset(right, bottom), 1.5f)
                drawLine(guideColor, Offset(right, top), Offset(left, bottom), 1.5f)
            }
            CompositionGuide.CENTER_CROSS -> {
                val cx = left + frameW / 2f
                val cy = top + frameH / 2f
                drawLine(guideColor, Offset(cx - 28f, cy), Offset(cx + 28f, cy), 2f)
                drawLine(guideColor, Offset(cx, cy - 28f), Offset(cx, cy + 28f), 2f)
            }
        }

        // Zonas seguras (90 % acción / 80 % título)
        if (showSafeZones) {
            val dash = Stroke(1.5f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f))
            drawRect(
                color = Color(0x8856B4E9),
                topLeft = Offset(left + frameW * 0.05f, top + frameH * 0.05f),
                size = Size(frameW * 0.90f, frameH * 0.90f),
                style = dash,
            )
            drawRect(
                color = Color(0x6656B4E9),
                topLeft = Offset(left + frameW * 0.10f, top + frameH * 0.10f),
                size = Size(frameW * 0.80f, frameH * 0.80f),
                style = dash,
            )
        }

        // Retícula de medición puntual (12 %)
        if (showSpotReticle) {
            val radius = minOf(w, h) * 0.06f
            drawCircle(
                color = Color(0xCC56B4E9),
                radius = radius,
                center = Offset(w / 2f, h / 2f),
                style = Stroke(2f),
            )
        }

        // Caja de sujeto sugerida por saliencia (:core:vision)
        if (subjectRoi != null) {
            val rx = subjectRoi.left * w
            val ry = subjectRoi.top * h
            val rwRoi = (subjectRoi.right - subjectRoi.left).coerceAtLeast(0.05f) * w
            val rhRoi = (subjectRoi.bottom - subjectRoi.top).coerceAtLeast(0.05f) * h
            drawRect(
                color = Color(0xCC56B4E9),
                topLeft = Offset(rx, ry),
                size = Size(rwRoi, rhRoi),
                style = Stroke(
                    width = 2.5f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f)),
                ),
            )
        }

        // Retícula objetivo de foco táctil para simulación de Bokeh
        if (bokehFocusTarget != null) {
            val cx = bokehFocusTarget.x * w
            val cy = bokehFocusTarget.y * h
            val radius = minOf(w, h) * 0.065f
            drawCircle(
                color = Color(0xEEF5A623),
                radius = radius,
                center = Offset(cx, cy),
                style = Stroke(width = 3f),
            )
            drawLine(Color(0xEEF5A623), Offset(cx - 10f, cy), Offset(cx + 10f, cy), 2f)
            drawLine(Color(0xEEF5A623), Offset(cx, cy - 10f), Offset(cx, cy + 10f), 2f)
        }

        // Nivel electrónico central (solo cuando el feed activo no tiene botón central)
        if (showHorizonLevel && levelReading.available) {
            val levelColor = if (abs(levelReading.rollDeg) <= 0.5f) Color(0xFF81C784) else Color(0xAAFFFFFF)
            val cx = w / 2f
            val cy = h / 2f
            val halfSpan = minOf(w, h) * 0.14f
            rotate(degrees = -levelReading.rollDeg.coerceIn(-45f, 45f), pivot = Offset(cx, cy)) {
                drawLine(levelColor, Offset(cx - halfSpan, cy), Offset(cx - 18f, cy), 2.5f)
                drawLine(levelColor, Offset(cx + 18f, cy), Offset(cx + halfSpan, cy), 2.5f)
            }
        }
    }
}

@Composable
private fun StatusPill(text: String, bg: Color, fg: Color) {
    Surface(color = bg, shape = RoundedCornerShape(10.dp)) {
        Text(
            text = text,
            color = fg,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun HudMetric(label: String, value: String) {
    Column(horizontalAlignment = Alignment.Start) {
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFF9AA5B4),
            maxLines = 1,
            softWrap = false,
        )
        Text(
            ltrIsolate(value),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun SceneAssistCard(
    analysis: SceneAnalysisResult?,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = Color(0xCC111317),
        shape = RoundedCornerShape(10.dp),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (analysis == null) {
                Text(
                    text = stringResource(R.string.visor_scene_analyzing),
                    color = Color(0xFF56B4E9),
                    style = MaterialTheme.typography.labelSmall,
                )
            } else {
                val dirLabel = stringResource(
                    when (analysis.lightingDirection) {
                        LightingDirection.FRONT_EVEN -> R.string.visor_light_front
                        LightingDirection.LEFT_SIDE -> R.string.visor_light_left
                        LightingDirection.RIGHT_SIDE -> R.string.visor_light_right
                        LightingDirection.TOP_DOWN -> R.string.visor_light_top
                        LightingDirection.BACKLIT -> R.string.visor_light_backlit
                        LightingDirection.LOW_KEY -> R.string.visor_light_low_key
                    }
                )
                val qualLabel = stringResource(
                    when (analysis.lightingQuality) {
                        LightingQuality.SOFT_EVEN -> R.string.visor_quality_soft
                        LightingQuality.BALANCED -> R.string.visor_quality_balanced
                        LightingQuality.HARD_HIGH_CONTRAST -> R.string.visor_quality_hard
                        LightingQuality.CLIPPED_HIGHLIGHTS -> R.string.visor_quality_clipped
                        LightingQuality.UNDEREXPOSED -> R.string.visor_quality_under
                    }
                )
                val frameLabel = stringResource(
                    when (analysis.framingBalance) {
                        FramingBalance.CENTERED -> R.string.visor_frame_centered
                        FramingBalance.RULE_OF_THIRDS_LEFT -> R.string.visor_frame_thirds_left
                        FramingBalance.RULE_OF_THIRDS_RIGHT -> R.string.visor_frame_thirds_right
                        FramingBalance.TOP_HEAVY -> R.string.visor_frame_top
                        FramingBalance.BOTTOM_HEAVY -> R.string.visor_frame_bottom
                        FramingBalance.UNIFORM -> R.string.visor_frame_uniform
                    }
                )
                Text(
                    text = stringResource(
                        R.string.visor_scene_summary,
                        dirLabel,
                        qualLabel,
                        frameLabel,
                        analysis.highlightClipPct,
                    ),
                    color = Color(0xFFECEFF4),
                    style = MaterialTheme.typography.labelSmall,
                )
                MiniHistogramCanvas(
                    histogram = analysis.histogram32,
                    modifier = Modifier.fillMaxWidth().height(26.dp),
                )
            }
        }
    }
}

@Composable
private fun MiniHistogramCanvas(
    histogram: IntArray,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val bins = histogram.size.coerceAtLeast(1)
        val barW = size.width / bins.toFloat()
        histogram.forEachIndexed { idx, value ->
            val norm = (value / 100f).coerceIn(0f, 1f)
            val barH = norm * size.height
            val color = when {
                idx >= bins - 2 && norm > 0.08f -> Color(0xFFFF6B6B)
                idx <= 1 && norm > 0.12f -> Color(0xFF56B4E9)
                else -> Color(0xCCF5A623)
            }
            drawRect(
                color = color,
                topLeft = Offset(idx * barW + 0.5f, size.height - barH),
                size = Size((barW - 1f).coerceAtLeast(1f), barH),
            )
        }
    }
}

private fun ViewfinderOverlayMode.toShaderMode(): ViewfinderShaderMode = when (this) {
    ViewfinderOverlayMode.OFF -> ViewfinderShaderMode.OFF
    ViewfinderOverlayMode.FOCUS_PEAKING -> ViewfinderShaderMode.FOCUS_PEAKING
    ViewfinderOverlayMode.ZEBRAS -> ViewfinderShaderMode.ZEBRAS
    ViewfinderOverlayMode.FALSE_COLOR -> ViewfinderShaderMode.FALSE_COLOR
    ViewfinderOverlayMode.BOKEH_PREVIEW -> ViewfinderShaderMode.BOKEH_PREVIEW
}
