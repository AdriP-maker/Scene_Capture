package io.scenecapture.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.scenecapture.app.R
import io.scenecapture.app.ui.components.AnalogEvScaleBar
import io.scenecapture.app.ui.components.AppleFormField
import io.scenecapture.app.ui.components.ApplePillChip
import io.scenecapture.app.ui.components.AppleSecondaryButton
import io.scenecapture.app.ui.components.ConfirmDeleteDialog
import io.scenecapture.app.ui.components.HairlineEvCompensationDial
import io.scenecapture.app.ui.components.InsetDivider
import io.scenecapture.app.ui.components.InstrumentSegmentedRow
import io.scenecapture.app.ui.components.appleSliderColors
import io.scenecapture.app.ui.components.appleSwitchColors
import io.scenecapture.app.ui.icons.OpticalIcons
import io.scenecapture.app.ui.theme.OpticalPalette
import io.scenecapture.camera.hal.CameraSessionState
import io.scenecapture.camera.hal.DeviceCameraReport
import io.scenecapture.camera.hal.PhysicalLensInfo
import io.scenecapture.core.astro.LightPhase
import io.scenecapture.core.astro.SolarCalculator
import io.scenecapture.core.catalog.CameraSpec
import io.scenecapture.core.catalog.CatalogRepository
import io.scenecapture.core.catalog.CompatibleLens
import io.scenecapture.core.catalog.DeviceInfoSpec
import io.scenecapture.core.catalog.EntityMeta
import io.scenecapture.core.catalog.LensSignatureSpec
import io.scenecapture.core.catalog.MeterCalibrationSpec
import io.scenecapture.core.catalog.PhoneCalibrationSpec
import io.scenecapture.core.catalog.SourceRef
import io.scenecapture.core.data.UserCatalogStore
import io.scenecapture.core.data.UserPreferences
import io.scenecapture.core.exposure.Calibration
import io.scenecapture.core.exposure.CalibrationSample
import io.scenecapture.core.exposure.CameraExposureLimits
import io.scenecapture.core.exposure.ExposureMode
import io.scenecapture.core.exposure.ExposureSolver
import io.scenecapture.core.exposure.LinearCalibrationFit
import io.scenecapture.core.optics.Equivalence
import io.scenecapture.core.optics.Fov
import io.scenecapture.core.thermal.ThermalBudget
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class MeterTabMode { PROGRAM, APERTURE_PRIORITY, SHUTTER_PRIORITY }

private data class CityPreset(
    val label: String,
    val latDeg: Double,
    val lonDeg: Double,
    val zoneId: String,
)

private val CITY_PRESETS = listOf(
    CityPreset("Panamá", 8.9824, -79.5199, "America/Panama"),
    CityPreset("Madrid", 40.4168, -3.7038, "Europe/Madrid"),
    CityPreset("CDMX", 19.4326, -99.1332, "America/Mexico_City"),
    CityPreset("Bogotá", 4.7110, -74.0721, "America/Bogota"),
    CityPreset("Buenos Aires", -34.6037, -58.3816, "America/Argentina/Buenos_Aires"),
    CityPreset("LA", 34.0522, -118.2437, "America/Los_Angeles"),
    CityPreset("Tokio", 35.6762, 139.6503, "Asia/Tokyo"),
)

private data class EditableOlsSample(val phoneText: String, val refText: String)

private const val MAX_OLS_SAMPLES = 12

