package io.scenecapture.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.scenecapture.app.R
import io.scenecapture.camera.hal.CameraSessionState
import io.scenecapture.core.catalog.CameraSpec
import io.scenecapture.core.catalog.CompatibleLens
import io.scenecapture.core.exposure.CameraExposureLimits
import io.scenecapture.core.exposure.ExposureMode
import io.scenecapture.core.exposure.ExposureSolver
import io.scenecapture.core.optics.Equivalence
import io.scenecapture.core.optics.Fov
import io.scenecapture.core.thermal.ThermalBudget
import kotlin.math.abs

private enum class MeterTabMode { PROGRAM, APERTURE_PRIORITY, SHUTTER_PRIORITY }

@Composable
fun ExposureMeterScreen(
    camera: CameraSpec,
    entry: CompatibleLens,
    focalMm: Double,
    simulatedAperture: Double,
    spotMetering: Boolean,
    onSpotMeteringToggle: (Boolean) -> Unit,
    useLiveEv: Boolean,
    onUseLiveEvChange: (Boolean) -> Unit,
    hasCameraPermission: Boolean,
    onRequestPermission: () -> Unit,
    thermalBudget: ThermalBudget,
    sessionState: CameraSessionState,
    modifier: Modifier = Modifier,
) {
    val liveMeta = (sessionState as? CameraSessionState.Open)?.lastFrame
    var manualEv100 by remember { mutableDoubleStateOf(12.0) }
    var mode by remember { mutableStateOf(MeterTabMode.PROGRAM) }
    var targetIsoIndex by remember { mutableIntStateOf(0) }
    var targetShutterIndex by remember { mutableIntStateOf(5) }

    val isoOptions = listOf(100, 200, 400, 800, 1600, 3200, 6400, 12800)
    val shutterOptions = listOf(
        1.0 / 2000.0, 1.0 / 1000.0, 1.0 / 500.0, 1.0 / 250.0,
        1.0 / 125.0, 1.0 / 60.0, 1.0 / 30.0, 1.0 / 15.0, 1.0 / 4.0, 1.0,
    )

    val activeEv100 = if (useLiveEv && liveMeta?.ev100 != null) {
        liveMeta.ev100!!
    } else {
        manualEv100
    }

    val minF = entry.lens.maxAperture.maxFNumberAt(focalMm)
    val maxF = entry.lens.minAperture ?: 22.0
    val crop = Fov.cropFactor(camera.sensor.widthMm, camera.sensor.heightMm)
    val eqFocal = Equivalence.equivalentFocalMm(focalMm * entry.effectiveOpticalFactor, crop)

    val limits = CameraExposureLimits(
        minIso = camera.iso?.nativeMin ?: 100,
        maxIso = camera.iso?.nativeMax ?: 12800,
        fastestShutterS = camera.shutter?.mechanicalFastestS ?: 0.00025,
        slowestShutterS = camera.shutter?.slowestS ?: 30.0,
    )

    val solverMode = when (mode) {
        MeterTabMode.PROGRAM -> ExposureMode.ProgramAuto(
            minAperture = minF,
            maxAperture = maxF,
            equivalentFocalMm = eqFocal,
        )
        MeterTabMode.APERTURE_PRIORITY -> ExposureMode.AperturePriority(
            aperture = simulatedAperture.coerceIn(minF, maxF),
            targetIso = isoOptions[targetIsoIndex].coerceIn(limits.minIso, limits.maxIso),
        )
        MeterTabMode.SHUTTER_PRIORITY -> ExposureMode.ShutterPriority(
            shutterSeconds = shutterOptions[targetShutterIndex],
            minAperture = minF,
            maxAperture = maxF,
        )
    }

    val rec = ExposureSolver.solve(activeEv100, solverMode, limits)

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            stringResource(R.string.meter_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )

        // Fuente de lectura EV
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = useLiveEv,
                onClick = { onUseLiveEvChange(true) },
                label = { Text(stringResource(R.string.meter_live_source)) },
            )
            FilterChip(
                selected = !useLiveEv,
                onClick = { onUseLiveEvChange(false) },
                label = { Text(stringResource(R.string.meter_manual_source)) },
            )
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    "EV100: ${fmt(activeEv100, 2)}",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
                if (useLiveEv && liveMeta != null) {
                    Text(
                        "Sensor: f/${fmt((liveMeta.aperture ?: 0f).toDouble(), 2)} · " +
                            "${liveMeta.exposureTimeNs?.let { "1/${Math.round(1_000_000_000.0 / it.coerceAtLeast(1))} s" } ?: "—"} · " +
                            "ISO ${liveMeta.isoSensitivity ?: "—"} (boost ${liveMeta.postRawBoost}%)",
                        style = MaterialTheme.typography.bodySmall,
                    )
                } else if (useLiveEv && !hasCameraPermission) {
                    Text(
                        stringResource(R.string.meter_sensor_paused_no_perm),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Button(onClick = onRequestPermission) {
                        Text(stringResource(R.string.action_grant_camera))
                    }
                    Slider(
                        value = manualEv100.toFloat(),
                        onValueChange = {
                            onUseLiveEvChange(false)
                            manualEv100 = it.toDouble()
                        },
                        valueRange = -2f..18f,
                        modifier = Modifier.testTag("meter_manual_ev_slider"),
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
                        modifier = Modifier.testTag("meter_manual_ev_slider"),
                    )
                } else if (useLiveEv) {
                    Text(
                        stringResource(R.string.meter_sensor_warming_up),
                        color = MaterialTheme.colorScheme.secondary,
                        style = MaterialTheme.typography.bodySmall,
                    )
                } else {
                    Text(
                        "EV100 manual: ${fmt(manualEv100, 1)}",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Slider(
                        value = manualEv100.toFloat(),
                        onValueChange = {
                            onUseLiveEvChange(false)
                            manualEv100 = it.toDouble()
                        },
                        valueRange = -2f..18f,
                        modifier = Modifier.testTag("meter_manual_ev_slider"),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(R.string.meter_spot_toggle), style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = spotMetering, onCheckedChange = onSpotMeteringToggle)
                }
            }
        }

        // Modos P / Av / Tv
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = mode == MeterTabMode.PROGRAM,
                onClick = { mode = MeterTabMode.PROGRAM },
                label = { Text("P") },
            )
            FilterChip(
                selected = mode == MeterTabMode.APERTURE_PRIORITY,
                onClick = { mode = MeterTabMode.APERTURE_PRIORITY },
                label = { Text("Av") },
            )
            FilterChip(
                selected = mode == MeterTabMode.SHUTTER_PRIORITY,
                onClick = { mode = MeterTabMode.SHUTTER_PRIORITY },
                label = { Text("Tv") },
            )
        }

        if (mode == MeterTabMode.APERTURE_PRIORITY) {
            Text("ISO objetivo: ${isoOptions[targetIsoIndex].coerceIn(limits.minIso, limits.maxIso)}")
            Slider(
                value = targetIsoIndex.toFloat(),
                onValueChange = { targetIsoIndex = it.toInt() },
                valueRange = 0f..isoOptions.lastIndex.toFloat(),
                steps = isoOptions.size - 2,
            )
        }
        if (mode == MeterTabMode.SHUTTER_PRIORITY) {
            val s = shutterOptions[targetShutterIndex]
            val lbl = if (s >= 0.4) "${fmt(s, 1)} s" else "1/${Math.round(1.0 / s)} s"
            Text("Velocidad objetivo: $lbl")
            Slider(
                value = targetShutterIndex.toFloat(),
                onValueChange = { targetShutterIndex = it.toInt() },
                valueRange = 0f..shutterOptions.lastIndex.toFloat(),
                steps = shutterOptions.size - 2,
            )
        }

        // Triángulo recomendado para el cuerpo simulado
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "${camera.brand} ${camera.model} (ISO ${limits.minIso}–${limits.maxIso})",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    MeterValue("ƒ/", fmt(rec.aperture, 1))
                    MeterValue("t", rec.shutterLabel)
                    MeterValue("ISO", rec.iso.toString())
                }
                if (abs(rec.outOfRangeEv) > 0.35) {
                    Text(
                        stringResource(R.string.meter_out_of_range, rec.outOfRangeEv),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }

        Text(
            stringResource(R.string.meter_reflected_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun MeterValue(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
    }
}
