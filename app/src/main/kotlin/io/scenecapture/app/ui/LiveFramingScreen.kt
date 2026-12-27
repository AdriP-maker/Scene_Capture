package io.scenecapture.app.ui

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.view.Surface
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import io.scenecapture.app.R
import io.scenecapture.app.ui.components.ApplePillChip
import io.scenecapture.app.ui.components.LensParameterCapsule
import io.scenecapture.app.ui.components.TactileLensDial
import io.scenecapture.app.ui.components.appleSwitchColors
import io.scenecapture.app.ui.icons.OpticalIcons
import io.scenecapture.app.ui.theme.DarkOpticalColors
import io.scenecapture.app.ui.theme.LocalOpticalColors
import io.scenecapture.app.ui.theme.OpticalPalette
import io.scenecapture.camera.hal.Camera2SessionController
import io.scenecapture.camera.hal.CameraSessionState
import io.scenecapture.camera.hal.DeviceCameraReport
import io.scenecapture.camera.hal.LevelReading
import io.scenecapture.camera.hal.PhysicalLensSelector
import io.scenecapture.camera.hal.selectionKey
import io.scenecapture.core.astro.LightPhase
import io.scenecapture.core.astro.SolarCalculator
import io.scenecapture.core.catalog.CameraSpec
import io.scenecapture.core.catalog.CatalogRepository
import io.scenecapture.core.catalog.CompatibleLens
import io.scenecapture.core.catalog.LensSpec
import io.scenecapture.core.data.AspectMask
import io.scenecapture.core.data.CompositionGuide
import io.scenecapture.core.data.SimulatedFrameOrientation
import io.scenecapture.core.data.UserPreferences
import io.scenecapture.core.data.ViewfinderOverlayMode
import io.scenecapture.core.exposure.CameraExposureLimits
import io.scenecapture.core.exposure.ExposureMode
import io.scenecapture.core.exposure.ExposureSolver
import io.scenecapture.core.exposure.LinearCalibrationFit
import io.scenecapture.core.optics.BokehPhysics
import io.scenecapture.core.optics.CircleOfConfusion
import io.scenecapture.core.optics.CocCriterion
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
import java.time.Instant
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.tan