@Composable
fun ExposureMeterScreen(
    repository: CatalogRepository,
    catalogStore: UserCatalogStore,
    camera: CameraSpec,
    entry: CompatibleLens,
    focalMm: Double,
    simulatedAperture: Double,
    spotMetering: Boolean,
    onSpotMeteringToggle: (Boolean) -> Unit,
    useLiveEv: Boolean,
    onUseLiveEvChange: (Boolean) -> Unit,
    subTab: Int,
    onSubTabChange: (Int) -> Unit,
    prefs: UserPreferences,
    onMeterCalibratedModeChange: (Boolean) -> Unit,
    onEvCompensationChange: (Double) -> Unit,
    onSelectedCalibrationChange: (String?) -> Unit,
    onObserverLocationChange: (Double, Double, String) -> Unit,
    cameraReport: DeviceCameraReport,
    meterLens: PhysicalLensInfo?,
    hasCameraPermission: Boolean,
    onRequestPermission: () -> Unit,
    thermalBudget: ThermalBudget,
    sessionState: CameraSessionState,
    fallbackLiveEv100: Double? = null,
    modifier: Modifier = Modifier,
) {
    val liveMeta = (sessionState as? CameraSessionState.Open)?.lastFrame
    var manualEv100 by remember { mutableDoubleStateOf(12.0) }
    var mode by remember { mutableStateOf(MeterTabMode.PROGRAM) }
    var targetIsoIndex by remember { mutableIntStateOf(0) }
    var targetShutterIndex by remember { mutableIntStateOf(5) }
    var proAccordionOpen by remember { mutableStateOf(false) }
    var showOlsSheet by remember { mutableStateOf(false) }
    var pendingDeleteCal by remember { mutableStateOf<PhoneCalibrationSpec?>(null) }

    val isoOptions: List<Int?> = listOf(null, 100, 200, 400, 800, 1600, 3200, 6400, 12800)
    val shutterOptions = listOf(
        1.0 / 2000.0, 1.0 / 1000.0, 1.0 / 500.0, 1.0 / 250.0,
        1.0 / 125.0, 1.0 / 60.0, 1.0 / 30.0, 1.0 / 15.0, 1.0 / 4.0, 1.0,
    )

    val probeFocalMm = meterLens?.primaryFocalMm?.toDouble()?.takeIf { it.isFinite() && it > 0.0 } ?: 5.4
    val probeSensorW = meterLens?.activeSensorWidthMm?.toDouble()?.takeIf { it.isFinite() && it > 0.0 } ?: 8.16
    val probeSensorH = meterLens?.activeSensorHeightMm?.toDouble()?.takeIf { it.isFinite() && it > 0.0 } ?: 6.12

    val activeCalibration = repository.findMatchingCalibration(
        manufacturer = cameraReport.manufacturer,
        model = cameraReport.model,
        focalMm = probeFocalMm,
        sensorWidthMm = probeSensorW,
        sensorHeightMm = probeSensorH,
        preferredId = prefs.selectedCalibrationId,
    )

    val liveEv = liveMeta?.ev100?.takeIf { it.isFinite() } ?: fallbackLiveEv100
    val rawEv100 = if (useLiveEv && liveEv != null) liveEv else manualEv100

    val limits = CameraExposureLimits(
        minIso = camera.iso?.nativeMin ?: 100,
        maxIso = camera.iso?.nativeMax ?: 12800,
        fastestShutterS = camera.shutter?.mechanicalFastestS ?: 0.00025,
        slowestShutterS = camera.shutter?.slowestS ?: 30.0,
    )
    val selectedTargetIso = isoOptions[targetIsoIndex.coerceIn(0, isoOptions.lastIndex)]
    val referenceIso = selectedTargetIso?.coerceIn(limits.minIso, limits.maxIso)
    val isoOffsetEv = repository.isoOffsetEvFor(camera.id, referenceIso ?: limits.minIso)

    val activeEv100 = if (prefs.meterCalibratedMode && activeCalibration != null) {
        LinearCalibrationFit(
            slope = activeCalibration.meter.slope,
            interceptEv = activeCalibration.meter.interceptEv,
            rSquared = activeCalibration.meter.rSquared,
            sampleCount = activeCalibration.meter.samples,
        ).apply(rawEv100, cameraIsoOffsetEv = isoOffsetEv) + prefs.evCompensation
    } else {
        rawEv100 + prefs.evCompensation
    }

    val rawMinF = entry.lens.maxAperture.maxFNumberAt(focalMm).takeIf { it.isFinite() && it >= 0.5 } ?: 1.4
    val rawMaxF = (entry.lens.minAperture ?: 22.0).takeIf { it.isFinite() && it >= 0.5 } ?: 22.0
    val minF = minOf(rawMinF, rawMaxF)
    val maxF = maxOf(rawMinF, rawMaxF)
    val crop = Fov.cropFactor(camera.sensor.widthMm, camera.sensor.heightMm)
    val eqFocal = Equivalence.equivalentFocalMm(focalMm * entry.effectiveOpticalFactor, crop)

    val solverMode = when (mode) {
        MeterTabMode.PROGRAM -> ExposureMode.ProgramAuto(
            minAperture = minF,
            maxAperture = maxF,
            equivalentFocalMm = eqFocal,
        )
        MeterTabMode.APERTURE_PRIORITY -> ExposureMode.AperturePriority(
            aperture = simulatedAperture.coerceIn(minF, maxF),
            targetIso = referenceIso,
            equivalentFocalMm = eqFocal,
        )
        MeterTabMode.SHUTTER_PRIORITY -> ExposureMode.ShutterPriority(
            shutterSeconds = shutterOptions[targetShutterIndex],
            minAperture = minF,
            maxAperture = maxF,
        )
    }

    val rec = ExposureSolver.solve(activeEv100, solverMode, limits)
    val userCalibrations = repository.phoneCalibrations.filter { it.id.startsWith("user.") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(OpticalPalette.CarbonBlack),
    ) {
        // Cabecera fija segura bajo status bar: el contenido nunca se recorta detrás del reloj
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.nav_meter),
                style = MaterialTheme.typography.headlineLarge.copy(fontSize = 30.sp),
                fontWeight = FontWeight.Bold,
                color = OpticalPalette.BoneWhite,
            )
        }
        HorizontalDivider(thickness = 0.5.dp, color = OpticalPalette.SubtleBorder)

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag("meter_lazy_list"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {

        // 2 Sub-pestañas limpias: Luz · Hora Dorada
        item(key = "subtab") {
            InstrumentSegmentedRow(
                options = listOf(
                    stringResource(R.string.meter_tab_light),
                    stringResource(R.string.meter_tab_golden),
                ),
                selectedIndex = subTab,
                onSelect = onSubTabChange,
                tags = listOf("meter_subtab_light", "meter_subtab_sun"),
            )
        }

        if (subTab == 0) {
            // 1. Lectura Sekonic directa sobre #000000 con escala analógica EV (`stitch_v060_meter.png`)
            item(key = "hero_readout") {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "${camera.brand} ${camera.model}",
                            style = MaterialTheme.typography.titleSmall,
                            color = OpticalPalette.MutedSilver,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).padding(end = 8.dp),
                        )
                        Surface(
                            color = OpticalPalette.AnodizedSurface,
                            shape = CircleShape,
                            border = BorderStroke(0.5.dp, OpticalPalette.CardRim),
                        ) {
                            Text(
                                text = "EV100: ${fmt(activeEv100, 2)}",
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                                fontWeight = FontWeight.SemiBold,
                                color = OpticalPalette.OpticalAmber,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        MeterReadoutColumn(
                            label = stringResource(R.string.visor_capsule_aperture),
                            value = "f/${fmt(rec.aperture, 1)}",
                            accent = mode == MeterTabMode.APERTURE_PRIORITY,
                        )
                        MeterReadoutColumn(
                            label = stringResource(R.string.meter_col_shutter),
                            value = rec.shutterLabel,
                            accent = mode == MeterTabMode.SHUTTER_PRIORITY,
                        )
                        MeterReadoutColumn(
                            label = "ISO",
                            value = rec.iso.toString(),
                            accent = mode == MeterTabMode.PROGRAM,
                        )
                    }

                    // Escala analógica calibrada EV (`-2 .. 0 .. +2`)
                    AnalogEvScaleBar(evOffset = prefs.evCompensation)

                    if (abs(rec.outOfRangeEv) > 0.35) {
                        val safeOutEv = rec.outOfRangeEv.takeIf { it.isFinite() } ?: 0.0
                        Text(
                            stringResource(R.string.meter_out_of_range, safeOutEv),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }

                    // Selector compacto centrado P / Av / Tv con pulgar amarillo `#FFD60A`
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        InstrumentSegmentedRow(
                            options = listOf("P", "Av", "Tv"),
                            selectedIndex = mode.ordinal,
                            onSelect = { mode = MeterTabMode.entries[it] },
                            accentThumb = true,
                            modifier = Modifier.widthIn(max = 220.dp),
                        )
                    }

                    if (mode == MeterTabMode.APERTURE_PRIORITY) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = if (referenceIso == null) {
                                    stringResource(R.string.meter_target_iso_auto)
                                } else {
                                    stringResource(R.string.meter_target_iso_label, referenceIso)
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = OpticalPalette.MutedSilver,
                            )
                            Slider(
                                value = targetIsoIndex.toFloat(),
                                onValueChange = { targetIsoIndex = it.toInt() },
                                valueRange = 0f..isoOptions.lastIndex.toFloat(),
                                steps = isoOptions.size - 2,
                                colors = appleSliderColors(),
                                modifier = Modifier.edgeSafeSlider(),
                            )
                        }
                    }
                    if (mode == MeterTabMode.SHUTTER_PRIORITY) {
                        val s = shutterOptions[targetShutterIndex]
                        val lbl = if (s >= 0.4) "${fmt(s, 1)} s" else "1/${Math.round(1.0 / s)} s"
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                stringResource(R.string.meter_target_shutter_label, ltrIsolate(lbl)),
                                style = MaterialTheme.typography.labelMedium,
                                color = OpticalPalette.MutedSilver,
                            )
                            Slider(
                                value = targetShutterIndex.toFloat(),
                                onValueChange = { targetShutterIndex = it.toInt() },
                                valueRange = 0f..shutterOptions.lastIndex.toFloat(),
                                steps = shutterOptions.size - 2,
                                colors = appleSliderColors(),
                                modifier = Modifier.edgeSafeSlider(),
                            )
                        }
                    }
                }
            }

            // 2. Controles de medición en tarjeta agrupada iOS (`24.dp`, borde `0.5.dp`)
            item(key = "meter_controls") {
                Surface(
                    color = OpticalPalette.AnodizedSurface,
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(0.5.dp, OpticalPalette.CardRim),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        InstrumentSegmentedRow(
                            options = listOf(
                                stringResource(R.string.meter_live_source),
                                stringResource(R.string.meter_manual_source),
                            ),
                            selectedIndex = if (useLiveEv) 0 else 1,
                            onSelect = { onUseLiveEvChange(it == 0) },
                        )

                        if (useLiveEv && liveMeta != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Surface(
                                    color = OpticalPalette.LevelGreen,
                                    shape = CircleShape,
                                    // unslop-anything-ignore status-dot -- live hardware sensor streaming indicator paired with text label
                                    modifier = Modifier.padding(end = 8.dp).size(7.dp),
                                ) {}
                                Text(
                                    "Sensor: f/${fmt((liveMeta.aperture ?: 0f).toDouble(), 2)} · " +
                                        "${liveMeta.exposureTimeNs?.let { "1/${Math.round(1_000_000.0 * 1000.0 / it.coerceAtLeast(1))} s" } ?: "—"} · " +
                                        "ISO ${liveMeta.isoSensitivity ?: "—"}",
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                    color = OpticalPalette.MutedSilver,
                                )
                            }
                        } else if (useLiveEv && !hasCameraPermission) {
                            Text(
                                stringResource(R.string.meter_sensor_paused_no_perm),
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Button(onClick = onRequestPermission, shape = CircleShape) {
                                Text(stringResource(R.string.action_grant_camera))
                            }
                            Slider(
                                value = manualEv100.toFloat(),
                                onValueChange = {
                                    onUseLiveEvChange(false)
                                    manualEv100 = it.toDouble()
                                },
                                valueRange = -2f..18f,
                                colors = appleSliderColors(),
                                modifier = Modifier.edgeSafeSlider().testTag("meter_manual_ev_slider"),
                            )
                        } else if (useLiveEv && thermalBudget.pauseCamera) {
                            Text(
                                stringResource(R.string.meter_sensor_paused_thermal),
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Slider(
                                value = manualEv100.toFloat(),
                                onValueChange = {
                                    onUseLiveEvChange(false)
                                    manualEv100 = it.toDouble()
                                },
                                valueRange = -2f..18f,
                                colors = appleSliderColors(),
                                modifier = Modifier.edgeSafeSlider().testTag("meter_manual_ev_slider"),
                            )
                        } else if (useLiveEv) {
                            Text(
                                stringResource(R.string.meter_sensor_warming_up),
                                color = OpticalPalette.PrecisionCyan,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        } else {
                            Text(
                                stringResource(R.string.meter_manual_ev_label, fmt(manualEv100, 1)),
                                style = MaterialTheme.typography.bodySmall,
                                color = OpticalPalette.BoneWhite,
                            )
                            Slider(
                                value = manualEv100.toFloat(),
                                onValueChange = {
                                    onUseLiveEvChange(false)
                                    manualEv100 = it.toDouble()
                                },
                                valueRange = -2f..18f,
                                colors = appleSliderColors(),
                                modifier = Modifier.edgeSafeSlider().testTag("meter_manual_ev_slider"),
                            )
                        }

                        InsetDivider()

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                stringResource(R.string.meter_ev_comp, prefs.evCompensation),
                                style = MaterialTheme.typography.bodyMedium,
                                color = OpticalPalette.BoneWhite,
                            )
                            HairlineEvCompensationDial(
                                value = prefs.evCompensation.toFloat().coerceIn(-3f, 3f),
                                onValueChange = { onEvCompensationChange(it.toDouble()) },
                                modifier = Modifier.testTag("meter_ev_comp_slider"),
                            )
                        }

                        InsetDivider()

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("meter_spot_switch")
                                .toggleable(
                                    value = spotMetering,
                                    role = Role.Switch,
                                    onValueChange = onSpotMeteringToggle,
                                )
                                .padding(vertical = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                stringResource(R.string.meter_spot_toggle),
                                style = MaterialTheme.typography.bodyMedium,
                                color = OpticalPalette.BoneWhite,
                            )
                            Switch(
                                checked = spotMetering,
                                onCheckedChange = null,
                                colors = appleSwitchColors(),
                            )
                        }
                    }
                }
            }

            // 3. Acordeón plegado 'Calibración Pro del sensor' (`Directo >`)
            item(key = "pro_accordion") {
                Surface(
                    color = OpticalPalette.AnodizedSurface,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(0.5.dp, OpticalPalette.CardRim),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("meter_pro_accordion")
                                .clickable { proAccordionOpen = !proAccordionOpen }
                                .padding(horizontal = 18.dp, vertical = 16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                stringResource(R.string.meter_pro_cal_header),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = OpticalPalette.BoneWhite,
                                modifier = Modifier.weight(1f).padding(end = 8.dp),
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    stringResource(
                                        if (prefs.meterCalibratedMode) R.string.meter_calibrated_mode else R.string.meter_direct_mode
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (prefs.meterCalibratedMode) OpticalPalette.OpticalAmber else OpticalPalette.MutedSilver,
                                )
                                Icon(
                                    imageVector = if (proAccordionOpen) OpticalIcons.ChevronDown else OpticalIcons.ChevronRight,
                                    contentDescription = null,
                                    tint = OpticalPalette.MutedSilver,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }

                        AnimatedVisibility(
                            visible = proAccordionOpen,
                            enter = expandVertically(
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = Spring.StiffnessMediumLow,
                                ),
                            ) + fadeIn(),
                            exit = shrinkVertically(
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = Spring.StiffnessMediumLow,
                                ),
                            ) + fadeOut(),
                        ) {
                            Column(
                                modifier = Modifier.padding(start = 18.dp, end = 18.dp, bottom = 18.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    ApplePillChip(
                                        selected = !prefs.meterCalibratedMode,
                                        onClick = { onMeterCalibratedModeChange(false) },
                                        modifier = Modifier.testTag("meter_mode_direct"),
                                        label = stringResource(R.string.meter_direct_mode),
                                    )
                                    ApplePillChip(
                                        selected = prefs.meterCalibratedMode,
                                        onClick = { onMeterCalibratedModeChange(true) },
                                        modifier = Modifier.testTag("meter_mode_calibrated"),
                                        label = stringResource(R.string.meter_calibrated_mode),
                                    )
                                }

                                Text(
                                    stringResource(R.string.meter_raw_ev, rawEv100),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = OpticalPalette.MutedSilver,
                                )

                                if (prefs.meterCalibratedMode) {
                                    if (activeCalibration != null) {
                                        Text(
                                            stringResource(
                                                R.string.meter_cal_active,
                                                activeCalibration.id,
                                                activeCalibration.meter.slope,
                                                activeCalibration.meter.interceptEv,
                                                activeCalibration.meter.rSquared,
                                            ),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = OpticalPalette.PrecisionCyan,
                                        )
                                    } else {
                                        Text(
                                            stringResource(R.string.meter_cal_none),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = OpticalPalette.MutedSilver,
                                        )
                                    }
                                }

                                AppleSecondaryButton(
                                    text = stringResource(R.string.meter_calibrate_ols_btn),
                                    onClick = { showOlsSheet = true },
                                    modifier = Modifier.fillMaxWidth().testTag("meter_open_ols_wizard"),
                                )

                                userCalibrations.forEach { cal ->
                                    Surface(
                                        color = OpticalPalette.MachinedElevated,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    "${cal.device.manufacturer} ${cal.device.model} [${stringResource(R.string.gear_user_badge)}]",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                )
                                                Text(
                                                    "${cal.id} · m=${fmt(cal.meter.slope, 2)} · b=${fmt(cal.meter.interceptEv, 2)} EV · R²=${fmt(cal.meter.rSquared, 3)}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = OpticalPalette.MutedSilver,
                                                )
                                            }
                                            TextButton(
                                                modifier = Modifier.testTag("cal_delete_${cal.id}"),
                                                onClick = { pendingDeleteCal = cal },
                                            ) {
                                                Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error)
                                            }
                                        }
                                    }
                                }

                                Text(
                                    stringResource(R.string.meter_reflected_note),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = OpticalPalette.MutedSilver,
                                )
                            }
                        }
                    }
                }
            }
        } else {
            item(key = "solar_section") {
                SolarAssistantSection(
                    latDeg = prefs.observerLatDeg,
                    lonDeg = prefs.observerLonDeg,
                    locationLabel = prefs.observerLocationLabel,
                    onLocationChange = onObserverLocationChange,
                )
            }
        }
        item(key = "bottom_spacer") {
            Spacer(Modifier.height(12.dp))
        }
        }
    }

    if (showOlsSheet) {
        OlsCalibrationWizardSheet(
            manufacturer = cameraReport.manufacturer,
            model = cameraReport.model,
            focalMm = probeFocalMm,
            sensorWidthMm = probeSensorW,
            sensorHeightMm = probeSensorH,
            liveEv100 = liveEv,
            onDismiss = { showOlsSheet = false },
            onSave = { cal ->
                catalogStore.savePhoneCalibration(cal)
                onSelectedCalibrationChange(cal.id)
                onMeterCalibratedModeChange(true)
                proAccordionOpen = true
                showOlsSheet = false
            },
        )
    }

    pendingDeleteCal?.let { cal ->
        ConfirmDeleteDialog(
            title = stringResource(R.string.confirm_delete_title),
            message = stringResource(R.string.confirm_delete_body, "${cal.device.manufacturer} ${cal.device.model}"),
            onDismiss = { pendingDeleteCal = null },
            onConfirm = {
                catalogStore.deleteEntity(cal.id)
                if (prefs.selectedCalibrationId == cal.id) {
                    onSelectedCalibrationChange(null)
                }
                pendingDeleteCal = null
            },
        )
    }
}

