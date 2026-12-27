package io.scenecapture.app.ui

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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.scenecapture.app.R
import io.scenecapture.app.ui.components.ApplePillChip
import io.scenecapture.app.ui.components.AppleSecondaryButton
import io.scenecapture.app.ui.components.InsetDivider
import io.scenecapture.app.ui.components.appleSliderColors
import io.scenecapture.app.ui.theme.OpticalPalette
import io.scenecapture.camera.hal.DeviceCameraReport
import io.scenecapture.core.catalog.CameraSpec
import io.scenecapture.core.catalog.CatalogRepository
import io.scenecapture.core.catalog.CompatibleLens
import io.scenecapture.core.optics.CircleOfConfusion
import io.scenecapture.core.optics.CocCriterion
import io.scenecapture.core.optics.Diffraction
import io.scenecapture.core.optics.Dof
import io.scenecapture.core.optics.Equivalence
import io.scenecapture.core.optics.Fov
import io.scenecapture.core.optics.FrameMapping
import io.scenecapture.core.optics.FrameMappingResult
import io.scenecapture.core.optics.SubjectDistance

@Composable
fun CalculatorScreen(
    repository: CatalogRepository,
    selectedCamera: CameraSpec,
    compatibleLenses: List<CompatibleLens>,
    selectedEntry: CompatibleLens,
    focalMm: Double,
    aperture: Double,
    focusDistanceM: Double,
    cocCriterion: CocCriterion,
    onCameraSelected: (CameraSpec) -> Unit,
    onLensSelected: (CompatibleLens) -> Unit,
    onFocalChange: (Double) -> Unit,
    onApertureChange: (Double) -> Unit,
    onFocusDistanceChange: (Double) -> Unit,
    onCocCriterionChange: (CocCriterion) -> Unit,
    cameraReport: DeviceCameraReport,
    modifier: Modifier = Modifier,
    scrollable: Boolean = true,
) {
    var backgroundDistanceM by remember { mutableDoubleStateOf(10.0) }
    var subjectHeightM by remember { mutableDoubleStateOf(1.75) }
    var frameFillRatio by remember { mutableDoubleStateOf(0.6) }

    val sensorWidthMm: Double
    val sensorHeightMm: Double
    val activeCropLabel: String?
    val firstCropMode = selectedCamera.cropModes?.firstOrNull()
    if (selectedEntry.requiresCropMode && firstCropMode != null) {
        sensorWidthMm = firstCropMode.widthMm
        sensorHeightMm = firstCropMode.heightMm
        activeCropLabel = firstCropMode.label
    } else {
        sensorWidthMm = selectedCamera.sensor.widthMm
        sensorHeightMm = selectedCamera.sensor.heightMm
        activeCropLabel = null
    }

    val rawMinF = selectedEntry.lens.maxAperture.maxFNumberAt(focalMm)
        .takeIf { it.isFinite() && it >= 0.5 } ?: 1.4
    val rawMaxF = (selectedEntry.lens.minAperture ?: 22.0)
        .takeIf { it.isFinite() && it >= 0.5 } ?: 22.0
    val minAvailableF = minOf(rawMinF, rawMaxF)
    val maxAvailableF = maxOf(rawMinF, rawMaxF)
    val effectiveSelectedF = (aperture.takeIf { it.isFinite() } ?: minAvailableF)
        .coerceIn(minAvailableF, maxAvailableF)

    val effectiveOptics = Equivalence.applyAdapter(
        focalMm = focalMm,
        fNumber = effectiveSelectedF,
        adapterOpticalFactor = selectedEntry.effectiveOpticalFactor,
    )
    val cropFactor = Fov.cropFactor(sensorWidthMm, sensorHeightMm)
    val cocMm = CircleOfConfusion.computeMm(
        widthMm = sensorWidthMm,
        heightMm = sensorHeightMm,
        criterion = cocCriterion,
        overrideMm = selectedCamera.sensor.cocMmOverride,
    )
    val fov = Fov.computeFov(
        widthMm = sensorWidthMm,
        heightMm = sensorHeightMm,
        focalMm = effectiveOptics.focalMm,
        projection = selectedEntry.lens.toLensProjection(),
        anamorphicSqueeze = selectedEntry.lens.anamorphicSqueeze,
    )
    val eqFocal35 = Equivalence.equivalentFocalMm(effectiveOptics.focalMm, cropFactor)
    val eqDofF = Equivalence.equivalentDofAperture(effectiveOptics.aperture, cropFactor)
    val dof = Dof.computeDof(
        focalMm = effectiveOptics.focalMm,
        aperture = effectiveOptics.aperture,
        cocMm = cocMm,
        focusDistanceMm = focusDistanceM * 1000.0,
    )
    val blurDiskMm = if (focusDistanceM * 1000.0 > effectiveOptics.focalMm) {
        Dof.backgroundBlurDiskMm(
            focalMm = effectiveOptics.focalMm,
            aperture = effectiveOptics.aperture,
            subjectDistanceMm = focusDistanceM * 1000.0,
            backgroundDistanceMm = backgroundDistanceM.coerceAtLeast(0.5) * 1000.0,
        )
    } else {
        0.0
    }
    val estDistanceM = SubjectDistance.distanceForSubjectHeightMm(
        focalMm = effectiveOptics.focalMm,
        realSubjectHeightMm = subjectHeightM * 1000.0,
        sensorImageHeightMm = sensorHeightMm * frameFillRatio.coerceIn(0.1, 1.0),
    ) / 1000.0
    val diffractionLimited = Diffraction.isDiffractionLimited(effectiveOptics.aperture, cocMm)
    val airyUm = Diffraction.airyDiskMm(effectiveOptics.aperture) * 1000.0

    val widestPhoneLens = cameraReport.widestBackLens
    val frameComparison = widestPhoneLens?.let { phoneLens ->
        if (phoneLens.hfovDeg > 1.0 && phoneLens.vfovDeg > 1.0) {
            FrameMapping.mapSimulatedToHardwareFov(
                simulatedHfovDeg = fov.horizontalDeg,
                simulatedVfovDeg = fov.verticalDeg,
                hardwareHfovDeg = phoneLens.hfovDeg,
                hardwareVfovDeg = phoneLens.vfovDeg,
            )
        } else {
            null
        }
    }

    val scrollMod = if (scrollable) Modifier.fillMaxSize().verticalScroll(rememberScrollState()) else Modifier.fillMaxWidth()
    Column(
        modifier = modifier
            .then(scrollMod)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(R.string.optics_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )

        CameraDropdown(
            cameras = repository.cameras,
            selected = selectedCamera,
            onSelected = onCameraSelected,
        )

        LensDropdown(
            entries = compatibleLenses,
            selected = selectedEntry,
            onSelected = onLensSelected,
        )

        if (activeCropLabel != null) {
            InfoBanner("Modo recorte automático sugerido: $activeCropLabel (${selectedEntry.lens.coverage})")
        }
        selectedEntry.adapter?.let { ad ->
            InfoBanner(stringResource(R.string.optics_adapter_banner, ad.brand, ad.model, fmt(ad.opticalFactor, 2)))
        }

        // Selector de criterio CoC
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ApplePillChip(
                selected = cocCriterion == CocCriterion.STANDARD,
                onClick = { onCocCriterionChange(CocCriterion.STANDARD) },
                label = stringResource(R.string.optics_coc_standard),
            )
            ApplePillChip(
                selected = cocCriterion == CocCriterion.ZEISS,
                onClick = { onCocCriterionChange(CocCriterion.ZEISS) },
                label = stringResource(R.string.optics_coc_zeiss),
            )
        }

        Surface(
            color = OpticalPalette.MachinedElevated,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val lens = selectedEntry.lens
                val safeFocalMin = lens.focalLengthMm.min.takeIf { it.isFinite() && it > 0.0 } ?: 18.0
                val safeFocalMax = lens.focalLengthMm.max.takeIf { it.isFinite() && it >= safeFocalMin } ?: safeFocalMin
                if (safeFocalMin < safeFocalMax) {
                    Text(stringResource(R.string.optics_focal_label, fmt(focalMm, 0), fmt(eqFocal35, 1)))
                    Slider(
                        value = focalMm.toFloat().coerceIn(safeFocalMin.toFloat(), safeFocalMax.toFloat()),
                        onValueChange = { onFocalChange(it.toDouble()) },
                        valueRange = safeFocalMin.toFloat()..safeFocalMax.toFloat(),
                        colors = appleSliderColors(),
                        modifier = Modifier.edgeSafeSlider().testTag("optics_focal_slider"),
                    )
                } else {
                    Text(stringResource(R.string.optics_prime_focal_label, fmt(focalMm, 0), fmt(eqFocal35, 1)))
                }

                Text(
                    stringResource(
                        R.string.optics_aperture_label,
                        fmt(effectiveSelectedF, 1),
                        fmt(minAvailableF, 1),
                        fmt(eqDofF, 1),
                    )
                )
                Slider(
                    value = effectiveSelectedF.toFloat(),
                    onValueChange = { onApertureChange(it.toDouble()) },
                    valueRange = minAvailableF.toFloat()..maxOf(minAvailableF.toFloat() + 0.1f, maxAvailableF.toFloat()),
                    colors = appleSliderColors(),
                    modifier = Modifier.edgeSafeSlider().testTag("optics_aperture_slider"),
                )

                val safeMfdF = lens.minFocusDistanceM.toFloat().takeIf { it.isFinite() && it > 0.01f } ?: 0.5f
                val focusUpperF = maxOf(20f, safeMfdF + 1f)
                Text(stringResource(R.string.optics_focus_distance_label, ltrIsolate(formatMeters(focusDistanceM))))
                Slider(
                    value = (focusDistanceM.toFloat().takeIf { it.isFinite() } ?: safeMfdF)
                        .coerceIn(safeMfdF, focusUpperF),
                    onValueChange = { onFocusDistanceChange(it.toDouble()) },
                    valueRange = safeMfdF..focusUpperF,
                    colors = appleSliderColors(),
                    modifier = Modifier.edgeSafeSlider().testTag("optics_focus_slider"),
                )

                Text(stringResource(R.string.optics_bg_distance, backgroundDistanceM))
                Slider(
                    value = backgroundDistanceM.toFloat(),
                    onValueChange = { backgroundDistanceM = it.toDouble() },
                    valueRange = 1f..50f,
                    colors = appleSliderColors(),
                    modifier = Modifier.edgeSafeSlider(),
                )
            }
        }

        Surface(
            color = OpticalPalette.MachinedElevated,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("FOV", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                MetricRow("Horizontal", "${fmt(fov.horizontalDeg, 1)}°")
                InsetDivider()
                MetricRow("Vertical", "${fmt(fov.verticalDeg, 1)}°")
                InsetDivider()
                MetricRow("Diagonal", "${fmt(fov.diagonalDeg, 1)}°")
                InsetDivider()
                MetricRow("Crop", "${fmt(cropFactor, 3)}× (${fmt(sensorWidthMm, 1)}×${fmt(sensorHeightMm, 1)} mm)")
                Spacer(Modifier.height(4.dp))
                Text("DoF", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                MetricRow("CoC", "${fmt(cocMm, 4)} mm")
                InsetDivider()
                MetricRow("H", formatMeters(dof.hyperfocalMm / 1000.0))
                InsetDivider()
                MetricRow("Dn", formatMeters(dof.nearLimitMm / 1000.0))
                InsetDivider()
                MetricRow("Df", if (dof.isInfiniteFar) "∞" else formatMeters(dof.farLimitMm / 1000.0))
                InsetDivider()
                MetricRow("Total", if (dof.isInfiniteFar) "∞" else formatMeters(dof.totalDofMm / 1000.0))
                InsetDivider()
                MetricRow(stringResource(R.string.optics_blur_disk), "${fmt(blurDiskMm, 3)} mm")
                if (diffractionLimited) {
                    Text(
                        text = stringResource(R.string.optics_diffraction_warn, airyUm, cocMm * 1000.0),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }

        // Estimador de distancia por estatura de sujeto
        Surface(
            color = OpticalPalette.MachinedElevated,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    stringResource(R.string.optics_subject_est),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    stringResource(
                        R.string.optics_subject_height_label,
                        fmt(subjectHeightM, 2),
                        fmt(frameFillRatio * 100.0, 0),
                    )
                )
                Slider(
                    value = frameFillRatio.toFloat(),
                    onValueChange = { frameFillRatio = it.toDouble() },
                    valueRange = 0.2f..0.95f,
                    colors = appleSliderColors(),
                    modifier = Modifier.edgeSafeSlider(),
                )
                MetricRow(stringResource(R.string.optics_est_distance), formatMeters(estDistanceM))
            }
        }

        if (widestPhoneLens != null && frameComparison != null) {
            Surface(
                color = OpticalPalette.MachinedElevated,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        "${widestPhoneLens.displayName} (${fmt(widestPhoneLens.hfovDeg, 1)}° H)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    when (frameComparison) {
                        is FrameMappingResult.FitsInsideHardware -> Text(
                            "${fmt(frameComparison.widthRatio * 100.0, 0)} % H × " +
                                "${fmt(frameComparison.heightRatio * 100.0, 0)} % V",
                            color = OpticalPalette.PrecisionCyan,
                        )
                        is FrameMappingResult.HardwareFovExceeded -> Text(
                            stringResource(
                                R.string.visor_fov_exceeded,
                                frameComparison.missingHorizontalDeg,
                                frameComparison.missingVerticalDeg,
                            ),
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CameraDropdown(
    cameras: List<CameraSpec>,
    selected: CameraSpec,
    onSelected: (CameraSpec) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = Modifier.fillMaxWidth()) {
        AppleSecondaryButton(
            text = "${selected.brand} ${selected.model} (${selected.sensor.format.uppercase()})",
            onClick = { expanded = true },
            modifier = Modifier.fillMaxWidth(),
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            cameras.forEach { cam ->
                val userTag = if (cam.id.startsWith("user.")) " [LOCAL]" else ""
                DropdownMenuItem(
                    text = { Text("${cam.brand} ${cam.model}$userTag · ${cam.sensor.widthMm}×${cam.sensor.heightMm} mm") },
                    onClick = {
                        expanded = false
                        onSelected(cam)
                    },
                )
            }
        }
    }
}

@Composable
private fun LensDropdown(
    entries: List<CompatibleLens>,
    selected: CompatibleLens,
    onSelected: (CompatibleLens) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = Modifier.fillMaxWidth()) {
        val tag = if (selected.isAdapted) " [adaptado]" else ""
        AppleSecondaryButton(
            text = "${selected.lens.brand} ${selected.lens.model}$tag",
            onClick = { expanded = true },
            modifier = Modifier.fillMaxWidth(),
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            entries.forEach { entry ->
                val entryTag = entry.adapter?.let { " · vía ${it.brand} ${it.model}" } ?: ""
                DropdownMenuItem(
                    text = { Text("${entry.lens.brand} ${entry.lens.model}$entryTag") },
                    onClick = {
                        expanded = false
                        onSelected(entry)
                    },
                )
            }
        }
    }
}

@Composable
private fun InfoBanner(text: String) {
    Text(text = text, color = OpticalPalette.OpticalAmber, style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun MetricRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
            label,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f).padding(end = 12.dp),
        )
        Text(ltrIsolate(value), fontWeight = FontWeight.Medium, softWrap = false)
    }
}
