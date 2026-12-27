package io.scenecapture.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.scenecapture.app.BuildConfig
import io.scenecapture.app.R
import io.scenecapture.app.ui.components.ApplePillChip
import io.scenecapture.app.ui.components.AppleSecondaryButton
import io.scenecapture.app.ui.components.InsetDivider
import io.scenecapture.app.ui.components.InstrumentSegmentedRow
import io.scenecapture.app.ui.theme.OpticalPalette
import io.scenecapture.camera.hal.DeviceCameraReport
import io.scenecapture.camera.hal.PhysicalLensInfo
import io.scenecapture.core.catalog.AdapterSpec
import io.scenecapture.core.catalog.CatalogRepository
import io.scenecapture.core.catalog.EntityMeta
import io.scenecapture.core.catalog.FocalRangeSpec
import io.scenecapture.core.catalog.KitSpec
import io.scenecapture.core.catalog.LensSpec
import io.scenecapture.core.catalog.MaxAperture
import io.scenecapture.core.catalog.SourceRef
import io.scenecapture.core.data.UserCatalogStore
import io.scenecapture.core.thermal.ThermalBudget
import io.scenecapture.core.thermal.ThermalLevel
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import java.time.LocalDate

@Composable
fun CatalogAndHardwareScreen(
    repository: CatalogRepository,
    catalogStore: UserCatalogStore,
    activeCameraId: String,
    activeLensId: String,
    report: DeviceCameraReport,
    thermalBudget: ThermalBudget,
    hasCameraPermission: Boolean,
    onRequestPermission: () -> Unit,
    onRefreshHardware: () -> Unit,
    onActivateKit: (cameraId: String, lensId: String, adapterId: String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    // 3 vistas resumidas: 0 = Mis Kits, 1 = Catálogo (Cámaras/Lentes/Adaptadores), 2 = Teléfono
    var section by remember { mutableIntStateOf(0) }
    var catalogKind by remember { mutableIntStateOf(0) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    var showNewKitDialog by remember { mutableStateOf(false) }
    var showNewCameraOverrideDialog by remember { mutableStateOf(false) }
    var showNewLensDialog by remember { mutableStateOf(false) }
    var showNewAdapterDialog by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            runCatching {
                val json = catalogStore.exportScBundleJson(
                    appId = context.packageName,
                    appVersion = BuildConfig.VERSION_NAME,
                )
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(json.toByteArray(Charsets.UTF_8))
                }
                statusMessage = resources.getString(R.string.gear_export_ok)
            }.onFailure { err ->
                statusMessage = "Error export: ${err.message}"
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            runCatching {
                val content = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    ?: error("No se pudo leer el archivo")
                val summary = catalogStore.importScBundleJson(content)
                statusMessage = resources.getString(R.string.gear_import_ok, summary.total)
            }.onFailure { err ->
                statusMessage = "Error import: ${err.message}"
            }
        }
    }

    fun mountDisplayName(mountId: String): String =
        repository.findMount(mountId)?.name ?: mountId

    LazyColumn(
        modifier = modifier.fillMaxSize().testTag("gear_lazy_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "section_tabs") {
            InstrumentSegmentedRow(
                options = listOf(
                    stringResource(R.string.gear_section_kits),
                    stringResource(R.string.gear_section_catalog),
                    stringResource(R.string.gear_section_phone),
                ),
                selectedIndex = section,
                onSelect = { section = it },
                tags = listOf("gear_section_kits", "gear_section_catalog", "gear_section_phone"),
            )
        }

        statusMessage?.let { msg ->
            item(key = "status_msg") {
                Text(msg, color = OpticalPalette.PrecisionCyan, style = MaterialTheme.typography.bodySmall)
            }
        }

        when (section) {
            0 -> {
                item(key = "new_kit_btn") {
                    Button(
                        onClick = { showNewKitDialog = true },
                        shape = CircleShape,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("+ ${stringResource(R.string.gear_new_kit)}", fontWeight = FontWeight.Bold)
                    }
                }
                items(repository.kits, key = { "kit_${it.id}" }) { kit ->
                    val camObj = repository.findCamera(kit.camera)
                    val camDisplay = camObj?.let {
                        "${it.brand} ${it.model} · ${it.sensor.format.uppercase()}"
                    } ?: kit.camera
                    val lensesDisplay = kit.lenses.joinToString(", ") { lid ->
                        repository.findLens(lid)?.let { "${it.brand} ${it.model}" } ?: lid
                    }
                    val isActive = kit.camera == activeCameraId && kit.lenses.contains(activeLensId)

                    Surface(
                        color = OpticalPalette.AnodizedSurface,
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    kit.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = OpticalPalette.BoneWhite,
                                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                                )
                                if (isActive) {
                                    Surface(
                                        color = OpticalPalette.MachinedElevated,
                                        shape = CircleShape,
                                    ) {
                                        Text(
                                            stringResource(R.string.gear_active_badge),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = OpticalPalette.LevelGreen,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        )
                                    }
                                }
                            }
                            Text(
                                stringResource(R.string.gear_body_label, camDisplay),
                                style = MaterialTheme.typography.bodyMedium,
                                color = OpticalPalette.BoneWhite,
                            )
                            Text(
                                stringResource(R.string.gear_lenses_list, lensesDisplay),
                                style = MaterialTheme.typography.bodySmall,
                                color = OpticalPalette.MutedSilver,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(
                                    modifier = Modifier.testTag("kit_activate_${kit.id}"),
                                    onClick = {
                                        onActivateKit(
                                            kit.camera,
                                            kit.lenses.firstOrNull() ?: CatalogRepository.DEFAULT_LENS_ID,
                                            kit.adapters.firstOrNull(),
                                        )
                                    },
                                ) {
                                    Text(
                                        stringResource(R.string.action_activate),
                                        color = OpticalPalette.BoneWhite,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                                if (kit.id.startsWith("user.")) {
                                    TextButton(
                                        modifier = Modifier.testTag("kit_delete_${kit.id}"),
                                        onClick = { catalogStore.deleteKit(kit.id) },
                                    ) {
                                        Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                item(key = "catalog_kind_chips") {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(
                            stringResource(R.string.gear_tab_cameras),
                            stringResource(R.string.gear_tab_lenses),
                            stringResource(R.string.gear_tab_adapters),
                        ).forEachIndexed { idx, label ->
                            ApplePillChip(
                                selected = catalogKind == idx,
                                onClick = { catalogKind = idx },
                                label = label,
                            )
                        }
                    }
                }

                when (catalogKind) {
                    0 -> {
                        item(key = "new_cam_btn") {
                            Button(
                                onClick = { showNewCameraOverrideDialog = true },
                                shape = CircleShape,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text("+ ${stringResource(R.string.gear_new_camera)}", fontWeight = FontWeight.Bold)
                            }
                        }
                        items(repository.cameras, key = { "cam_${it.id}" }) { cam ->
                            val isUser = cam.id.startsWith("user.")
                            EntityCard(
                                entityId = cam.id,
                                title = "${cam.brand} ${cam.model}",
                                subtitle = "${cam.sensor.format.uppercase()} · ${cam.sensor.widthMm}×${cam.sensor.heightMm} mm · ${mountDisplayName(cam.mount)}",
                                isUser = isUser,
                                onDelete = if (isUser) { { catalogStore.deleteEntity(cam.id) } } else null,
                            )
                        }
                    }

                    1 -> {
                        item(key = "new_lens_btn") {
                            Button(
                                onClick = { showNewLensDialog = true },
                                shape = CircleShape,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text("+ ${stringResource(R.string.gear_new_lens)}", fontWeight = FontWeight.Bold)
                            }
                        }
                        items(repository.lenses, key = { "lens_${it.id}" }) { lens ->
                            val isUser = lens.id.startsWith("user.")
                            val fMin = lens.maxAperture.maxFNumberAt(lens.focalLengthMm.min)
                            val fMax = lens.maxAperture.maxFNumberAt(lens.focalLengthMm.max)
                            val fLabel = if (fMin == fMax) "f/${fmt(fMin, 1)}" else "f/${fmt(fMin, 1)}–${fmt(fMax, 1)}"
                            val focalLabel = if (lens.focalLengthMm.min < lens.focalLengthMm.max) {
                                "${fmt(lens.focalLengthMm.min, 0)}–${fmt(lens.focalLengthMm.max, 0)} mm"
                            } else {
                                "${fmt(lens.focalLengthMm.min, 0)} mm"
                            }
                            val mountsHuman = lens.mounts.joinToString { mountDisplayName(it) }
                            EntityCard(
                                entityId = lens.id,
                                title = "${lens.brand} ${lens.model}",
                                subtitle = "$focalLabel · $fLabel · $mountsHuman",
                                isUser = isUser,
                                onDelete = if (isUser) { { catalogStore.deleteEntity(lens.id) } } else null,
                            )
                        }
                    }

                    else -> {
                        item(key = "new_adapter_btn") {
                            Button(
                                onClick = { showNewAdapterDialog = true },
                                shape = CircleShape,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text("+ ${stringResource(R.string.gear_new_adapter)}", fontWeight = FontWeight.Bold)
                            }
                        }
                        items(repository.adapters, key = { "adapter_${it.id}" }) { ad ->
                            val isUser = ad.id.startsWith("user.")
                            EntityCard(
                                entityId = ad.id,
                                title = "${ad.brand} ${ad.model}",
                                subtitle = "${mountDisplayName(ad.lensMount)} → ${mountDisplayName(ad.bodyMount)} · ${fmt(ad.opticalFactor, 2)}×",
                                isUser = isUser,
                                onDelete = if (isUser) { { catalogStore.deleteEntity(ad.id) } } else null,
                            )
                        }
                    }
                }
            }

            else -> {
                item(key = "backup_card") {
                    Surface(
                        color = OpticalPalette.AnodizedSurface,
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                stringResource(R.string.gear_backup_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                AppleSecondaryButton(
                                    text = stringResource(R.string.action_export_bundle),
                                    onClick = { exportLauncher.launch("scene-capture-backup.scbundle.json") },
                                    modifier = Modifier.weight(1f),
                                )
                                AppleSecondaryButton(
                                    text = stringResource(R.string.action_import_bundle),
                                    onClick = { importLauncher.launch(arrayOf("application/json", "text/plain")) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }

                item(key = "hw_summary") {
                    HardwareSummaryCard(
                        report = report,
                        thermalBudget = thermalBudget,
                        hasCameraPermission = hasCameraPermission,
                        onRequestPermission = onRequestPermission,
                        onRefresh = onRefreshHardware,
                    )
                }

                if (report.backLenses.isEmpty()) {
                    item(key = "no_back_lenses") {
                        Text(
                            stringResource(R.string.gear_no_back_lenses),
                            color = OpticalPalette.MutedSilver,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                } else {
                    items(
                        items = report.backLenses,
                        key = { "hw_${it.logicalCameraId}_${it.physicalCameraId ?: "log"}" },
                    ) { lens ->
                        PhysicalLensDetailCard(lens)
                    }
                }

                item(key = "offline_footer") {
                    val flavorBadge = if (BuildConfig.ALLOW_PROPRIETARY_DEPTH) "FULL" else "FOSS"
                    Text(
                        stringResource(R.string.gear_offline_footer, BuildConfig.VERSION_NAME, flavorBadge),
                        style = MaterialTheme.typography.labelSmall,
                        color = OpticalPalette.DimEngraving,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
        }
    }

    if (showNewKitDialog) {
        NewKitDialog(
            repository = repository,
            onDismiss = { showNewKitDialog = false },
            onSave = { kit ->
                catalogStore.saveKit(kit)
                showNewKitDialog = false
            },
        )
    }
    if (showNewCameraOverrideDialog) {
        NewCameraOverrideDialog(
            repository = repository,
            onDismiss = { showNewCameraOverrideDialog = false },
            onSave = { id, basedOn, label, coc ->
                val patch = buildJsonObject {
                    put("model", JsonPrimitive(label))
                    if (coc != null) {
                        put("sensor", buildJsonObject { put("cocMmOverride", JsonPrimitive(coc)) })
                    }
                }
                catalogStore.saveCameraOverride(id, basedOn, patch)
                showNewCameraOverrideDialog = false
            },
        )
    }
    if (showNewLensDialog) {
        NewLensDialog(
            onDismiss = { showNewLensDialog = false },
            onSave = { lens ->
                catalogStore.saveCustomLens(lens)
                showNewLensDialog = false
            },
        )
    }
    if (showNewAdapterDialog) {
        NewAdapterDialog(
            onDismiss = { showNewAdapterDialog = false },
            onSave = { ad ->
                catalogStore.saveCustomAdapter(ad)
                showNewAdapterDialog = false
            },
        )
    }
}

@Composable
private fun EntityCard(
    entityId: String,
    title: String,
    subtitle: String,
    isUser: Boolean,
    onDelete: (() -> Unit)?,
) {
    Surface(
        color = OpticalPalette.AnodizedSurface,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    if (isUser) "$title [${stringResource(R.string.gear_user_badge)}]" else title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = OpticalPalette.BoneWhite,
                )
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = OpticalPalette.MutedSilver,
                )
            }
            if (onDelete != null) {
                TextButton(
                    modifier = Modifier.testTag("entity_delete_$entityId"),
                    onClick = onDelete,
                ) {
                    Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun HardwareSummaryCard(
    report: DeviceCameraReport,
    thermalBudget: ThermalBudget,
    hasCameraPermission: Boolean,
    onRequestPermission: () -> Unit,
    onRefresh: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Surface(
            color = OpticalPalette.AnodizedSurface,
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    "${report.manufacturer} ${report.model} · API ${report.androidSdk}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    "Camera2: ${report.overallTier.labelEs}",
                    color = if (report.overallTier.supportsFullPhysicalControl) {
                        OpticalPalette.PrecisionCyan
                    } else {
                        OpticalPalette.OpticalAmber
                    },
                    style = MaterialTheme.typography.bodySmall,
                )
                val thermalLabel = stringResource(
                    when (thermalBudget.level) {
                        ThermalLevel.NOMINAL -> R.string.thermal_nominal
                        ThermalLevel.LIGHT -> R.string.thermal_light
                        ThermalLevel.MODERATE -> R.string.thermal_moderate
                        ThermalLevel.SEVERE -> R.string.thermal_severe
                        ThermalLevel.CRITICAL -> R.string.thermal_critical
                    }
                )
                val powerSaveSuffix = if (thermalBudget.powerSaveActive) {
                    " · ${stringResource(R.string.gear_power_save_active)}"
                } else {
                    ""
                }
                Text(
                    "${stringResource(R.string.gear_thermal_title)}: $thermalLabel · " +
                        "${thermalBudget.targetFpsMax} fps · máx. ${thermalBudget.maxPreviewWidth}×${thermalBudget.maxPreviewHeight}$powerSaveSuffix",
                    style = MaterialTheme.typography.bodySmall,
                    color = OpticalPalette.MutedSilver,
                )
                report.probeWarning?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!hasCameraPermission) {
                Button(
                    onClick = onRequestPermission,
                    shape = CircleShape,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(stringResource(R.string.action_grant_camera))
                }
            }
            AppleSecondaryButton(
                text = stringResource(R.string.action_refresh),
                onClick = onRefresh,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun PhysicalLensDetailCard(lens: PhysicalLensInfo) {
    Surface(
        color = OpticalPalette.AnodizedSurface,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            val idText = if (lens.physicalCameraId != null) {
                "Lógica ${lens.logicalCameraId} / Física ${lens.physicalCameraId}"
            } else {
                "Independiente ${lens.logicalCameraId}"
            }
            Text(
                "${lens.displayName} (${fmt(lens.equivalentFocal35Mm, 1)} mm eq.)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
            )
            Text(idText, style = MaterialTheme.typography.bodySmall, color = OpticalPalette.MutedSilver)
            InsetDivider()
            HwLine(stringResource(R.string.gear_hw_physical_focal), "${fmt(lens.primaryFocalMm.toDouble(), 2)} mm")
            InsetDivider()
            HwLine("Sensor activo", "${fmt(lens.activeSensorWidthMm.toDouble(), 2)} × ${fmt(lens.activeSensorHeightMm.toDouble(), 2)} mm")
            InsetDivider()
            HwLine("FOV (H × V)", "${fmt(lens.hfovDeg, 1)}° × ${fmt(lens.vfovDeg, 1)}°")
            InsetDivider()
            HwLine("Calibración foco", lens.focusCalibration.labelEs)
            InsetDivider()
            HwLine("Bloqueo físico", lens.lockStrategy.labelEs)
            InsetDivider()
            HwLine(
                "Capacidades",
                buildList {
                    if (lens.supportsManualSensor) add("MANUAL_SENSOR")
                    if (lens.supportsRaw) add("RAW")
                    if (lens.supportsDepthOutput) add("DEPTH_OUTPUT")
                }.joinToString(" · ").ifEmpty { stringResource(R.string.gear_hw_standard) },
            )
        }
    }
}

@Composable
private fun HwLine(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
            label,
            color = OpticalPalette.MutedSilver,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.weight(1f).padding(end = 12.dp),
        )
        Text(
            value,
            fontWeight = FontWeight.Medium,
            style = MaterialTheme.typography.bodySmall,
            color = OpticalPalette.BoneWhite,
            softWrap = false,
        )
    }
}

@Composable
private fun NewKitDialog(
    repository: CatalogRepository,
    onDismiss: () -> Unit,
    onSave: (KitSpec) -> Unit,
) {
    var name by remember { mutableStateOf("Kit Producción") }
    val defaultCam = repository.findCamera(CatalogRepository.DEFAULT_CAMERA_ID) ?: repository.cameras.first()
    val defaultLens = repository.compatibleLensesFor(defaultCam)
        .firstOrNull { it.lens.id == CatalogRepository.DEFAULT_LENS_ID }?.lens
        ?: repository.compatibleLensesFor(defaultCam).first().lens
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = OpticalPalette.AnodizedSurface,
        title = { Text(stringResource(R.string.gear_new_kit)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nombre") })
                Text("${defaultCam.brand} ${defaultCam.model} + ${defaultLens.model}", style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val slug = name.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-')
                    onSave(
                        KitSpec(
                            id = "user.kit-$slug",
                            name = name.ifBlank { "Kit" },
                            camera = defaultCam.id,
                            lenses = listOf(defaultLens.id),
                        )
                    )
                },
            ) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@Composable
private fun NewCameraOverrideDialog(
    repository: CatalogRepository,
    onDismiss: () -> Unit,
    onSave: (id: String, basedOn: String, modelLabel: String, cocOverrideMm: Double?) -> Unit,
) {
    val base = repository.findCamera(CatalogRepository.DEFAULT_CAMERA_ID) ?: repository.cameras.first()
    var label by remember { mutableStateOf("${base.model} (personal)") }
    var cocText by remember { mutableStateOf("0.019") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = OpticalPalette.AnodizedSurface,
        title = { Text(stringResource(R.string.gear_new_camera)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("Basado en: ${base.brand} ${base.model}", style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(value = label, onValueChange = { label = it }, label = { Text("Etiqueta / modelo") })
                OutlinedTextField(value = cocText, onValueChange = { cocText = it }, label = { Text("CoC override (mm, opcional)") })
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val slug = label.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-')
                    onSave("user.$slug", base.id, label.ifBlank { base.model }, cocText.toDoubleOrNull())
                },
            ) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@Composable
private fun NewLensDialog(
    onDismiss: () -> Unit,
    onSave: (LensSpec) -> Unit,
) {
    var brand by remember { mutableStateOf("Vintage") }
    var model by remember { mutableStateOf("Helios 44-2 58mm f/2") }
    var mount by remember { mutableStateOf("m42.m42") }
    var focalMin by remember { mutableStateOf("58") }
    var focalMax by remember { mutableStateOf("58") }
    var maxF by remember { mutableStateOf("2.0") }
    var minFocus by remember { mutableStateOf("0.5") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = OpticalPalette.AnodizedSurface,
        title = { Text(stringResource(R.string.gear_new_lens)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                OutlinedTextField(value = brand, onValueChange = { brand = it }, label = { Text("Marca") })
                OutlinedTextField(value = model, onValueChange = { model = it }, label = { Text("Modelo") })
                OutlinedTextField(value = mount, onValueChange = { mount = it }, label = { Text("Montura (ej. canon.rf, m42.m42)") })
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = focalMin, onValueChange = { focalMin = it }, label = { Text("f min") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = focalMax, onValueChange = { focalMax = it }, label = { Text("f max") }, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = maxF, onValueChange = { maxF = it }, label = { Text(stringResource(R.string.gear_field_max_f)) }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = minFocus, onValueChange = { minFocus = it }, label = { Text("MFD (m)") }, modifier = Modifier.weight(1f))
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val fMin = focalMin.toDoubleOrNull()?.coerceAtLeast(1.0) ?: 50.0
                    val fMax = focalMax.toDoubleOrNull()?.coerceAtLeast(fMin) ?: fMin
                    val slug = "$brand-$model".lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-')
                    onSave(
                        LensSpec(
                            id = "user.$slug",
                            brand = brand.ifBlank { "User" },
                            model = model.ifBlank { "Custom Lens" },
                            mounts = listOf(mount.trim().ifBlank { "canon.rf" }),
                            coverage = "full-frame",
                            type = if (fMin < fMax) "zoom" else "prime",
                            projection = "rectilinear",
                            focalLengthMm = FocalRangeSpec(fMin, fMax),
                            maxAperture = MaxAperture.Fixed(maxF.toDoubleOrNull()?.coerceAtLeast(0.7) ?: 2.0),
                            minAperture = 16.0,
                            minFocusDistanceM = minFocus.toDoubleOrNull()?.coerceAtLeast(0.05) ?: 0.5,
                            meta = EntityMeta(
                                sources = listOf(SourceRef("local:user", LocalDate.now().toString())),
                                verification = "community",
                            ),
                        )
                    )
                },
            ) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@Composable
private fun NewAdapterDialog(
    onDismiss: () -> Unit,
    onSave: (AdapterSpec) -> Unit,
) {
    var brand by remember { mutableStateOf("Generic") }
    var model by remember { mutableStateOf("Speed Booster 0.71x") }
    var lensMount by remember { mutableStateOf("canon.ef") }
    var bodyMount by remember { mutableStateOf("canon.rf") }
    var factor by remember { mutableStateOf("0.71") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = OpticalPalette.AnodizedSurface,
        title = { Text(stringResource(R.string.gear_new_adapter)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                OutlinedTextField(value = brand, onValueChange = { brand = it }, label = { Text("Marca") })
                OutlinedTextField(value = model, onValueChange = { model = it }, label = { Text("Modelo") })
                OutlinedTextField(value = lensMount, onValueChange = { lensMount = it }, label = { Text("Montura lente") })
                OutlinedTextField(value = bodyMount, onValueChange = { bodyMount = it }, label = { Text("Montura cuerpo") })
                OutlinedTextField(value = factor, onValueChange = { factor = it }, label = { Text(stringResource(R.string.gear_field_optical_factor)) })
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val f = factor.toDoubleOrNull()?.coerceIn(0.5, 3.0) ?: 1.0
                    val slug = "$brand-$model".lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-')
                    onSave(
                        AdapterSpec(
                            id = "user.$slug",
                            brand = brand.ifBlank { "User" },
                            model = model.ifBlank { "Adapter" },
                            lensMount = lensMount.trim().ifBlank { "canon.ef" },
                            bodyMount = bodyMount.trim().ifBlank { "canon.rf" },
                            type = when {
                                f < 0.99 -> "focal-reducer"
                                f > 1.01 -> "teleconverter"
                                else -> "mechanical"
                            },
                            opticalFactor = f,
                            electronic = false,
                            meta = EntityMeta(
                                sources = listOf(SourceRef("local:user", LocalDate.now().toString())),
                                verification = "community",
                            ),
                        )
                    )
                },
            ) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}