@Composable
private fun MeterReadoutColumn(
    label: String,
    value: String,
    accent: Boolean,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = OpticalPalette.MutedSilver,
        )
        Text(
            text = ltrIsolate(value),
            style = MaterialTheme.typography.headlineMedium.copy(fontFamily = FontFamily.Monospace),
            fontWeight = FontWeight.Bold,
            color = if (accent) OpticalPalette.OpticalAmber else OpticalPalette.BoneWhite,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OlsCalibrationWizardSheet(
    manufacturer: String,
    model: String,
    focalMm: Double,
    sensorWidthMm: Double,
    sensorHeightMm: Double,
    liveEv100: Double?,
    onDismiss: () -> Unit,
    onSave: (PhoneCalibrationSpec) -> Unit,
) {
    var referenceName by remember { mutableStateOf("Carta gris 18 %") }
    val samples = remember {
        mutableStateListOf(
            EditableOlsSample("5.2", "5.0"),
            EditableOlsSample("9.2", "9.0"),
            EditableOlsSample("13.2", "13.0"),
        )
    }

    val parsed = samples.mapNotNull { row ->
        val x = row.phoneText.trim().toDoubleOrNull()?.takeIf { it.isFinite() }
        val y = row.refText.trim().toDoubleOrNull()?.takeIf { it.isFinite() }
        if (x != null && y != null) CalibrationSample(x, y) else null
    }
    val fit = remember(parsed) {
        runCatching { Calibration.fitLinearCalibration(parsed) }.getOrNull()
    }
    val fitValid = fit != null &&
        fit.slope.isFinite() && fit.interceptEv.isFinite() && fit.rSquared.isFinite() &&
        fit.slope in 0.5..2.0 && fit.interceptEv in -10.0..10.0

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = OpticalPalette.AnodizedSurface,
    ) {
        // unslop-anything-ignore unvirtualized-list -- bounded calibration form (max 12 sample rows)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                stringResource(R.string.ols_dialog_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = OpticalPalette.BoneWhite,
            )
            Text(
                "$manufacturer $model · ${fmt(focalMm, 1)} mm (${fmt(sensorWidthMm, 2)}×${fmt(sensorHeightMm, 2)} mm)",
                style = MaterialTheme.typography.bodySmall,
                color = OpticalPalette.MutedSilver,
            )
            AppleFormField(
                value = referenceName,
                onValueChange = { referenceName = it },
                label = stringResource(R.string.ols_ref_label),
            )
            samples.forEachIndexed { idx, row ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppleFormField(
                        value = row.phoneText,
                        onValueChange = { samples[idx] = row.copy(phoneText = it) },
                        label = "Phone EV",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                    )
                    AppleFormField(
                        value = row.refText,
                        onValueChange = { samples[idx] = row.copy(refText = it) },
                        label = "Ref EV",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                    )
                    if (samples.size > 2) {
                        IconButton(
                            onClick = { samples.removeAt(idx) },
                            modifier = Modifier.size(36.dp),
                        ) {
                            Icon(
                                imageVector = OpticalIcons.CloseX,
                                contentDescription = stringResource(R.string.ols_remove_sample_cd),
                                tint = OpticalPalette.MutedSilver,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }
            if (samples.size >= MAX_OLS_SAMPLES) {
                Text(
                    stringResource(R.string.ols_max_samples_note),
                    style = MaterialTheme.typography.labelSmall,
                    color = OpticalPalette.MutedSilver,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppleSecondaryButton(
                    text = stringResource(R.string.ols_add_sample),
                    enabled = samples.size < MAX_OLS_SAMPLES,
                    onClick = { samples.add(EditableOlsSample("10.0", "10.0")) },
                )
                if (liveEv100 != null) {
                    AppleSecondaryButton(
                        text = stringResource(R.string.ols_capture_live),
                        enabled = samples.size < MAX_OLS_SAMPLES,
                        onClick = {
                            val evStr = fmt(liveEv100, 2)
                            samples.add(EditableOlsSample(evStr, evStr))
                        },
                    )
                }
            }
            if (fitValid && fit != null) {
                Text(
                    stringResource(
                        R.string.ols_fit_summary,
                        fit.slope,
                        fit.interceptEv,
                        fit.rSquared,
                        fit.sampleCount,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = OpticalPalette.PrecisionCyan,
                    fontWeight = FontWeight.Medium,
                )
            } else {
                Text(
                    stringResource(R.string.ols_fit_invalid),
                    style = MaterialTheme.typography.bodySmall,
                    color = OpticalPalette.AlertRed,
                    modifier = Modifier.testTag("form_error_text"),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                AppleSecondaryButton(
                    text = stringResource(R.string.action_cancel),
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
                Button(
                    enabled = fitValid,
                    shape = CircleShape,
                    modifier = Modifier.weight(1.3f).testTag("form_save_btn"),
                    onClick = {
                        val f = fit ?: return@Button
                        val id = UserCatalogStore.safeUserId("cal", "$manufacturer-$model-${fmt(focalMm, 1)}mm")
                        onSave(
                            PhoneCalibrationSpec(
                                id = id,
                                device = DeviceInfoSpec(
                                    manufacturer = manufacturer,
                                    model = model,
                                ),
                                lensSignature = LensSignatureSpec(
                                    focalMm = focalMm,
                                    sensorWidthMm = sensorWidthMm,
                                    sensorHeightMm = sensorHeightMm,
                                    tolerance = 0.08,
                                ),
                                meter = MeterCalibrationSpec(
                                    slope = f.slope,
                                    interceptEv = f.interceptEv,
                                    samples = f.sampleCount,
                                    rSquared = f.rSquared,
                                    reference = referenceName.ifBlank { "Carta gris 18 %" },
                                ),
                                meta = EntityMeta(
                                    sources = listOf(SourceRef("local:ols-wizard", LocalDate.now().toString())),
                                    verification = "community",
                                ),
                            )
                        )
                    },
                ) {
                    Text(stringResource(R.string.action_save), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun SolarAssistantSection(
    latDeg: Double,
    lonDeg: Double,
    locationLabel: String,
    onLocationChange: (Double, Double, String) -> Unit,
) {
    var latText by remember(latDeg) { mutableStateOf(fmt(latDeg, 4)) }
    var lonText by remember(lonDeg) { mutableStateOf(fmt(lonDeg, 4)) }
    var coordsError by remember { mutableStateOf<String?>(null) }
    var dayOffset by remember { mutableIntStateOf(0) }
    var coordsExpanded by remember { mutableStateOf(false) }

    val matchingPreset = CITY_PRESETS.firstOrNull {
        abs(it.latDeg - latDeg) < 0.05 && abs(it.lonDeg - lonDeg) < 0.05
    }
    val zoneId = remember(matchingPreset, lonDeg) {
        if (matchingPreset != null) {
            ZoneId.of(matchingPreset.zoneId)
        } else {
            val safeLonForZone = if (lonDeg.isFinite()) lonDeg else 0.0
            val offsetHours = (safeLonForZone / 15.0).roundToInt().coerceIn(-12, 14)
            ZoneOffset.ofHours(offsetHours)
        }
    }

    val safeLat = if (latDeg.isFinite()) latDeg.coerceIn(-90.0, 90.0) else 0.0
    val safeLon = if (lonDeg.isFinite()) lonDeg.coerceIn(-180.0, 180.0) else 0.0
    val targetDate = LocalDate.now(zoneId).plusDays(dayOffset.toLong())
    val currentPos = SolarCalculator.solarPosition(Instant.now(), safeLat, safeLon)
    val schedule = SolarCalculator.dailySchedule(targetDate, safeLat, safeLon, zoneId)
    val timeFmt = remember { DateTimeFormatter.ofPattern("HH:mm") }
    fun fmtTime(t: LocalTime?): String = t?.format(timeFmt) ?: "—"

    val phaseLabel = stringResource(
        when (currentPos.phase) {
            LightPhase.DAYLIGHT -> R.string.sun_phase_day
            LightPhase.GOLDEN_HOUR -> R.string.sun_phase_golden
            LightPhase.BLUE_HOUR -> R.string.sun_phase_blue
            LightPhase.NAUTICAL_TWILIGHT, LightPhase.ASTRONOMICAL_TWILIGHT -> R.string.sun_phase_twilight
            LightPhase.NIGHT -> R.string.sun_phase_night
        }
    )

    val coordsErrMsg = stringResource(R.string.err_coords_invalid)

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Estado actual del cielo (tabla agrupada iOS)
        Surface(
            color = OpticalPalette.AnodizedSurface,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(0.5.dp, OpticalPalette.CardRim),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    stringResource(R.string.sun_current_title),
                    style = MaterialTheme.typography.labelSmall,
                    color = OpticalPalette.MutedSilver,
                )
                Text(
                    "$locationLabel · $phaseLabel",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = OpticalPalette.OpticalAmber,
                )
                InsetDivider()
                SolarLine(stringResource(R.string.sun_elevation), ltrIsolate("${fmt(currentPos.elevationDeg, 1)}°"))
                InsetDivider()
                SolarLine(stringResource(R.string.sun_azimuth), ltrIsolate("${fmt(currentPos.azimuthDeg, 1)}° (${currentPos.compass8})"))
                InsetDivider()
                SolarLine(
                    stringResource(R.string.sun_shadow_ratio),
                    currentPos.shadowRatio?.let { ltrIsolate("${fmt(it, 2)}×") } ?: "—",
                )
            }
        }

        // Ciudades rápidas + selector de día
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            CITY_PRESETS.forEach { preset ->
                ApplePillChip(
                    selected = matchingPreset?.label == preset.label,
                    onClick = {
                        coordsError = null
                        onLocationChange(preset.latDeg, preset.lonDeg, preset.label)
                    },
                    label = preset.label,
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(-1 to "-1d", 0 to stringResource(R.string.sun_day_today), 1 to "+1d", 7 to "+7d").forEach { (offset, label) ->
                ApplePillChip(
                    selected = dayOffset == offset,
                    onClick = { dayOffset = offset },
                    label = label,
                )
            }
        }

        // Horario solar agrupado limpio con separadores finos
        Surface(
            color = OpticalPalette.AnodizedSurface,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(0.5.dp, OpticalPalette.CardRim),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "${stringResource(R.string.sun_schedule_title)} ($targetDate)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                SolarLine(stringResource(R.string.sun_blue_morning), fmtTime(schedule.morningBlueHourStart))
                InsetDivider()
                SolarLine(stringResource(R.string.sun_sunrise), fmtTime(schedule.sunrise))
                InsetDivider()
                SolarLine(stringResource(R.string.sun_golden_morning_end), fmtTime(schedule.morningGoldenHourEnd))
                InsetDivider()
                SolarLine(stringResource(R.string.sun_noon), ltrIsolate("${fmtTime(schedule.solarNoon)} (${fmt(schedule.maxElevationDeg, 1)}°)"))
                InsetDivider()
                SolarLine(stringResource(R.string.sun_golden_evening_start), fmtTime(schedule.eveningGoldenHourStart))
                InsetDivider()
                SolarLine(stringResource(R.string.sun_sunset), fmtTime(schedule.sunset))
                InsetDivider()
                SolarLine(stringResource(R.string.sun_blue_evening_end), fmtTime(schedule.eveningBlueHourEnd))
            }
        }

        // Acordeón para coordenadas manuales con validación estricta de `isFinite()`
        Surface(
            color = OpticalPalette.AnodizedSurface,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(0.5.dp, OpticalPalette.CardRim),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sun_coords_toggle")
                        .clickable { coordsExpanded = !coordsExpanded }
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        stringResource(R.string.sun_coords_toggle),
                        style = MaterialTheme.typography.labelLarge,
                        color = OpticalPalette.MutedSilver,
                    )
                    Icon(
                        imageVector = if (coordsExpanded) OpticalIcons.ChevronDown else OpticalIcons.ChevronRight,
                        contentDescription = null,
                        tint = OpticalPalette.MutedSilver,
                        modifier = Modifier.size(16.dp),
                    )
                }
                AnimatedVisibility(visible = coordsExpanded) {
                    Column(
                        modifier = Modifier.padding(start = 18.dp, end = 18.dp, bottom = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AppleFormField(
                                value = latText,
                                onValueChange = {
                                    latText = it
                                    coordsError = null
                                },
                                label = "Lat",
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                fieldTag = "sun_lat_input",
                                modifier = Modifier.weight(1f),
                            )
                            AppleFormField(
                                value = lonText,
                                onValueChange = {
                                    lonText = it
                                    coordsError = null
                                },
                                label = "Lon",
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                fieldTag = "sun_lon_input",
                                modifier = Modifier.weight(1f),
                            )
                            AppleSecondaryButton(
                                text = stringResource(R.string.action_save),
                                modifier = Modifier.testTag("sun_coords_save_btn"),
                                onClick = {
                                    val lat = latText.trim().toDoubleOrNull()
                                    val lon = lonText.trim().toDoubleOrNull()
                                    val valid = lat != null && lon != null &&
                                        lat.isFinite() && lon.isFinite() &&
                                        lat in -90.0..90.0 && lon in -180.0..180.0
                                    if (!valid) {
                                        coordsError = coordsErrMsg
                                    } else {
                                        coordsError = null
                                        onLocationChange(lat, lon, "${fmt(lat, 2)}, ${fmt(lon, 2)}")
                                    }
                                },
                            )
                        }
                        if (coordsError != null) {
                            Text(
                                text = coordsError!!,
                                style = MaterialTheme.typography.labelSmall,
                                color = OpticalPalette.AlertRed,
                                modifier = Modifier.testTag("sun_coords_error"),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SolarLine(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
            label,
            color = OpticalPalette.MutedSilver,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f).padding(end = 12.dp),
        )
        Text(
            value,
            fontWeight = FontWeight.SemiBold,
            style = MaterialTheme.typography.labelLarge.copy(fontFamily = FontFamily.Monospace),
            color = OpticalPalette.BoneWhite,
            softWrap = false,
        )
    }
}