private enum class ActiveVisorDial { NONE, FOCAL, APERTURE, FOCUS }

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun LiveFramingScreen(
    repository: CatalogRepository,
    compatibleLenses: List<CompatibleLens>,
    camera: CameraSpec,
    entry: CompatibleLens,
    focalMm: Double,
    aperture: Double,
    focusDistanceM: Double,
    onFocalChange: (Double) -> Unit,
    onApertureChange: (Double) -> Unit,
    onFocusDistanceChange: (Double) -> Unit,
    onCameraSelected: (CameraSpec) -> Unit,
    onLensSelected: (CompatibleLens) -> Unit,
    onActivateKit: (cameraId: String, lensId: String, adapterId: String?) -> Unit,
    onCocCriterionChange: (CocCriterion) -> Unit,
    onOpenSolarSchedule: () -> Unit,
    onOpenQuickGuide: () -> Unit,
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
    fallbackLiveEv100: Double? = null,
    cameraController: Camera2SessionController,
    levelReading: LevelReading,
    thermalBudget: ThermalBudget,
    onResumeFromThermal: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var activeDial by remember { mutableStateOf(ActiveVisorDial.NONE) }
    var toolsTrayOpen by remember { mutableStateOf(false) }
    var showQuickGearSheet by remember { mutableStateOf(false) }
    var showOpticsSheet by remember { mutableStateOf(false) }
    var tapFocusNorm by remember { mutableStateOf<Offset?>(null) }

    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val displayRotationDeg = remember(configuration.orientation) { context.getDisplayRotationDeg() }
    val isDevicePortrait = configuration.orientation != Configuration.ORIENTATION_LANDSCAPE

    val isZoomLens = entry.lens.focalLengthMm.min < entry.lens.focalLengthMm.max
    LaunchedEffect(isZoomLens) {
        if (!isZoomLens && activeDial == ActiveVisorDial.FOCAL) {
            activeDial = ActiveVisorDial.NONE
        }
    }

    val sensorW: Double
    val sensorH: Double
    val firstCropMode = camera.cropModes?.firstOrNull()
    if (entry.requiresCropMode && firstCropMode != null) {
        sensorW = firstCropMode.widthMm
        sensorH = firstCropMode.heightMm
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

    val lockIntact = liveMeta?.lensLockIntact ?: true

    val limits = CameraExposureLimits(
        minIso = camera.iso?.nativeMin ?: 100,
        maxIso = camera.iso?.nativeMax ?: 12800,
        fastestShutterS = camera.shutter?.mechanicalFastestS ?: 0.00025,
        slowestShutterS = camera.shutter?.slowestS ?: 30.0,
    )
    val probeFocalMm = selectedLensInfo?.lens?.primaryFocalMm?.toDouble()?.takeIf { it.isFinite() && it > 0.0 } ?: 5.4
    val probeSensorW = selectedLensInfo?.lens?.activeSensorWidthMm?.toDouble()?.takeIf { it.isFinite() && it > 0.0 } ?: 8.16
    val probeSensorH = selectedLensInfo?.lens?.activeSensorHeightMm?.toDouble()?.takeIf { it.isFinite() && it > 0.0 } ?: 6.12
    val activeCal = repository.findMatchingCalibration(
        manufacturer = report.manufacturer,
        model = report.model,
        focalMm = probeFocalMm,
        sensorWidthMm = probeSensorW,
        sensorHeightMm = probeSensorH,
        preferredId = prefs.selectedCalibrationId,
    )
    val rawLiveEv = liveMeta?.ev100?.takeIf { it.isFinite() } ?: fallbackLiveEv100
    val quickRec = rawLiveEv?.let { rawEv ->
        val isoOffset = repository.isoOffsetEvFor(camera.id, limits.minIso)
        val adjustedEv = if (prefs.meterCalibratedMode && activeCal != null) {
            LinearCalibrationFit(
                slope = activeCal.meter.slope,
                interceptEv = activeCal.meter.interceptEv,
                rSquared = activeCal.meter.rSquared,
                sampleCount = activeCal.meter.samples,
            ).apply(rawEv, cameraIsoOffsetEv = isoOffset) + prefs.evCompensation
        } else {
            rawEv + prefs.evCompensation
        }
        ExposureSolver.solve(
            ev100 = adjustedEv,
            mode = ExposureMode.AperturePriority(
                aperture = aperture,
                targetIso = null,
                equivalentFocalMm = eqFocal35,
            ),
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

    val panelEnter = expandVertically(
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
    ) + fadeIn()
    val panelExit = shrinkVertically(
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
    ) + fadeOut()

    // El visor de cámara siempre conserva paleta oscura estilo Apple Camera / Halide
    CompositionLocalProvider(LocalOpticalColors provides DarkOpticalColors) {
        BoxWithConstraints(modifier = modifier.fillMaxSize().background(OpticalPalette.CarbonBlack)) {
            val containerAspect = maxWidth / maxHeight.coerceAtLeast(1.dp)
            val cropScaleX = if (containerAspect < uprightAspect) {
                (containerAspect / uprightAspect).coerceIn(0.25f, 1f)
            } else {
                1f
            }
            val cropScaleY = if (containerAspect > uprightAspect) {
                (uprightAspect / containerAspect).coerceIn(0.25f, 1f)
            } else {
                1f
            }
            val croppedHfov = 2.0 * Math.toDegrees(atan(tan(Math.toRadians(hwScreenHfov / 2.0)) * cropScaleX))
            val croppedVfov = 2.0 * Math.toDegrees(atan(tan(Math.toRadians(hwScreenVfov / 2.0)) * cropScaleY))
            val fitsFullBleed = (simScreenHfov <= croppedHfov && simScreenVfov <= croppedVfov) ||
                (simScreenHfov > hwScreenHfov || simScreenVfov > hwScreenVfov)
            val activeHwHfov = if (fitsFullBleed) croppedHfov else hwScreenHfov
            val activeHwVfov = if (fitsFullBleed) croppedVfov else hwScreenVfov
            val mapping = FrameMapping.mapSimulatedToHardwareFov(
                simulatedHfovDeg = simScreenHfov,
                simulatedVfovDeg = simScreenVfov,
                hardwareHfovDeg = activeHwHfov,
                hardwareVfovDeg = activeHwVfov,
            )
            val matchHeightFirst = containerAspect > uprightAspect
            val hudMaxHeight = when {
                toolsTrayOpen -> maxHeight * 0.62f
                configuration.fontScale >= 1.5f -> maxHeight * 0.50f
                else -> maxHeight * 0.42f
            }

            // 1. Viewport óptico edge-to-edge (sin franjas negras cuando el encuadre cabe tras center-crop)
            val viewportModifier = if (fitsFullBleed) {
                Modifier.fillMaxSize()
            } else {
                Modifier
                    .align(Alignment.Center)
                    .aspectRatio(uprightAspect, matchHeightConstraintsFirst = matchHeightFirst)
            }
            Box(
                modifier = viewportModifier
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
                    val shaderMode = effectiveOverlayMode.toShaderMode()
                    val activeCropX = if (fitsFullBleed) cropScaleX else 1f
                    val activeCropY = if (fitsFullBleed) cropScaleY else 1f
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
                            view.setViewportCrop(activeCropX, activeCropY)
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
                            view.setViewportCrop(activeCropX, activeCropY)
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

        // 2. Callout central solo cuando falta permiso o hay pausa crítica
        if (thermalBudget.pauseCamera) {
            Surface(
                color = OpticalPalette.GlassHud,
                shape = RoundedCornerShape(20.dp),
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
                    Button(onClick = onResumeFromThermal, shape = CircleShape) {
                        Text(stringResource(R.string.action_resume_camera))
                    }
                }
            }
        } else if (!hasCameraPermission || selectedLensInfo == null) {
            Surface(
                color = OpticalPalette.GlassHud,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.align(Alignment.Center).padding(24.dp),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                ) {
                    Text(
                        stringResource(R.string.visor_simulated_canvas),
                        color = OpticalPalette.MutedSilver,
                        style = MaterialTheme.typography.bodySmall,
                    )
                    if (!hasCameraPermission) {
                        Button(onClick = onRequestPermission, shape = CircleShape) {
                            Text(stringResource(R.string.action_grant_camera))
                        }
                    }
                }
            }
        }

        // 3. Barra superior flotante limpia: selector de equipo + fase solar + ayuda (+ alertas solo por excepción)
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Selector rápido de Cámara + Lente (sin salir del visor)
                Surface(
                    onClick = { showQuickGearSheet = true },
                    color = OpticalPalette.GlassPill,
                    shape = CircleShape,
                    border = BorderStroke(0.5.dp, OpticalPalette.SpecularRim),
                    modifier = Modifier.weight(1f).testTag("visor_kit_switcher"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "${camera.brand} ${camera.model} · ${compactLensLabel(entry.lens)}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = OpticalPalette.BoneWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).padding(end = 6.dp),
                        )
                        Icon(
                            imageVector = OpticalIcons.ChevronDown,
                            contentDescription = null,
                            tint = OpticalPalette.MutedSilver,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }

                // Fase solar actual (acceso directo a Hora Dorada)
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
                val solarTint = when (solarPos.phase) {
                    LightPhase.GOLDEN_HOUR -> OpticalPalette.OpticalAmber
                    LightPhase.BLUE_HOUR -> OpticalPalette.PrecisionCyan
                    LightPhase.DAYLIGHT -> OpticalPalette.BoneWhite
                    else -> OpticalPalette.MutedSilver
                }
                Surface(
                    onClick = onOpenSolarSchedule,
                    color = OpticalPalette.GlassPill,
                    shape = CircleShape,
                    border = BorderStroke(0.5.dp, OpticalPalette.SpecularRim),
                    modifier = Modifier.testTag("visor_solar_pill"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = OpticalIcons.LightAndSun,
                            contentDescription = null,
                            tint = solarTint,
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = solarPhaseLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = solarTint,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }

                // Botón '?' para reabrir la guía visual de 3 pasos
                Surface(
                    onClick = onOpenQuickGuide,
                    color = OpticalPalette.GlassPill,
                    shape = CircleShape,
                    border = BorderStroke(0.5.dp, OpticalPalette.SpecularRim),
                    modifier = Modifier.size(36.dp).testTag("visor_help_btn"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = OpticalIcons.HelpCircle,
                            contentDescription = stringResource(R.string.visor_help_cd),
                            tint = OpticalPalette.MutedSilver,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            // Alertas solo por excepción (nada de LEVEL_3 ni fps nominales estorbando)
            if (thermalBudget.level.severity >= ThermalLevel.MODERATE.severity) {
                val warnColor = if (thermalBudget.level.severity >= ThermalLevel.SEVERE.severity) {
                    OpticalPalette.AlertRed
                } else {
                    OpticalPalette.OpticalAmber
                }
                StatusPill(
                    text = "$thermalLabel · ${thermalBudget.targetFpsMax}\u00A0fps",
                    bg = OpticalPalette.GlassPill,
                    fg = warnColor,
                )
            }

            if (mapping is FrameMappingResult.HardwareFovExceeded) {
                StatusPill(
                    text = stringResource(
                        R.string.visor_fov_exceeded,
                        mapping.missingHorizontalDeg,
                        mapping.missingVerticalDeg,
                    ),
                    bg = OpticalPalette.AlertRedContainer.copy(alpha = 0.92f),
                    fg = Color(0xFFFFC4C4),
                )
            }

            if (!lockIntact) {
                StatusPill(
                    text = stringResource(R.string.visor_lens_unlocked),
                    bg = OpticalPalette.AmberContainer.copy(alpha = 0.92f),
                    fg = OpticalPalette.OnAmberContainer,
                )
            }

            if (hasCameraPermission && !thermalBudget.pauseCamera && levelReading.available && levelReading.isLevel) {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    StatusPill(
                        text = "${stringResource(R.string.visor_level_ok)} ${ltrIsolate("${fmt(levelReading.rollDeg.toDouble(), 1)}°")}",
                        bg = Color(0xCC102E1D),
                        fg = OpticalPalette.LevelGreen,
                    )
                }
            }

            if (effectiveOverlayMode == ViewfinderOverlayMode.FALSE_COLOR) {
                Surface(
                    color = OpticalPalette.GlassPill,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.testTag("visor_ire_legend"),
                ) {
                    Text(
                        text = stringResource(R.string.visor_ire_legend),
                        color = OpticalPalette.BoneWhite,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }

            if (effectiveOverlayMode == ViewfinderOverlayMode.BOKEH_PREVIEW) {
                Surface(
                    color = OpticalPalette.GlassPill,
                    shape = CircleShape,
                    modifier = Modifier.testTag("visor_bokeh_pill"),
                ) {
                    Text(
                        text = stringResource(
                            R.string.visor_bokeh_pill,
                            ltrIsolate(fmt(bokehParams.blurDiskMm, 2)),
                            ltrIsolate(fmt(effectiveOptics.aperture, 1)),
                        ),
                        color = OpticalPalette.OpticalAmber,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                    )
                }
            }

            if (bokehThrottled && thermalBudget.allowGpuOverlays) {
                StatusPill(
                    text = stringResource(R.string.visor_thermal_bokeh_paused),
                    bg = OpticalPalette.AmberContainer.copy(alpha = 0.92f),
                    fg = OpticalPalette.OnAmberContainer,
                )
            }

            if (assistThrottled) {
                StatusPill(
                    text = stringResource(R.string.visor_thermal_assist_paused),
                    bg = OpticalPalette.AmberContainer.copy(alpha = 0.92f),
                    fg = OpticalPalette.OnAmberContainer,
                )
            }

            if (effectiveSceneAssist) {
                SceneAssistCard(
                    analysis = sceneAnalysis,
                    modifier = Modifier.testTag("visor_scene_assist_card"),
                )
            }
        }

        // 4. Consola óptica inferior flotante de vidrio oscuro (fiel a `stitch_v060_visor.png`)
        Surface(
            color = OpticalPalette.GlassConsole,
            shape = RoundedCornerShape(28.dp),
            border = BorderStroke(0.5.dp, OpticalPalette.SpecularRim),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp)
                .heightIn(max = hudMaxHeight),
        ) {
            // unslop-anything-ignore unvirtualized-list -- bounded enum chips (≤5 items per row) inside compact console drawer
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(top = 12.dp, bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Resumen inmediato en lenguaje humano: Zona nítida + Exposición sugerida tabular
                val nearStr = formatMeters(dof.nearLimitMm / 1000.0).replace(" ", "\u00A0")
                val farStr = if (dof.isInfiniteFar) "∞" else formatMeters(dof.farLimitMm / 1000.0).replace(" ", "\u00A0")

                FlowRow(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(end = 10.dp),
                    ) {
                        Surface(
                            color = OpticalPalette.LevelGreen,
                            shape = CircleShape,
                            // unslop-anything-ignore status-dot -- live in-focus indicator paired with 'Nítido:' text label
                            modifier = Modifier.padding(top = 5.dp).size(7.dp),
                        ) {}
                        Text(
                            text = stringResource(
                                R.string.visor_sharp_zone,
                                ltrIsolate(nearStr),
                                ltrIsolate(farStr),
                            ),
                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = FontFamily.Monospace),
                            fontWeight = FontWeight.SemiBold,
                            color = OpticalPalette.LevelGreen,
                        )
                    }

                    val rightSummary = if (quickRec != null) {
                        val shutterNbsp = quickRec.shutterLabel.replace(" ", "\u00A0")
                        ltrIsolate("$shutterNbsp · ISO\u00A0${quickRec.iso}")
                    } else {
                        ltrIsolate("eq.\u00A0${fmt(eqFocal35, 0)}\u00A0mm")
                    }
                    Text(
                        text = rightSummary,
                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = FontFamily.Monospace),
                        fontWeight = FontWeight.Bold,
                        color = OpticalPalette.BoneWhite,
                    )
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
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }

                // Único dial táctil activo a la vez (patrón Halide / AgBr en open-ui)
                AnimatedVisibility(
                    visible = activeDial == ActiveVisorDial.FOCAL && isZoomLens,
                    enter = panelEnter,
                    exit = panelExit,
                ) {
                    TactileLensDial(
                        label = stringResource(R.string.visor_focal_label, fmt(focalMm, 0)),
                        valueText = "${fmt(focalMm, 0)} mm (eq. ${fmt(eqFocal35, 0)})",
                        value = focalMm.toFloat(),
                        valueRange = entry.lens.focalLengthMm.min.toFloat()..entry.lens.focalLengthMm.max.toFloat(),
                        fineStep = 1f,
                        onValueChange = { onFocalChange(it.toDouble()) },
                        dialTag = "visor_focal_slider",
                    )
                }

                AnimatedVisibility(
                    visible = activeDial == ActiveVisorDial.APERTURE,
                    enter = panelEnter,
                    exit = panelExit,
                ) {
                    val safeApLo = minOf(minF, maxF).toFloat()
                    val safeApHi = maxOf(minF, maxF).toFloat()
                    TactileLensDial(
                        label = stringResource(R.string.visor_aperture_label, fmt(aperture, 1), fmt(minOf(minF, maxF), 1)),
                        valueText = "f/${fmt(aperture, 1)}",
                        value = aperture.toFloat().coerceIn(safeApLo, safeApHi),
                        valueRange = safeApLo..safeApHi,
                        fineStep = 0.3f,
                        onValueChange = { onApertureChange(it.toDouble()) },
                        dialTag = "visor_aperture_slider",
                    )
                }

                AnimatedVisibility(
                    visible = activeDial == ActiveVisorDial.FOCUS,
                    enter = panelEnter,
                    exit = panelExit,
                ) {
                    val safeMfdF = entry.lens.minFocusDistanceM.toFloat().takeIf { it.isFinite() && it > 0.01f } ?: 0.5f
                    val focusHi = maxOf(20f, safeMfdF + 1f)
                    TactileLensDial(
                        label = stringResource(R.string.visor_focus_label, ltrIsolate(formatMeters(focusDistanceM))),
                        valueText = formatMeters(focusDistanceM),
                        value = focusDistanceM.toFloat().coerceIn(safeMfdF, focusHi),
                        valueRange = safeMfdF..focusHi,
                        fineStep = 0.25f,
                        onValueChange = { onFocusDistanceChange(it.toDouble()) },
                        dialTag = "visor_focus_slider",
                    )
                }

                // Bandeja compacta de herramientas visuales (Guías, Aspecto, GPU, Escena, Lente físico)
                AnimatedVisibility(
                    visible = toolsTrayOpen,
                    enter = panelEnter,
                    exit = panelExit,
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                stringResource(R.string.visor_frame_orientation),
                                style = MaterialTheme.typography.labelSmall,
                                color = OpticalPalette.MutedSilver,
                            )
                            SimulatedFrameOrientation.entries.forEach { orient ->
                                val label = when (orient) {
                                    SimulatedFrameOrientation.LANDSCAPE -> stringResource(R.string.frame_orient_landscape)
                                    SimulatedFrameOrientation.PORTRAIT -> stringResource(R.string.frame_orient_portrait)
                                    SimulatedFrameOrientation.FOLLOW_DEVICE -> stringResource(R.string.frame_orient_auto)
                                }
                                ApplePillChip(
                                    selected = prefs.frameOrientation == orient,
                                    onClick = { onFrameOrientationChange(orient) },
                                    label = label,
                                )
                            }
                        }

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
                                ApplePillChip(
                                    selected = prefs.compositionGuide == guide,
                                    onClick = { onGuideChange(guide) },
                                    label = label,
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
                                ApplePillChip(
                                    selected = prefs.aspectMask == mask,
                                    onClick = { onAspectChange(mask) },
                                    label = label,
                                )
                            }
                            ApplePillChip(
                                selected = prefs.showSafeZones,
                                onClick = { onSafeZonesToggle(!prefs.showSafeZones) },
                                label = stringResource(R.string.visor_safe_zones),
                            )
                            ApplePillChip(
                                selected = prefs.spotMetering,
                                onClick = { onSpotMeteringToggle(!prefs.spotMetering) },
                                label = stringResource(R.string.visor_spot),
                            )
                        }

                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                stringResource(R.string.visor_gpu_label),
                                style = MaterialTheme.typography.labelSmall,
                                color = OpticalPalette.MutedSilver,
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
                                ApplePillChip(
                                    selected = prefs.overlayMode == mode,
                                    onClick = { onOverlayModeChange(mode) },
                                    modifier = Modifier.testTag(tag),
                                    label = stringResource(labelRes),
                                )
                            }
                        }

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
                                color = OpticalPalette.BoneWhite,
                            )
                            Switch(
                                checked = prefs.sceneAssistEnabled,
                                onCheckedChange = null,
                                colors = appleSwitchColors(),
                            )
                        }

                        if (report.backLenses.size > 1) {
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                ApplePillChip(
                                    selected = prefs.pinnedPhysicalLensKey == null,
                                    onClick = { onPinLens(null) },
                                    label = stringResource(R.string.visor_lock_auto),
                                )
                                report.backLenses.forEach { pl ->
                                    val key = pl.selectionKey()
                                    ApplePillChip(
                                        selected = prefs.pinnedPhysicalLensKey == key,
                                        onClick = { onPinLens(key) },
                                        label = "${fmt(pl.equivalentFocal35Mm, 0)}\u00A0mm",
                                    )
                                }
                            }
                        }
                    }
                }

                // 3 Cápsulas primarias del lente (Focal · Apertura · Enfoque)
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LensParameterCapsule(
                        title = stringResource(R.string.visor_capsule_focal),
                        valueText = "${fmt(focalMm, 0)} mm",
                        selected = activeDial == ActiveVisorDial.FOCAL,
                        enabled = isZoomLens,
                        onClick = {
                            toolsTrayOpen = false
                            activeDial = if (activeDial == ActiveVisorDial.FOCAL) {
                                ActiveVisorDial.NONE
                            } else {
                                ActiveVisorDial.FOCAL
                            }
                        },
                        modifier = Modifier.weight(1f).testTag("visor_capsule_focal"),
                    )
                    LensParameterCapsule(
                        title = stringResource(R.string.visor_capsule_aperture),
                        valueText = "f/${fmt(aperture, 1)}",
                        selected = activeDial == ActiveVisorDial.APERTURE,
                        onClick = {
                            toolsTrayOpen = false
                            activeDial = if (activeDial == ActiveVisorDial.APERTURE) {
                                ActiveVisorDial.NONE
                            } else {
                                ActiveVisorDial.APERTURE
                            }
                        },
                        modifier = Modifier.weight(1f).testTag("visor_capsule_aperture"),
                    )
                    LensParameterCapsule(
                        title = stringResource(R.string.visor_capsule_focus),
                        valueText = formatMeters(focusDistanceM),
                        selected = activeDial == ActiveVisorDial.FOCUS,
                        onClick = {
                            toolsTrayOpen = false
                            activeDial = if (activeDial == ActiveVisorDial.FOCUS) {
                                ActiveVisorDial.NONE
                            } else {
                                ActiveVisorDial.FOCUS
                            }
                        },
                        modifier = Modifier.weight(1f).testTag("visor_capsule_focus"),
                    )
                }

                // Barra inferior de acciones secundarias compactas y centradas (stitch_v060_visor.png)
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                ) {
                    ConsoleActionButton(
                        icon = OpticalIcons.ToolsLayers,
                        label = stringResource(R.string.visor_tools_btn),
                        active = toolsTrayOpen,
                        onClick = {
                            activeDial = ActiveVisorDial.NONE
                            toolsTrayOpen = !toolsTrayOpen
                        },
                        modifier = Modifier.testTag("visor_controls_header"),
                    )
                    ConsoleActionButton(
                        icon = OpticalIcons.OpticsRuler,
                        label = stringResource(R.string.visor_details_btn),
                        active = showOpticsSheet,
                        onClick = { showOpticsSheet = true },
                        modifier = Modifier.testTag("visor_optics_details_btn"),
                    )
                }
            }
        }
        }
    }

    // Hoja deslizable: Cambio rápido de Kit / Cámara / Lente (sin bordes, lista virtualizada)
    if (showQuickGearSheet) {
        ModalBottomSheet(
            onDismissRequest = { showQuickGearSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            containerColor = OpticalPalette.AnodizedSurface,
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    Text(
                        stringResource(R.string.visor_quick_gear_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 4.dp, bottom = 2.dp),
                    )
                }

                if (repository.kits.isNotEmpty()) {
                    item {
                        Text(
                            stringResource(R.string.gear_section_kits),
                            style = MaterialTheme.typography.labelMedium,
                            color = OpticalPalette.MutedSilver,
                        )
                    }
                    items(repository.kits, key = { "kit_${it.id}" }) { kit ->
                        val camObj = repository.findCamera(kit.camera)
                        val camName = camObj?.let { "${it.brand} ${it.model}" } ?: kit.camera
                        val firstLens = kit.lenses.firstOrNull() ?: CatalogRepository.DEFAULT_LENS_ID
                        val lensName = repository.findLens(firstLens)?.model ?: firstLens
                        val isActive = prefs.selectedCameraId == kit.camera && kit.lenses.contains(prefs.selectedLensId)
                        Surface(
                            onClick = {
                                onActivateKit(kit.camera, firstLens, kit.adapters.firstOrNull())
                                showQuickGearSheet = false
                            },
                            color = if (isActive) OpticalPalette.MachinedHigh else OpticalPalette.MachinedElevated,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    kit.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isActive) OpticalPalette.OpticalAmber else OpticalPalette.BoneWhite,
                                )
                                Text(
                                    "$camName · $lensName",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = OpticalPalette.MutedSilver,
                                )
                            }
                        }
                    }
                }

                item {
                    Text(
                        stringResource(R.string.gear_tab_lenses),
                        style = MaterialTheme.typography.labelMedium,
                        color = OpticalPalette.MutedSilver,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
                items(compatibleLenses, key = { "${it.lens.id}_${it.adapter?.id ?: "native"}" }) { compat ->
                    val selected = compat.lens.id == entry.lens.id && compat.adapter?.id == entry.adapter?.id
                    val adapterSuffix = compat.adapter?.let { " · ${it.model}" } ?: ""
                    Surface(
                        onClick = {
                            onLensSelected(compat)
                            showQuickGearSheet = false
                        },
                        color = if (selected) OpticalPalette.MachinedHigh else OpticalPalette.MachinedElevated,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "${compat.lens.brand} ${compat.lens.model}$adapterSuffix",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (selected) OpticalPalette.OpticalAmber else OpticalPalette.BoneWhite,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        )
                    }
                }
                item { Spacer(Modifier.height(20.dp)) }
            }
        }
    }

    // Hoja deslizable: Detalles ópticos y calculadora completa (antigua pestaña Óptica integrada)
    if (showOpticsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showOpticsSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            containerColor = OpticalPalette.AnodizedSurface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
            ) {
                CalculatorScreen(
                    repository = repository,
                    selectedCamera = camera,
                    compatibleLenses = compatibleLenses,
                    selectedEntry = entry,
                    focalMm = focalMm,
                    aperture = aperture,
                    focusDistanceM = focusDistanceM,
                    cocCriterion = prefs.cocCriterion,
                    onCameraSelected = onCameraSelected,
                    onLensSelected = onLensSelected,
                    onFocalChange = onFocalChange,
                    onApertureChange = onApertureChange,
                    onFocusDistanceChange = onFocusDistanceChange,
                    onCocCriterionChange = onCocCriterionChange,
                    cameraReport = report,
                    scrollable = false,
                )
                Spacer(Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun ConsoleActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        color = if (active) OpticalPalette.MachinedHigh else OpticalPalette.LensChipBg.copy(alpha = 0.88f),
        shape = CircleShape,
        border = BorderStroke(0.5.dp, OpticalPalette.CardRim),
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (active) OpticalPalette.OpticalAmber else OpticalPalette.BoneWhite,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold,
                color = if (active) OpticalPalette.OpticalAmber else OpticalPalette.BoneWhite,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun compactLensLabel(lens: LensSpec): String {
    val fMin = lens.focalLengthMm.min
    val fMax = lens.focalLengthMm.max
    return if (fMin < fMax) {
        "${fmt(fMin, 0)}-${fmt(fMax, 0)}mm"
    } else {
        "${fmt(fMin, 0)}mm"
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
    val alertRedColor = OpticalPalette.AlertRed
    val opticalAmberColor = OpticalPalette.OpticalAmber
    val levelGreenColor = OpticalPalette.LevelGreen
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

        val maskColor = Color(0x88000000)
        drawRect(color = maskColor, topLeft = Offset.Zero, size = Size(w, top))
        drawRect(color = maskColor, topLeft = Offset(0f, bottom), size = Size(w, h - bottom))
        drawRect(color = maskColor, topLeft = Offset(0f, top), size = Size(left, frameH))
        drawRect(color = maskColor, topLeft = Offset(right, top), size = Size(w - right, frameH))

        val borderColor = when {
            !lockIntact -> Color(0xFFFFB74D)
            exceeded -> alertRedColor
            else -> opticalAmberColor
        }
        val stroke = if (exceeded) {
            Stroke(width = 2.6f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(16f, 10f), 0f))
        } else {
            Stroke(width = 2.2f)
        }
        drawRect(
            color = borderColor,
            topLeft = Offset(left, top),
            size = Size(frameW, frameH),
            style = stroke,
        )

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

        val guideColor = Color(0x70FFFFFF)
        when (guide) {
            CompositionGuide.NONE -> Unit
            CompositionGuide.RULE_OF_THIRDS -> {
                for (i in 1..2) {
                    val x = left + frameW * (i / 3f)
                    val y = top + frameH * (i / 3f)
                    drawLine(guideColor, Offset(x, top), Offset(x, bottom), 1.4f)
                    drawLine(guideColor, Offset(left, y), Offset(right, y), 1.4f)
                }
            }
            CompositionGuide.GOLDEN_RATIO -> {
                val phi = 0.381966f
                drawLine(guideColor, Offset(left + frameW * phi, top), Offset(left + frameW * phi, bottom), 1.4f)
                drawLine(guideColor, Offset(left + frameW * (1f - phi), top), Offset(left + frameW * (1f - phi), bottom), 1.4f)
                drawLine(guideColor, Offset(left, top + frameH * phi), Offset(right, top + frameH * phi), 1.4f)
                drawLine(guideColor, Offset(left, top + frameH * (1f - phi)), Offset(right, top + frameH * (1f - phi)), 1.4f)
            }
            CompositionGuide.DIAGONALS -> {
                drawLine(guideColor, Offset(left, top), Offset(right, bottom), 1.4f)
                drawLine(guideColor, Offset(right, top), Offset(left, bottom), 1.4f)
            }
            CompositionGuide.CENTER_CROSS -> {
                val cx = left + frameW / 2f
                val cy = top + frameH / 2f
                drawLine(guideColor, Offset(cx - 28f, cy), Offset(cx + 28f, cy), 2f)
                drawLine(guideColor, Offset(cx, cy - 28f), Offset(cx, cy + 28f), 2f)
            }
        }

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

        if (showSpotReticle) {
            val radius = minOf(w, h) * 0.06f
            drawCircle(
                color = Color(0xCC56B4E9),
                radius = radius,
                center = Offset(w / 2f, h / 2f),
                style = Stroke(2f),
            )
        }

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

        if (bokehFocusTarget != null) {
            val cx = bokehFocusTarget.x * w
            val cy = bokehFocusTarget.y * h
            val radius = minOf(w, h) * 0.065f
            drawCircle(
                color = opticalAmberColor,
                radius = radius,
                center = Offset(cx, cy),
                style = Stroke(width = 3f),
            )
            drawLine(opticalAmberColor, Offset(cx - 10f, cy), Offset(cx + 10f, cy), 2f)
            drawLine(opticalAmberColor, Offset(cx, cy - 10f), Offset(cx, cy + 10f), 2f)
        }

        if (showHorizonLevel && levelReading.available) {
            val isFlat = abs(levelReading.rollDeg) <= 0.5f
            val levelColor = if (isFlat) levelGreenColor else Color(0xAAFFFFFF)
            val cx = w / 2f
            val cy = h / 2f
            val halfSpan = minOf(w, h) * 0.14f
            rotate(degrees = -levelReading.rollDeg.coerceIn(-45f, 45f), pivot = Offset(cx, cy)) {
                drawLine(levelColor, Offset(cx - halfSpan, cy), Offset(cx - 18f, cy), 2.2f)
                drawLine(levelColor, Offset(cx + 18f, cy), Offset(cx + halfSpan, cy), 2.2f)
            }
            if (isFlat) {
                drawCircle(levelGreenColor, radius = 5f, center = Offset(cx, cy))
            }
        }
    }
}

@Composable
private fun StatusPill(text: String, bg: Color, fg: Color) {
    Surface(
        color = bg,
        shape = CircleShape,
    ) {
        Text(
            text = text,
            color = fg,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
        )
    }
}

@Composable
private fun SceneAssistCard(
    analysis: SceneAnalysisResult?,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = OpticalPalette.GlassPill,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (analysis == null) {
                Text(
                    text = stringResource(R.string.visor_scene_analyzing),
                    color = OpticalPalette.PrecisionCyan,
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
                    color = OpticalPalette.BoneWhite,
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
    val alertRedColor = OpticalPalette.AlertRed
    val cyanColor = OpticalPalette.PrecisionCyan
    val amberColor = OpticalPalette.OpticalAmber.copy(alpha = 0.85f)
    Canvas(modifier = modifier) {
        val bins = histogram.size.coerceAtLeast(1)
        val barW = size.width / bins.toFloat()
        histogram.forEachIndexed { idx, value ->
            val norm = (value / 100f).coerceIn(0f, 1f)
            val barH = norm * size.height
            val color = when {
                idx >= bins - 2 && norm > 0.08f -> alertRedColor
                idx <= 1 && norm > 0.12f -> cyanColor
                else -> amberColor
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
