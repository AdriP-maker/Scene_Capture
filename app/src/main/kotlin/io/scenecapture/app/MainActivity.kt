package io.scenecapture.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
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
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.scenecapture.app.ui.CatalogAndHardwareScreen
import io.scenecapture.app.ui.ExposureMeterScreen
import io.scenecapture.app.ui.LiveFramingScreen
import io.scenecapture.app.ui.WelcomeOnboardingOverlay
import io.scenecapture.app.ui.components.BottomNavDestination
import io.scenecapture.app.ui.components.SceneCaptureBottomBar
import io.scenecapture.app.ui.icons.OpticalIcons
import io.scenecapture.app.ui.theme.OpticalPalette
import io.scenecapture.app.ui.theme.SceneCaptureTheme
import io.scenecapture.camera.hal.CameraSessionState
import io.scenecapture.camera.hal.selectionKey
import io.scenecapture.core.catalog.CatalogRepository
import io.scenecapture.core.catalog.CompatibleLens
import io.scenecapture.core.data.AppThemeMode
import io.scenecapture.core.data.UserPreferences
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private lateinit var container: AppContainer

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        container = AppContainer(applicationContext)
        setContent {
            SceneCaptureApp(activity = this, container = container)
        }
    }

    override fun onDestroy() {
        container.release()
        super.onDestroy()
    }
}

