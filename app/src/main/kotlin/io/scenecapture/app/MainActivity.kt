package io.scenecapture.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.scenecapture.app.ui.CalculatorScreen
import io.scenecapture.app.ui.CatalogAndHardwareScreen
import io.scenecapture.app.ui.ExposureMeterScreen
import io.scenecapture.app.ui.LiveFramingScreen
import io.scenecapture.app.ui.theme.SceneCaptureTheme
import io.scenecapture.camera.hal.selectionKey
import io.scenecapture.core.catalog.CatalogRepository
import io.scenecapture.core.data.UserPreferences
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private lateinit var container: AppContainer

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        container = AppContainer(applicationContext)
        setContent {
            SceneCaptureTheme {
                SceneCaptureApp(container = container)
            }
        }
    }

    override fun onDestroy() {
        container.release()
        super.onDestroy()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SceneCaptureApp(container: AppContainer) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    val repository by container.catalogStore.repository.collectAsState()
    val prefs by container.preferencesRepository.preferences.collectAsState(initial = UserPreferences())
    val sessionState by container.cameraController.sessionState.collectAsState()
    val sceneAnalysis by container.cameraController.sceneAnalysis.collectAsState()
    val levelReading by container.horizonLevelMonitor.reading.collectAsState()
    val thermalBudget by container.thermalMonitor.budget.collectAsState()

    var selectedTab by remember { mutableIntStateOf(0) }
    var meterUseLiveEv by remember { mutableStateOf(true) }
    var isResumed by remember { mutableStateOf(true) }
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var cameraReport by remember { mutableStateOf(container.lensProber.probeBackLenses()) }

    val selectedCamera = repository.findCamera(prefs.selectedCameraId)
        ?: repository.findCamera(CatalogRepository.DEFAULT_CAMERA_ID)
        ?: repository.cameras.first()
    val compatibleLenses = remember(selectedCamera.id, repository.lenses, repository.adapters) {
        repository.compatibleLensesFor(selectedCamera)
    }
    val selectedEntry = compatibleLenses.firstOrNull {
        it.lens.id == prefs.selectedLensId && it.adapter?.id == prefs.selectedAdapterId
    } ?: compatibleLenses.firstOrNull { it.lens.id == prefs.selectedLensId }
        ?: compatibleLenses.firstOrNull { it.lens.id == CatalogRepository.DEFAULT_LENS_ID }
        ?: compatibleLenses.first()

    var focalMm by remember(selectedEntry.lens.id, selectedEntry.adapter?.id) {
        mutableDoubleStateOf(selectedEntry.lens.focalLengthMm.min)
    }
    var aperture by remember(selectedEntry.lens.id, selectedEntry.adapter?.id) {
        mutableDoubleStateOf(selectedEntry.lens.maxAperture.maxFNumberAt(selectedEntry.lens.focalLengthMm.min))
    }
    var focusDistanceM by remember(selectedEntry.lens.id) {
        mutableDoubleStateOf(3.0.coerceAtLeast(selectedEntry.lens.minFocusDistanceM))
    }

    val safeAperture = aperture.coerceIn(
        selectedEntry.lens.maxAperture.maxFNumberAt(focalMm),
        selectedEntry.lens.minAperture ?: 22.0,
    )

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasCameraPermission = granted
        cameraReport = container.lensProber.probeBackLenses()
    }

    // Ciclo de vida: activa sensores/térmico en ON_RESUME y apaga cámara/sensores en ON_PAUSE.
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    isResumed = true
                    container.thermalMonitor.start()
                    container.horizonLevelMonitor.start()
                }
                Lifecycle.Event.ON_PAUSE -> {
                    isResumed = false
                    container.cameraController.close()
                    container.horizonLevelMonitor.stop()
                    container.thermalMonitor.stop()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val meterLens = prefs.pinnedPhysicalLensKey?.let { key ->
        cameraReport.backLenses.firstOrNull { it.selectionKey() == key }
    } ?: cameraReport.mainBackLens ?: cameraReport.backLenses.firstOrNull()

    LaunchedEffect(
        selectedTab,
        meterUseLiveEv,
        hasCameraPermission,
        thermalBudget.pauseCamera,
        meterLens?.selectionKey(),
        isResumed,
    ) {
        if (isResumed && selectedTab == 2 && meterUseLiveEv && hasCameraPermission && !thermalBudget.pauseCamera && meterLens != null) {
            container.cameraController.setHeadlessMetering(enabled = true, lens = meterLens)
        } else {
            container.cameraController.setHeadlessMetering(enabled = false, lens = null)
        }
    }

    LaunchedEffect(prefs.spotMetering, thermalBudget) {
        container.cameraController.updateSettings(
            spotMetering = prefs.spotMetering,
            budget = thermalBudget,
        )
    }

    val flavorBadge = if (BuildConfig.ALLOW_PROPRIETARY_DEPTH) "FULL" else "FOSS"
    val compactNav = LocalConfiguration.current.fontScale >= 1.35f

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "${stringResource(R.string.app_name)} · $flavorBadge",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(),
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Text("⌖") },
                    label = {
                        Text(
                            stringResource(R.string.nav_visor),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Text("ƒ") },
                    label = {
                        Text(
                            stringResource(R.string.nav_optics),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Text("EV") },
                    label = {
                        Text(
                            stringResource(if (compactNav) R.string.nav_meter_short else R.string.nav_meter),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                )
                NavigationBarItem(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    icon = { Text("▤") },
                    label = {
                        Text(
                            stringResource(R.string.nav_gear),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                )
            }
        },
    ) { innerPadding ->
        when (selectedTab) {
            0 -> LiveFramingScreen(
                camera = selectedCamera,
                entry = selectedEntry,
                focalMm = focalMm,
                aperture = safeAperture,
                focusDistanceM = focusDistanceM,
                onFocalChange = { focalMm = it },
                onApertureChange = { aperture = it },
                onFocusDistanceChange = { focusDistanceM = it },
                prefs = prefs,
                onGuideChange = { g -> scope.launch { container.preferencesRepository.setCompositionGuide(g) } },
                onAspectChange = { m -> scope.launch { container.preferencesRepository.setAspectMask(m) } },
                onFrameOrientationChange = { o -> scope.launch { container.preferencesRepository.setFrameOrientation(o) } },
                onSafeZonesToggle = { e -> scope.launch { container.preferencesRepository.setShowSafeZones(e) } },
                onSpotMeteringToggle = { e -> scope.launch { container.preferencesRepository.setSpotMetering(e) } },
                onPinLens = { k -> scope.launch { container.preferencesRepository.setPinnedPhysicalLensKey(k) } },
                onOverlayModeChange = { m -> scope.launch { container.preferencesRepository.setOverlayMode(m) } },
                onSceneAssistToggle = { e -> scope.launch { container.preferencesRepository.setSceneAssistEnabled(e) } },
                sceneAnalysis = sceneAnalysis,
                report = cameraReport,
                hasCameraPermission = hasCameraPermission,
                isResumed = isResumed,
                onRequestPermission = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                sessionState = sessionState,
                cameraController = container.cameraController,
                levelReading = levelReading,
                thermalBudget = thermalBudget,
                onResumeFromThermal = { container.thermalMonitor.forceResumeIfCooled() },
                modifier = Modifier.padding(innerPadding),
            )

            1 -> CalculatorScreen(
                repository = repository,
                selectedCamera = selectedCamera,
                compatibleLenses = compatibleLenses,
                selectedEntry = selectedEntry,
                focalMm = focalMm,
                aperture = safeAperture,
                focusDistanceM = focusDistanceM,
                cocCriterion = prefs.cocCriterion,
                onCameraSelected = { cam ->
                    scope.launch { container.preferencesRepository.selectCamera(cam.id) }
                },
                onLensSelected = { ent ->
                    scope.launch { container.preferencesRepository.selectLens(ent.lens.id, ent.adapter?.id) }
                },
                onFocalChange = { focalMm = it },
                onApertureChange = { aperture = it },
                onFocusDistanceChange = { focusDistanceM = it },
                onCocCriterionChange = { c -> scope.launch { container.preferencesRepository.setCocCriterion(c) } },
                cameraReport = cameraReport,
                modifier = Modifier.padding(innerPadding),
            )

            2 -> ExposureMeterScreen(
                repository = repository,
                catalogStore = container.catalogStore,
                camera = selectedCamera,
                entry = selectedEntry,
                focalMm = focalMm,
                simulatedAperture = safeAperture,
                spotMetering = prefs.spotMetering,
                onSpotMeteringToggle = { e -> scope.launch { container.preferencesRepository.setSpotMetering(e) } },
                useLiveEv = meterUseLiveEv,
                onUseLiveEvChange = { meterUseLiveEv = it },
                prefs = prefs,
                onMeterCalibratedModeChange = { e -> scope.launch { container.preferencesRepository.setMeterCalibratedMode(e) } },
                onEvCompensationChange = { ev -> scope.launch { container.preferencesRepository.setEvCompensation(ev) } },
                onSelectedCalibrationChange = { id -> scope.launch { container.preferencesRepository.setSelectedCalibrationId(id) } },
                onObserverLocationChange = { lat, lon, label ->
                    scope.launch { container.preferencesRepository.setObserverLocation(lat, lon, label) }
                },
                cameraReport = cameraReport,
                meterLens = meterLens,
                hasCameraPermission = hasCameraPermission,
                onRequestPermission = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                thermalBudget = thermalBudget,
                sessionState = sessionState,
                modifier = Modifier.padding(innerPadding),
            )

            3 -> CatalogAndHardwareScreen(
                repository = repository,
                catalogStore = container.catalogStore,
                report = cameraReport,
                thermalBudget = thermalBudget,
                hasCameraPermission = hasCameraPermission,
                onRequestPermission = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                onRefreshHardware = {
                    cameraReport = container.lensProber.probeBackLenses()
                    container.thermalMonitor.refresh()
                },
                onActivateKit = { camId, lensId, adapterId ->
                    scope.launch {
                        container.preferencesRepository.setKitSelection(camId, lensId, adapterId)
                    }
                    selectedTab = 0
                },
                modifier = Modifier.padding(innerPadding),
            )
        }
    }
}
