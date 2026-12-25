package io.scenecapture.app.ui

import android.view.SurfaceHolder
import android.view.SurfaceView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import io.scenecapture.app.R
import io.scenecapture.camera.hal.Camera2SessionController
import io.scenecapture.camera.hal.CameraSessionState
import io.scenecapture.camera.hal.DeviceCameraReport
import io.scenecapture.camera.hal.LevelReading
import io.scenecapture.camera.hal.PhysicalLensSelector
import io.scenecapture.camera.hal.selectionKey
import io.scenecapture.core.catalog.CameraSpec
import io.scenecapture.core.catalog.CompatibleLens
import io.scenecapture.core.data.AspectMask
import io.scenecapture.core.data.CompositionGuide
import io.scenecapture.core.data.UserPreferences
import io.scenecapture.core.exposure.CameraExposureLimits
import io.scenecapture.core.exposure.ExposureMode
import io.scenecapture.core.exposure.ExposureSolver
import io.scenecapture.core.optics.CircleOfConfusion
import io.scenecapture.core.optics.Diffraction
import io.scenecapture.core.optics.Dof
import io.scenecapture.core.optics.Equivalence
import io.scenecapture.core.optics.Fov
import io.scenecapture.core.optics.FrameMapping
import io.scenecapture.core.optics.FrameMappingResult
import io.scenecapture.core.thermal.ThermalBudget
import io.scenecapture.core.thermal.ThermalLevel
import kotlin.math.abs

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
    onSafeZonesToggle: (Boolean) -> Unit,
    onSpotMeteringToggle: (Boolean) -> Unit,
    onPinLens: (String?) -> Unit,
    report: DeviceCameraReport,
    hasCameraPermission: Boolean,
    onRequestPermission: () -> Unit,
    sessionState: CameraSessionState,
    cameraController: Camera2SessionController,
    levelReading: LevelReading,
    thermalBudget: ThermalBudget,
    onResumeFromThermal: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var controlsExpanded by remember { mutableStateOf(false) }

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

    val selectedLensInfo = PhysicalLensSelector.selectOptimalLens(
        lenses = report.backLenses,
        simulatedHfovDeg = fov.horizontalDeg,
        simulatedVfovDeg = fov.verticalDeg,
        pinnedKey = prefs.pinnedPhysicalLensKey,
    )

    // Abre o conmuta el lente físico cuando cambia la selección o el estado térmico.
    LaunchedEffect(
        hasCameraPermission,
        selectedLensInfo?.lens?.selectionKey(),
        thermalBudget.pauseCamera,
    ) {
        if (hasCameraPermission && selectedLensInfo != null && !thermalBudget.pauseCamera) {
            cameraController.lockAndOpen(selectedLensInfo.lens)
        }
    }

    LaunchedEffect(prefs.spotMetering, thermalBudget) {
        cameraController.updateSettings(
            spotMetering = prefs.spotMetering,
            budget = thermalBudget,
        )
    }

    val liveMeta = (sessionState as? CameraSessionState.Open)?.lastFrame
    val streamHfov = liveMeta?.streamHfovDeg?.takeIf { it > 1.0 }
        ?: (sessionState as? CameraSessionState.Open)?.stream?.streamHfovDeg?.takeIf { it > 1.0 }
        ?: selectedLensInfo?.lens?.hfovDeg
        ?: 69.0
    val streamVfov = liveMeta?.streamVfovDeg?.takeIf { it > 1.0 }
        ?: (sessionState as? CameraSessionState.Open)?.stream?.streamVfovDeg?.takeIf { it > 1.0 }
        ?: selectedLensInfo?.lens?.vfovDeg
        ?: 52.0

    val mapping = FrameMapping.mapSimulatedToHardwareFov(
        simulatedHfovDeg = fov.horizontalDeg,
        simulatedVfovDeg = fov.verticalDeg,
        hardwareHfovDeg = streamHfov,
        hardwareVfovDeg = streamVfov,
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

    Box(modifier = modifier.fillMaxSize().background(Color(0xFF0B0D10))) {
        // 1. Preview Camera2 real o lienzo simulado
        if (thermalBudget.pauseCamera) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(24.dp),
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
        } else if (hasCameraPermission && selectedLensInfo != null) {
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
                                    cameraController.lockAndOpen(selectedLensInfo.lens)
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
                                        cameraController.detachSurface()
                                    }
                                }
                            }
                        )
                    }
                },
            )
            DisposableEffect(Unit) {
                onDispose {
                    cameraController.detachSurface()
                }
            }
        } else {
            // Lienzo simulado limpio cuando aún no hay permiso o cámara física
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        stringResource(R.string.visor_simulated_canvas),
                        color = Color(0xFF6B7482),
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

        // 2. Overlays ópticos en Compose Canvas (marco FOV, máscara, guías, nivel, spot)
        FramingOverlayCanvas(
            mapping = mapping,
            guide = prefs.compositionGuide,
            aspectMask = prefs.aspectMask,
            showSafeZones = prefs.showSafeZones,
            showSpotReticle = prefs.spotMetering,
            levelReading = levelReading,
            lockIntact = lockIntact,
            modifier = Modifier.fillMaxSize(),
        )

        // 3. Barra superior de estado (lente bloqueado, térmico y avisos transparentes)
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val lensBadge = selectedLensInfo?.let {
                    val lockIcon = if (lockIntact && it.lens.hardwareSupportTier.supportsFullPhysicalControl) "●" else "○"
                    "$lockIcon ${it.lens.displayName} ${fmt(it.lens.equivalentFocal35Mm, 0)}mm"
                } ?: report.overallTier.labelEs
                StatusPill(
                    text = "$lensBadge · ${report.overallTier.name}",
                    bg = Color(0xCC111317),
                    fg = Color(0xFFECEFF4),
                )
                val thermalColor = when (thermalBudget.level) {
                    ThermalLevel.NOMINAL -> Color(0xFF4CAF50)
                    ThermalLevel.LIGHT -> Color(0xFF56B4E9)
                    ThermalLevel.MODERATE -> Color(0xFFF5A623)
                    ThermalLevel.SEVERE, ThermalLevel.CRITICAL -> Color(0xFFFF6B6B)
                }
                StatusPill(
                    text = "${thermalBudget.level.labelEs} · ${thermalBudget.targetFpsMax}fps",
                    bg = Color(0xCC111317),
                    fg = thermalColor,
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

            if (levelReading.available && levelReading.isLevel) {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    StatusPill(
                        text = "${stringResource(R.string.visor_level_ok)} ${fmt(levelReading.rollDeg.toDouble(), 1)}°",
                        bg = Color(0xCC103A1B),
                        fg = Color(0xFF81C784),
                    )
                }
            }
        }

        // 4. HUD inferior compacto + panel desplegable de controles
        Surface(
            color = Color(0xE6111317),
            shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { controlsExpanded = !controlsExpanded },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            "${camera.brand} ${camera.model} · ${fmt(focalMm, 0)}mm f/${fmt(aperture, 1)}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            "eq. ${fmt(eqFocal35, 0)}mm · DoF eq. f/${fmt(eqDofF, 1)} · " +
                                "FOV ${fmt(fov.horizontalDeg, 1)}°×${fmt(fov.verticalDeg, 1)}°",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        if (controlsExpanded) "▼ ${stringResource(R.string.visor_controls_toggle)}"
                        else "▲ ${stringResource(R.string.visor_controls_toggle)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }

                // Métricas DoF + EV rápidas en una sola línea
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    HudMetric("H", formatMeters(dof.hyperfocalMm / 1000.0))
                    HudMetric("Dn", formatMeters(dof.nearLimitMm / 1000.0))
                    HudMetric("Df", if (dof.isInfiniteFar) "∞" else formatMeters(dof.farLimitMm / 1000.0))
                    HudMetric(
                        "EV100",
                        liveMeta?.ev100?.let { fmt(it, 1) } ?: "—",
                    )
                    if (quickRec != null) {
                        HudMetric("Sug.", "${quickRec.shutterLabel} · ISO ${quickRec.iso}")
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
                                "Focal: ${fmt(focalMm, 0)} mm",
                                style = MaterialTheme.typography.labelSmall,
                            )
                            Slider(
                                value = focalMm.toFloat(),
                                onValueChange = { onFocalChange(it.toDouble()) },
                                valueRange = entry.lens.focalLengthMm.min.toFloat()..entry.lens.focalLengthMm.max.toFloat(),
                            )
                        }
                        Text(
                            "Apertura: f/${fmt(aperture, 1)} (máx. f/${fmt(minF, 1)})",
                            style = MaterialTheme.typography.labelSmall,
                        )
                        Slider(
                            value = aperture.toFloat().coerceIn(minF.toFloat(), maxF.toFloat()),
                            onValueChange = { onApertureChange(it.toDouble()) },
                            valueRange = minF.toFloat()..maxF.toFloat(),
                        )
                        Text(
                            "Enfoque: ${formatMeters(focusDistanceM)}",
                            style = MaterialTheme.typography.labelSmall,
                        )
                        Slider(
                            value = focusDistanceM.toFloat().coerceIn(entry.lens.minFocusDistanceM.toFloat(), 20f),
                            onValueChange = { onFocusDistanceChange(it.toDouble()) },
                            valueRange = entry.lens.minFocusDistanceM.toFloat()..20f,
                        )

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
                                    label = { Text(label) },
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
                                    label = { Text(label) },
                                )
                            }
                            FilterChip(
                                selected = prefs.showSafeZones,
                                onClick = { onSafeZonesToggle(!prefs.showSafeZones) },
                                label = { Text(stringResource(R.string.visor_safe_zones)) },
                            )
                            FilterChip(
                                selected = prefs.spotMetering,
                                onClick = { onSpotMeteringToggle(!prefs.spotMetering) },
                                label = { Text(stringResource(R.string.visor_spot)) },
                            )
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
                                    label = { Text(stringResource(R.string.visor_lock_auto)) },
                                )
                                report.backLenses.forEach { pl ->
                                    val key = pl.selectionKey()
                                    FilterChip(
                                        selected = prefs.pinnedPhysicalLensKey == key,
                                        onClick = { onPinLens(key) },
                                        label = { Text("${fmt(pl.equivalentFocal35Mm, 0)}mm") },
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

@Composable
private fun FramingOverlayCanvas(
    mapping: FrameMappingResult,
    guide: CompositionGuide,
    aspectMask: AspectMask,
    showSafeZones: Boolean,
    showSpotReticle: Boolean,
    levelReading: LevelReading,
    lockIntact: Boolean,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val exceeded = mapping is FrameMappingResult.HardwareFovExceeded
        val rw = mapping.widthRatio.toFloat().coerceIn(0.1f, 1.0f)
        val rh = mapping.heightRatio.toFloat().coerceIn(0.1f, 1.0f)

        val frameW = if (exceeded) w * 0.94f else w * rw
        val frameH = if (exceeded) h * 0.70f else h * rh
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

        // Nivel electrónico central
        if (levelReading.available) {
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
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = Color(0xFF9AA5B4))
        Text(value, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = Color.White)
    }
}