@Composable
private fun SceneCaptureApp(activity: ComponentActivity, container: AppContainer) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    val repository by container.catalogStore.repository.collectAsState()
    val loadedPrefs by container.preferencesRepository.preferences.collectAsState(initial = null)
    val prefs = loadedPrefs ?: UserPreferences()
    val sessionState by container.cameraController.sessionState.collectAsState()
    val sceneAnalysis by container.cameraController.sceneAnalysis.collectAsState()
    val levelReading by container.horizonLevelMonitor.reading.collectAsState()
    val thermalBudget by container.thermalMonitor.budget.collectAsState()
    var lastKnownLiveEv100 by remember { mutableStateOf<Double?>(null) }

    LaunchedEffect(sessionState) {
        val latestEv = (sessionState as? CameraSessionState.Open)?.lastFrame?.ev100
        if (latestEv != null && latestEv.isFinite()) {
            lastKnownLiveEv100 = latestEv
        }
    }

    // 3 espacios limpios: 0 = Visor, 1 = Luz y Sol, 2 = Mi Equipo
    var selectedTab by remember { mutableIntStateOf(0) }
    var meterSubTab by remember { mutableIntStateOf(0) }
    var manualGuideOpen by remember { mutableStateOf(false) }
    var meterUseLiveEv by remember { mutableStateOf(true) }
    var isResumed by remember { mutableStateOf(true) }
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var cameraReport by remember { mutableStateOf(container.lensProber.probeBackLenses()) }

    val defaultCamera = repository.findCamera(CatalogRepository.DEFAULT_CAMERA_ID)
        ?: repository.cameras.first()
    val candidateCamera = repository.findCamera(prefs.selectedCameraId) ?: defaultCamera
    val candidateLenses = remember(candidateCamera.id, repository.lenses, repository.adapters) {
        repository.compatibleLensesFor(candidateCamera)
    }
    val selectedCamera = if (candidateLenses.isNotEmpty()) candidateCamera else defaultCamera
    val compatibleLenses = remember(selectedCamera.id, candidateLenses, repository.lenses, repository.adapters) {
        if (candidateLenses.isNotEmpty()) {
            candidateLenses
        } else {
            repository.compatibleLensesFor(defaultCamera)
                .ifEmpty { listOf(CompatibleLens(repository.lenses.first())) }
        }
    }
    val selectedEntry = compatibleLenses.firstOrNull {
        it.lens.id == prefs.selectedLensId && it.adapter?.id == prefs.selectedAdapterId
    } ?: compatibleLenses.firstOrNull { it.lens.id == prefs.selectedLensId }
        ?: compatibleLenses.firstOrNull { it.lens.id == CatalogRepository.DEFAULT_LENS_ID }
        ?: compatibleLenses.first()

    val safeMinFocal = selectedEntry.lens.focalLengthMm.min.takeIf { it.isFinite() && it > 0.0 } ?: 18.0
    val safeMaxFocal = selectedEntry.lens.focalLengthMm.max.takeIf { it.isFinite() && it >= safeMinFocal } ?: safeMinFocal
    val safeMfd = selectedEntry.lens.minFocusDistanceM.takeIf { it.isFinite() && it > 0.01 } ?: 0.5

    var focalMm by remember(selectedEntry.lens.id, selectedEntry.adapter?.id) {
        mutableDoubleStateOf(safeMinFocal)
    }
    val safeFocalMm = focalMm.takeIf { it.isFinite() }?.coerceIn(safeMinFocal, safeMaxFocal) ?: safeMinFocal
    var aperture by remember(selectedEntry.lens.id, selectedEntry.adapter?.id) {
        val rawF = selectedEntry.lens.maxAperture.maxFNumberAt(safeMinFocal)
        mutableDoubleStateOf(rawF.takeIf { it.isFinite() && it >= 0.5 } ?: 4.0)
    }
    var focusDistanceM by remember(selectedEntry.lens.id) {
        mutableDoubleStateOf(3.0.coerceAtLeast(safeMfd))
    }

    val rawMinF = selectedEntry.lens.maxAperture.maxFNumberAt(safeFocalMm)
        .takeIf { it.isFinite() && it >= 0.5 } ?: 1.4
    val rawMaxF = (selectedEntry.lens.minAperture ?: 22.0)
        .takeIf { it.isFinite() && it >= 0.5 } ?: 22.0
    val loF = minOf(rawMinF, rawMaxF)
    val hiF = maxOf(rawMinF, rawMaxF)
    val safeAperture = (aperture.takeIf { it.isFinite() } ?: loF).coerceIn(loF, hiF)
    val safeFocusM = (focusDistanceM.takeIf { it.isFinite() } ?: safeMfd).coerceAtLeast(safeMfd)

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasCameraPermission = granted
        cameraReport = container.lensProber.probeBackLenses()
    }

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
        meterSubTab,
        meterUseLiveEv,
        hasCameraPermission,
        thermalBudget.pauseCamera,
        meterLens?.selectionKey(),
        isResumed,
    ) {
        val needsHeadless = isResumed &&
            selectedTab == 1 &&
            meterSubTab == 0 &&
            meterUseLiveEv &&
            hasCameraPermission &&
            !thermalBudget.pauseCamera &&
            meterLens != null
        if (needsHeadless) {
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

    val compactNav = LocalConfiguration.current.fontScale >= 1.35f
    val navItems = listOf(
        BottomNavDestination(OpticalIcons.Viewfinder, stringResource(R.string.nav_visor)),
        BottomNavDestination(
            OpticalIcons.LightAndSun,
            stringResource(if (compactNav) R.string.nav_meter_short else R.string.nav_meter),
        ),
        BottomNavDestination(
            OpticalIcons.CameraBag,
            stringResource(if (compactNav) R.string.nav_gear_short else R.string.nav_gear),
        ),
    )

    val isDarkTheme = when (prefs.themeMode) {
        AppThemeMode.DARK -> true
        AppThemeMode.LIGHT -> false
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val useLightBarChrome = !isDarkTheme && selectedTab != 0
    SideEffect {
        val barStyle = if (useLightBarChrome) {
            SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
        } else {
            SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        }
        activity.enableEdgeToEdge(
            statusBarStyle = barStyle,
            navigationBarStyle = barStyle,
        )
    }

    SceneCaptureTheme(darkTheme = isDarkTheme) {
        val currentLoadedPrefs = loadedPrefs
        if (currentLoadedPrefs == null) {
            Box(modifier = Modifier.fillMaxSize().background(OpticalPalette.CarbonBlack))
            return@SceneCaptureTheme
        }
        val showOnboarding = manualGuideOpen || !currentLoadedPrefs.onboardingCompleted

        Box(modifier = Modifier.fillMaxSize()) {
            Scaffold(
                containerColor = OpticalPalette.CarbonBlack,
                bottomBar = {
                    SceneCaptureBottomBar(
                        items = navItems,
                        selectedIndex = selectedTab,
                        onSelect = { selectedTab = it },
                    )
                },
            ) { innerPadding ->
                when (selectedTab) {
                    0 -> LiveFramingScreen(
                        repository = repository,
                        compatibleLenses = compatibleLenses,
                        camera = selectedCamera,
                        entry = selectedEntry,
                        focalMm = safeFocalMm,
                        aperture = safeAperture,
                        focusDistanceM = safeFocusM,
                        onFocalChange = { focalMm = it },
                        onApertureChange = { aperture = it },
                        onFocusDistanceChange = { focusDistanceM = it },
                        onCameraSelected = { cam ->
                            scope.launch { container.preferencesRepository.selectCamera(cam.id) }
                        },
                        onLensSelected = { ent ->
                            scope.launch { container.preferencesRepository.selectLens(ent.lens.id, ent.adapter?.id) }
                        },
                        onActivateKit = { camId, lensId, adapterId ->
                            scope.launch { container.preferencesRepository.setKitSelection(camId, lensId, adapterId) }
                        },
                        onCocCriterionChange = { c ->
                            scope.launch { container.preferencesRepository.setCocCriterion(c) }
                        },
                        onOpenSolarSchedule = {
                            meterSubTab = 1
                            selectedTab = 1
                        },
                        onOpenQuickGuide = { manualGuideOpen = true },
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
                        fallbackLiveEv100 = lastKnownLiveEv100,
                        cameraController = container.cameraController,
                        levelReading = levelReading,
                        thermalBudget = thermalBudget,
                        onResumeFromThermal = { container.thermalMonitor.forceResumeIfCooled() },
                        modifier = Modifier.padding(bottom = innerPadding.calculateBottomPadding()),
                    )

                    1 -> ExposureMeterScreen(
                        repository = repository,
                        catalogStore = container.catalogStore,
                        camera = selectedCamera,
                        entry = selectedEntry,
                        focalMm = safeFocalMm,
                        simulatedAperture = safeAperture,
                        spotMetering = prefs.spotMetering,
                        onSpotMeteringToggle = { e -> scope.launch { container.preferencesRepository.setSpotMetering(e) } },
                        useLiveEv = meterUseLiveEv,
                        onUseLiveEvChange = { meterUseLiveEv = it },
                        subTab = meterSubTab,
                        onSubTabChange = { meterSubTab = it },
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
                        fallbackLiveEv100 = lastKnownLiveEv100,
                        modifier = Modifier.padding(bottom = innerPadding.calculateBottomPadding()),
                    )

                    2 -> CatalogAndHardwareScreen(
                        repository = repository,
                        catalogStore = container.catalogStore,
                        activeCameraId = prefs.selectedCameraId,
                        activeLensId = prefs.selectedLensId,
                        themeMode = prefs.themeMode,
                        onThemeModeChange = { mode ->
                            scope.launch { container.preferencesRepository.setThemeMode(mode) }
                        },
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
                        modifier = Modifier.padding(bottom = innerPadding.calculateBottomPadding()),
                    )
                }
            }

            if (showOnboarding) {
                WelcomeOnboardingOverlay(
                    onFinish = {
                        manualGuideOpen = false
                        scope.launch { container.preferencesRepository.setOnboardingCompleted(true) }
                    },
                )
            }
        }
    }
}
