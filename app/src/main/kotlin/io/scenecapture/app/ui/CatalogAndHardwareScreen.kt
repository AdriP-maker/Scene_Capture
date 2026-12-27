package io.scenecapture.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.scenecapture.app.BuildConfig
import io.scenecapture.app.R
import io.scenecapture.app.ui.components.AppleFormField
import io.scenecapture.app.ui.components.ApplePillChip
import io.scenecapture.app.ui.components.AppleSecondaryButton
import io.scenecapture.app.ui.components.ConfirmDeleteDialog
import io.scenecapture.app.ui.components.InsetDivider
import io.scenecapture.app.ui.components.InstrumentSegmentedRow
import io.scenecapture.app.ui.icons.OpticalIcons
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
import io.scenecapture.core.catalog.UserBundleCodec
import io.scenecapture.core.data.AppThemeMode
import io.scenecapture.core.data.UserCatalogStore
import io.scenecapture.core.thermal.ThermalBudget
import io.scenecapture.core.thermal.ThermalLevel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import java.io.ByteArrayOutputStream
import java.time.LocalDate

private sealed class PendingDeleteTarget(val label: String) {
    class Kit(val id: String, name: String) : PendingDeleteTarget(name)
    class Entity(val id: String, name: String) : PendingDeleteTarget(name)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CatalogAndHardwareScreen(
    repository: CatalogRepository,
    catalogStore: UserCatalogStore,
    activeCameraId: String,
    activeLensId: String,
    themeMode: AppThemeMode,
    onThemeModeChange: (AppThemeMode) -> Unit,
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
    val scope = rememberCoroutineScope()

    // 3 vistas resumidas: 0 = Mis Kits, 1 = Catálogo (Cámaras/Lentes/Adaptadores), 2 = Teléfono
    var section by remember { mutableIntStateOf(0) }
    var catalogKind by remember { mutableIntStateOf(0) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var statusIsError by remember { mutableStateOf(false) }

    var showNewKitSheet by remember { mutableStateOf(false) }
    var showNewCameraOverrideSheet by remember { mutableStateOf(false) }
    var showNewLensSheet by remember { mutableStateOf(false) }
    var showNewAdapterSheet by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<PendingDeleteTarget?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val result = runCatching {
                    withContext(Dispatchers.IO) {
                        val json = catalogStore.exportScBundleJson(
                            appId = context.packageName,
                            appVersion = BuildConfig.VERSION_NAME,
                        )
                        val out = context.contentResolver.openOutputStream(uri)
                            ?: error(resources.getString(R.string.gear_export_failed))
                        out.use { stream ->
                            stream.write(json.toByteArray(Charsets.UTF_8))
                            stream.flush()
                        }
                    }
                }
                if (result.isSuccess) {
                    statusIsError = false
                    statusMessage = resources.getString(R.string.gear_export_ok)
                } else {
                    statusIsError = true
                    statusMessage = result.exceptionOrNull()?.message
                        ?: resources.getString(R.string.gear_export_failed)
                }
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val result = runCatching {
                    withContext(Dispatchers.IO) {
                        val content = readBoundedUtf8(
                            context = context,
                            uri = uri,
                            maxBytes = UserBundleCodec.MAX_BUNDLE_BYTES,
                            tooLargeMessage = resources.getString(R.string.gear_import_too_large),
                        )
                        catalogStore.importScBundleJson(content)
                    }
                }
                if (result.isSuccess) {
                    val summary = result.getOrThrow()
                    statusIsError = false
                    statusMessage = resources.getString(R.string.gear_import_ok, summary.total)
                } else {
                    statusIsError = true
                    statusMessage = result.exceptionOrNull()?.message ?: "Error import"
                }
            }
        }
    }

    fun mountDisplayName(mountId: String): String =
        repository.findMount(mountId)?.name ?: mountId

    fun openAddForCurrentContext() {
        when (section) {
            0 -> showNewKitSheet = true
            1 -> when (catalogKind) {
                0 -> showNewCameraOverrideSheet = true
                1 -> showNewLensSheet = true
                else -> showNewAdapterSheet = true
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(OpticalPalette.CarbonBlack),
    ) {
        // Cabecera fija segura bajo status bar (título + botón circular '+')
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.nav_gear),
                style = MaterialTheme.typography.headlineLarge.copy(fontSize = 30.sp),
                fontWeight = FontWeight.Bold,
                color = OpticalPalette.BoneWhite,
            )
            if (section != 2) {
                Surface(
                    onClick = { openAddForCurrentContext() },
                    color = OpticalPalette.WarmIvory,
                    shape = CircleShape,
                    modifier = Modifier.size(40.dp).testTag("gear_add_fab"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = OpticalIcons.Plus,
                            contentDescription = stringResource(R.string.gear_add_cd),
                            tint = OpticalPalette.InkOnIvory,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
        HorizontalDivider(thickness = 0.5.dp, color = OpticalPalette.SubtleBorder)

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag("gear_lazy_list"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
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
                Text(
                    text = msg,
                    color = if (statusIsError) OpticalPalette.AlertRed else OpticalPalette.PrecisionCyan,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }

        when (section) {
            0 -> {
                items(repository.kits, key = { "kit_${it.id}" }) { kit ->
                    val camObj = repository.findCamera(kit.camera)
                    val camMeta = camObj?.let {
                        "${it.brand} ${it.model} · ${it.sensor.format.uppercase()} · ${mountDisplayName(it.mount)}"
                    } ?: kit.camera
                    val isActive = kit.camera == activeCameraId && kit.lenses.contains(activeLensId)
                    var menuOpen by remember { mutableStateOf(false) }

                    Surface(
                        color = OpticalPalette.AnodizedSurface,
                        shape = RoundedCornerShape(24.dp),
                        border = BorderStroke(0.5.dp, OpticalPalette.CardRim),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f).padding(end = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        kit.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = OpticalPalette.BoneWhite,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false),
                                    )
                                    if (isActive) {
                                        Surface(
                                            color = OpticalPalette.ActiveGreenPillBg,
                                            shape = CircleShape,
                                        ) {
                                            Text(
                                                stringResource(R.string.gear_active_badge),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = OpticalPalette.LevelGreen,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                                            )
                                        }
                                    }
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    if (!isActive) {
                                        Surface(
                                            onClick = {
                                                onActivateKit(
                                                    kit.camera,
                                                    kit.lenses.firstOrNull() ?: CatalogRepository.DEFAULT_LENS_ID,
                                                    kit.adapters.firstOrNull(),
                                                )
                                            },
                                            color = OpticalPalette.MachinedElevated,
                                            shape = CircleShape,
                                            border = BorderStroke(0.5.dp, OpticalPalette.CardRim),
                                            modifier = Modifier.testTag("kit_activate_${kit.id}"),
                                        ) {
                                            Text(
                                                stringResource(R.string.action_use_kit),
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = OpticalPalette.BoneWhite,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                            )
                                        }
                                    }
                                    Box {
                                        Surface(
                                            onClick = { menuOpen = true },
                                            color = OpticalPalette.AnodizedSurface,
                                            shape = CircleShape,
                                            modifier = Modifier.size(32.dp).testTag("kit_menu_${kit.id}"),
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = OpticalIcons.MoreHorizontal,
                                                    contentDescription = stringResource(R.string.kit_menu_cd),
                                                    tint = OpticalPalette.MutedSilver,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            }
                                        }
                                        DropdownMenu(
                                            expanded = menuOpen,
                                            onDismissRequest = { menuOpen = false },
                                            containerColor = OpticalPalette.MachinedElevated,
                                        ) {
                                            DropdownMenuItem(
                                                text = { Text(stringResource(R.string.action_activate)) },
                                                onClick = {
                                                    menuOpen = false
                                                    onActivateKit(
                                                        kit.camera,
                                                        kit.lenses.firstOrNull() ?: CatalogRepository.DEFAULT_LENS_ID,
                                                        kit.adapters.firstOrNull(),
                                                    )
                                                },
                                            )
                                            if (kit.id.startsWith("user.")) {
                                                DropdownMenuItem(
                                                    modifier = Modifier.testTag("kit_delete_${kit.id}"),
                                                    text = {
                                                        Text(
                                                            stringResource(R.string.action_delete),
                                                            color = OpticalPalette.AlertRed,
                                                        )
                                                    },
                                                    onClick = {
                                                        menuOpen = false
                                                        pendingDelete = PendingDeleteTarget.Kit(kit.id, kit.name)
                                                    },
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            Text(
                                text = camMeta,
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                color = OpticalPalette.MutedSilver,
                            )

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                kit.lenses.forEach { lid ->
                                    val lensSpec = repository.findLens(lid)
                                    val chipLabel = lensSpec?.let { compactGearLensName(it) } ?: lid
                                    Surface(
                                        color = OpticalPalette.LensChipBg,
                                        shape = CircleShape,
                                        border = BorderStroke(0.5.dp, OpticalPalette.CardRim),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Icon(
                                                imageVector = OpticalIcons.ApertureIris,
                                                contentDescription = null,
                                                tint = if (isActive) OpticalPalette.OpticalAmber else OpticalPalette.MutedSilver,
                                                modifier = Modifier.size(14.dp),
                                            )
                                            Text(
                                                text = chipLabel,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = OpticalPalette.BoneWhite,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Fila utilitaria discreta al pie: Exportar respaldo / Importar (`stitch_v060_gear.png`)
                item(key = "kits_backup_footer") {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                    ) {
                        AppleSecondaryButton(
                            text = stringResource(R.string.action_export_backup),
                            leadingIcon = OpticalIcons.ExportUpload,
                            onClick = { exportLauncher.launch("scene-capture-backup.scbundle.json") },
                        )
                        AppleSecondaryButton(
                            text = stringResource(R.string.action_import_backup),
                            leadingIcon = OpticalIcons.ImportDownload,
                            onClick = { importLauncher.launch(arrayOf("application/json", "text/plain")) },
                        )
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
                        items(repository.cameras, key = { "cam_${it.id}" }) { cam ->
                            val isUser = cam.id.startsWith("user.")
                            EntityCard(
                                entityId = cam.id,
                                title = "${cam.brand} ${cam.model}",
                                subtitle = "${cam.sensor.format.uppercase()} · ${cam.sensor.widthMm}×${cam.sensor.heightMm} mm · ${mountDisplayName(cam.mount)}",
                                isUser = isUser,
                                onDelete = if (isUser) {
                                    { pendingDelete = PendingDeleteTarget.Entity(cam.id, "${cam.brand} ${cam.model}") }
                                } else {
                                    null
                                },
                            )
                        }
                    }

                    1 -> {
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
                                onDelete = if (isUser) {
                                    { pendingDelete = PendingDeleteTarget.Entity(lens.id, "${lens.brand} ${lens.model}") }
                                } else {
                                    null
                                },
                            )
                        }
                    }

                    else -> {
                        items(repository.adapters, key = { "adapter_${it.id}" }) { ad ->
                            val isUser = ad.id.startsWith("user.")
                            EntityCard(
                                entityId = ad.id,
                                title = "${ad.brand} ${ad.model}",
                                subtitle = "${mountDisplayName(ad.lensMount)} → ${mountDisplayName(ad.bodyMount)} · ${fmt(ad.opticalFactor, 2)}×",
                                isUser = isUser,
                                onDelete = if (isUser) {
                                    { pendingDelete = PendingDeleteTarget.Entity(ad.id, "${ad.brand} ${ad.model}") }
                                } else {
                                    null
                                },
                            )
                        }
                    }
                }
            }

            else -> {
                item(key = "appearance_card") {
                    Surface(
                        color = OpticalPalette.AnodizedSurface,
                        shape = RoundedCornerShape(24.dp),
                        border = BorderStroke(0.5.dp, OpticalPalette.CardRim),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                stringResource(R.string.gear_appearance_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = OpticalPalette.BoneWhite,
                            )
                            InstrumentSegmentedRow(
                                options = listOf(
                                    stringResource(R.string.theme_system),
                                    stringResource(R.string.theme_dark),
                                    stringResource(R.string.theme_light),
                                ),
                                selectedIndex = themeMode.ordinal,
                                onSelect = { onThemeModeChange(AppThemeMode.entries[it]) },
                                tags = listOf("theme_mode_system", "theme_mode_dark", "theme_mode_light"),
                            )
                        }
                    }
                }

                item(key = "backup_card") {
                    Surface(
                        color = OpticalPalette.AnodizedSurface,
                        shape = RoundedCornerShape(24.dp),
                        border = BorderStroke(0.5.dp, OpticalPalette.CardRim),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                stringResource(R.string.gear_backup_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                AppleSecondaryButton(
                                    text = stringResource(R.string.action_export_short),
                                    leadingIcon = OpticalIcons.ExportUpload,
                                    onClick = { exportLauncher.launch("scene-capture-backup.scbundle.json") },
                                    modifier = Modifier.weight(1f),
                                )
                                AppleSecondaryButton(
                                    text = stringResource(R.string.action_import_backup),
                                    leadingIcon = OpticalIcons.ImportDownload,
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
                        modifier = Modifier.padding(top = 4.dp, bottom = 12.dp),
                    )
                }
            }
        }
        }
    }

    if (showNewKitSheet) {
        NewKitSheet(
            repository = repository,
            onDismiss = { showNewKitSheet = false },
            onSave = { kit ->
                catalogStore.saveKit(kit)
                showNewKitSheet = false
            },
        )
    }
    if (showNewCameraOverrideSheet) {
        NewCameraOverrideSheet(
            repository = repository,
            onDismiss = { showNewCameraOverrideSheet = false },
            onSave = { id, basedOn, label, coc ->
                val patch = buildJsonObject {
                    put("model", JsonPrimitive(label))
                    if (coc != null) {
                        put("sensor", buildJsonObject { put("cocMmOverride", JsonPrimitive(coc)) })
                    }
                }
                catalogStore.saveCameraOverride(id, basedOn, patch)
                showNewCameraOverrideSheet = false
            },
        )
    }
    if (showNewLensSheet) {
        NewLensSheet(
            onDismiss = { showNewLensSheet = false },
            onSave = { lens ->
                catalogStore.saveCustomLens(lens)
                showNewLensSheet = false
            },
        )
    }
    if (showNewAdapterSheet) {
        NewAdapterSheet(
            onDismiss = { showNewAdapterSheet = false },
            onSave = { ad ->
                catalogStore.saveCustomAdapter(ad)
                showNewAdapterSheet = false
            },
        )
    }

    pendingDelete?.let { target ->
        ConfirmDeleteDialog(
            title = stringResource(R.string.confirm_delete_title),
            message = stringResource(R.string.confirm_delete_body, target.label),
            onDismiss = { pendingDelete = null },
            onConfirm = {
                when (target) {
                    is PendingDeleteTarget.Kit -> catalogStore.deleteKit(target.id)
                    is PendingDeleteTarget.Entity -> catalogStore.deleteEntity(target.id)
                }
                pendingDelete = null
            },
        )
    }
}

private fun readBoundedUtf8(
    context: android.content.Context,
    uri: android.net.Uri,
    maxBytes: Int,
    tooLargeMessage: String,
): String {
    val input = context.contentResolver.openInputStream(uri)
        ?: error("No se pudo leer el archivo")
    return input.use { stream ->
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        var total = 0
        while (true) {
            val read = stream.read(buf)
            if (read <= 0) break
            total += read
            if (total > maxBytes) {
                error(tooLargeMessage)
            }
            out.write(buf, 0, read)
        }
        out.toString(Charsets.UTF_8.name())
    }
}

private val APERTURE_IN_NAME_REGEX = Regex("f/?\\d", RegexOption.IGNORE_CASE)

private fun compactGearLensName(lens: LensSpec): String {
    val fMin = lens.maxAperture.maxFNumberAt(lens.focalLengthMm.min)
    val fMax = lens.maxAperture.maxFNumberAt(lens.focalLengthMm.max)
    val fLbl = if (fMin == fMax) "f/${fmt(fMin, 1)}" else "f/${fmt(fMin, 1)}-${fmt(fMax, 1)}"
    return if (APERTURE_IN_NAME_REGEX.containsMatchIn(lens.model)) lens.model else "${lens.model} $fLbl"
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
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(0.5.dp, OpticalPalette.CardRim),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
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
                    Text(stringResource(R.string.action_delete), color = OpticalPalette.AlertRed)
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
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(0.5.dp, OpticalPalette.CardRim),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
                val thermalColor = when {
                    thermalBudget.level.severity >= ThermalLevel.SEVERE.severity -> OpticalPalette.AlertRed
                    thermalBudget.level == ThermalLevel.MODERATE -> OpticalPalette.OpticalAmber
                    else -> OpticalPalette.LevelGreen
                }
                val powerSaveSuffix = if (thermalBudget.powerSaveActive) {
                    " · ${stringResource(R.string.gear_power_save_active)}"
                } else {
                    ""
                }
                Text(
                    "${stringResource(R.string.gear_thermal_title)}: $thermalLabel · " +
                        "${thermalBudget.targetFpsMax} fps · máx. ${thermalBudget.maxPreviewWidth}×${thermalBudget.maxPreviewHeight}$powerSaveSuffix",
                    style = MaterialTheme.typography.bodySmall,
                    color = thermalColor,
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
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(0.5.dp, OpticalPalette.CardRim),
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
                color = OpticalPalette.BoneWhite,
            )
            Text(idText, style = MaterialTheme.typography.bodySmall, color = OpticalPalette.MutedSilver)
            InsetDivider()
            HwMetricRow(stringResource(R.string.gear_hw_physical_focal), "${fmt(lens.primaryFocalMm.toDouble(), 2)} mm")
            InsetDivider()
            HwMetricRow("Sensor activo", "${fmt(lens.activeSensorWidthMm.toDouble(), 2)} × ${fmt(lens.activeSensorHeightMm.toDouble(), 2)} mm")
            InsetDivider()
            HwMetricRow("FOV (H × V)", "${fmt(lens.hfovDeg, 1)}° × ${fmt(lens.vfovDeg, 1)}°")
            InsetDivider()
            HwMetricRow("Calibración foco", lens.focusCalibration.labelEs)
            InsetDivider()
            HwMetricRow("Bloqueo físico", lens.lockStrategy.labelEs)
            InsetDivider()
            HwMetricRow(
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
private fun HwMetricRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            label,
            color = OpticalPalette.MutedSilver,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.weight(1f).padding(end = 12.dp),
        )
        Text(
            value,
            fontWeight = FontWeight.Medium,
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
            color = OpticalPalette.BoneWhite,
            softWrap = false,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun NewKitSheet(
    repository: CatalogRepository,
    onDismiss: () -> Unit,
    onSave: (KitSpec) -> Unit,
) {
    val defaultCam = repository.findCamera(CatalogRepository.DEFAULT_CAMERA_ID) ?: repository.cameras.first()
    var name by remember { mutableStateOf("Kit Producción") }
    var selectedCameraId by remember { mutableStateOf(defaultCam.id) }
    val selectedCamera = repository.findCamera(selectedCameraId) ?: defaultCam
    val compatLenses = remember(selectedCamera.id, repository.lenses, repository.adapters) {
        repository.compatibleLensesFor(selectedCamera)
    }
    val chosenLensIds = remember(selectedCamera.id) {
        val initial = compatLenses.firstOrNull { it.lens.id == CatalogRepository.DEFAULT_LENS_ID }?.lens?.id
            ?: compatLenses.firstOrNull()?.lens?.id
        mutableStateListOf<String>().apply { if (initial != null) add(initial) }
    }

    val nameError = if (name.isBlank()) stringResource(R.string.err_name_required) else null
    val canSave = nameError == null && chosenLensIds.isNotEmpty()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = OpticalPalette.AnodizedSurface,
    ) {
        // unslop-anything-ignore unvirtualized-list -- bounded creation sheet for one kit
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                stringResource(R.string.gear_new_kit),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = OpticalPalette.BoneWhite,
            )
            AppleFormField(
                value = name,
                onValueChange = { name = it },
                label = "Nombre",
                errorText = nameError,
                fieldTag = "kit_name_input",
            )
            Text(
                stringResource(R.string.gear_kit_pick_camera),
                style = MaterialTheme.typography.labelMedium,
                color = OpticalPalette.MutedSilver,
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                repository.cameras.forEach { cam ->
                    ApplePillChip(
                        selected = cam.id == selectedCamera.id,
                        onClick = { selectedCameraId = cam.id },
                        label = "${cam.brand} ${cam.model}",
                    )
                }
            }
            Text(
                stringResource(R.string.gear_kit_pick_lenses),
                style = MaterialTheme.typography.labelMedium,
                color = OpticalPalette.MutedSilver,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                compatLenses.forEach { entry ->
                    val picked = chosenLensIds.contains(entry.lens.id)
                    ApplePillChip(
                        selected = picked,
                        onClick = {
                            if (picked) {
                                if (chosenLensIds.size > 1) chosenLensIds.remove(entry.lens.id)
                            } else {
                                chosenLensIds.add(entry.lens.id)
                            }
                        },
                        label = entry.lens.model,
                    )
                }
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
                    enabled = canSave,
                    shape = CircleShape,
                    modifier = Modifier.weight(1.3f).testTag("form_save_btn"),
                    onClick = {
                        onSave(
                            KitSpec(
                                id = UserCatalogStore.safeUserId("kit", name),
                                name = name.trim(),
                                camera = selectedCamera.id,
                                lenses = chosenLensIds.distinct(),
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NewCameraOverrideSheet(
    repository: CatalogRepository,
    onDismiss: () -> Unit,
    onSave: (id: String, basedOn: String, modelLabel: String, cocOverrideMm: Double?) -> Unit,
) {
    val base = repository.findCamera(CatalogRepository.DEFAULT_CAMERA_ID) ?: repository.cameras.first()
    var label by remember { mutableStateOf("${base.model} (personal)") }
    var cocText by remember { mutableStateOf("0.019") }

    val labelError = if (label.isBlank()) stringResource(R.string.err_name_required) else null
    val cocParsed = if (cocText.isBlank()) null else cocText.trim().toDoubleOrNull()
    val cocValid = cocText.isBlank() || (cocParsed != null && cocParsed.isFinite() && cocParsed in 0.001..1.0)
    val cocError = if (!cocValid) stringResource(R.string.err_coc_range) else null
    val canSave = labelError == null && cocValid

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = OpticalPalette.AnodizedSurface,
    ) {
        // unslop-anything-ignore unvirtualized-list -- bounded 2-field camera override form
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                stringResource(R.string.gear_new_camera),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(
                "Basado en: ${base.brand} ${base.model}",
                style = MaterialTheme.typography.bodySmall,
                color = OpticalPalette.MutedSilver,
            )
            AppleFormField(
                value = label,
                onValueChange = { label = it },
                label = "Etiqueta / modelo",
                errorText = labelError,
            )
            AppleFormField(
                value = cocText,
                onValueChange = { cocText = it },
                label = "CoC override (mm, opcional)",
                errorText = cocError,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                fieldTag = "cam_coc_input",
            )
            if (cocError != null) {
                Text(
                    cocError,
                    style = MaterialTheme.typography.labelSmall,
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
                    enabled = canSave,
                    shape = CircleShape,
                    modifier = Modifier.weight(1.3f).testTag("form_save_btn"),
                    onClick = {
                        onSave(
                            UserCatalogStore.safeUserId("cam", label),
                            base.id,
                            label.trim(),
                            cocParsed,
                        )
                    },
                ) {
                    Text(stringResource(R.string.action_save), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NewLensSheet(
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

    val fMinVal = focalMin.trim().toDoubleOrNull()
    val fMaxVal = focalMax.trim().toDoubleOrNull()
    val maxFVal = maxF.trim().toDoubleOrNull()
    val mfdVal = minFocus.trim().toDoubleOrNull()

    val brandErr = if (brand.isBlank()) stringResource(R.string.err_name_required) else null
    val modelErr = if (model.isBlank()) stringResource(R.string.err_name_required) else null
    val focalValid = fMinVal != null && fMaxVal != null &&
        fMinVal.isFinite() && fMaxVal.isFinite() &&
        fMinVal in 1.0..2000.0 && fMaxVal in fMinVal..2000.0
    val focalErr = if (!focalValid) stringResource(R.string.err_focal_range) else null
    val apValid = maxFVal != null && maxFVal.isFinite() && maxFVal in 0.7..22.0
    val apErr = if (!apValid) stringResource(R.string.err_aperture_range) else null
    val mfdValid = mfdVal != null && mfdVal.isFinite() && mfdVal in 0.05..15.0
    val mfdErr = if (!mfdValid) stringResource(R.string.err_mfd_range) else null
    val canSave = brandErr == null && modelErr == null && focalValid && apValid && mfdValid

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = OpticalPalette.AnodizedSurface,
    ) {
        // unslop-anything-ignore unvirtualized-list -- bounded 7-field custom lens form
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                stringResource(R.string.gear_new_lens),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            AppleFormField(value = brand, onValueChange = { brand = it }, label = "Marca", errorText = brandErr)
            AppleFormField(value = model, onValueChange = { model = it }, label = "Modelo", errorText = modelErr)
            AppleFormField(value = mount, onValueChange = { mount = it }, label = "Montura (ej. canon.rf, m42.m42)")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppleFormField(
                    value = focalMin,
                    onValueChange = { focalMin = it },
                    label = "f min",
                    errorText = if (!focalValid) "!" else null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    fieldTag = "lens_fmin_input",
                    modifier = Modifier.weight(1f),
                )
                AppleFormField(
                    value = focalMax,
                    onValueChange = { focalMax = it },
                    label = "f max",
                    errorText = if (!focalValid) "!" else null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    fieldTag = "lens_fmax_input",
                    modifier = Modifier.weight(1f),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppleFormField(
                    value = maxF,
                    onValueChange = { maxF = it },
                    label = stringResource(R.string.gear_field_max_f),
                    errorText = if (!apValid) "!" else null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    fieldTag = "lens_maxf_input",
                    modifier = Modifier.weight(1f),
                )
                AppleFormField(
                    value = minFocus,
                    onValueChange = { minFocus = it },
                    label = "MFD (m)",
                    errorText = if (!mfdValid) "!" else null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    fieldTag = "lens_mfd_input",
                    modifier = Modifier.weight(1f),
                )
            }
            val summaryErr = focalErr ?: apErr ?: mfdErr
            if (summaryErr != null) {
                Text(
                    summaryErr,
                    style = MaterialTheme.typography.labelSmall,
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
                    enabled = canSave,
                    shape = CircleShape,
                    modifier = Modifier.weight(1.3f).testTag("form_save_btn"),
                    onClick = {
                        val fMin = fMinVal ?: return@Button
                        val fMax = fMaxVal ?: return@Button
                        val ap = maxFVal ?: return@Button
                        val mfd = mfdVal ?: return@Button
                        val slugBase = "$brand-$model".lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-')
                        val lensId = if (slugBase.isNotBlank()) "user.$slugBase" else UserCatalogStore.safeUserId("lens", model)
                        onSave(
                            LensSpec(
                                id = lensId,
                                brand = brand.trim(),
                                model = model.trim(),
                                mounts = listOf(mount.trim().ifBlank { "canon.rf" }),
                                coverage = "full-frame",
                                type = if (fMin < fMax) "zoom" else "prime",
                                projection = "rectilinear",
                                focalLengthMm = FocalRangeSpec(fMin, fMax),
                                maxAperture = MaxAperture.Fixed(ap),
                                minAperture = maxOf(16.0, ap),
                                minFocusDistanceM = mfd,
                                meta = EntityMeta(
                                    sources = listOf(SourceRef("local:user", LocalDate.now().toString())),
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NewAdapterSheet(
    onDismiss: () -> Unit,
    onSave: (AdapterSpec) -> Unit,
) {
    var brand by remember { mutableStateOf("Generic") }
    var model by remember { mutableStateOf("Speed Booster 0.71x") }
    var lensMount by remember { mutableStateOf("canon.ef") }
    var bodyMount by remember { mutableStateOf("canon.rf") }
    var factor by remember { mutableStateOf("0.71") }

    val brandErr = if (brand.isBlank()) stringResource(R.string.err_name_required) else null
    val modelErr = if (model.isBlank()) stringResource(R.string.err_name_required) else null
    val fVal = factor.trim().toDoubleOrNull()
    val fValid = fVal != null && fVal.isFinite() && fVal in 0.25..4.0
    val fErr = if (!fValid) stringResource(R.string.err_factor_range) else null
    val canSave = brandErr == null && modelErr == null && fValid

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = OpticalPalette.AnodizedSurface,
    ) {
        // unslop-anything-ignore unvirtualized-list -- bounded 5-field custom adapter form
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                stringResource(R.string.gear_new_adapter),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            AppleFormField(value = brand, onValueChange = { brand = it }, label = "Marca", errorText = brandErr)
            AppleFormField(value = model, onValueChange = { model = it }, label = "Modelo", errorText = modelErr)
            AppleFormField(value = lensMount, onValueChange = { lensMount = it }, label = "Montura lente")
            AppleFormField(value = bodyMount, onValueChange = { bodyMount = it }, label = "Montura cuerpo")
            AppleFormField(
                value = factor,
                onValueChange = { factor = it },
                label = stringResource(R.string.gear_field_optical_factor),
                errorText = fErr,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                fieldTag = "adapter_factor_input",
            )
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
                    enabled = canSave,
                    shape = CircleShape,
                    modifier = Modifier.weight(1.3f).testTag("form_save_btn"),
                    onClick = {
                        val f = fVal ?: return@Button
                        val slugBase = "$brand-$model".lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-')
                        val adapterId = if (slugBase.isNotBlank()) "user.$slugBase" else UserCatalogStore.safeUserId("adapter", model)
                        onSave(
                            AdapterSpec(
                                id = adapterId,
                                brand = brand.trim(),
                                model = model.trim(),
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
                ) {
                    Text(stringResource(R.string.action_save), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
