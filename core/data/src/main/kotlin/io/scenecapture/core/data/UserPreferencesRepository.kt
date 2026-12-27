package io.scenecapture.core.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import io.scenecapture.core.catalog.CatalogRepository
import io.scenecapture.core.optics.CocCriterion
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.sceneCapturePrefs: DataStore<Preferences> by preferencesDataStore(name = "scene_capture_prefs")

enum class CompositionGuide {
    NONE,
    RULE_OF_THIRDS,
    GOLDEN_RATIO,
    DIAGONALS,
    CENTER_CROSS,
}

enum class AspectMask(val ratio: Double?) {
    SENSOR_NATIVE(null),
    CINE_239(2.39),
    CINE_185(1.85),
    VIDEO_16_9(16.0 / 9.0),
    PORTRAIT_4_5(4.0 / 5.0),
}

enum class SimulatedFrameOrientation {
    LANDSCAPE,
    PORTRAIT,
    FOLLOW_DEVICE,
}

enum class ViewfinderOverlayMode {
    OFF,
    FOCUS_PEAKING,
    ZEBRAS,
    FALSE_COLOR,
    BOKEH_PREVIEW,
}

enum class AppThemeMode {
    SYSTEM,
    DARK,
    LIGHT,
}

data class UserPreferences(
    val selectedCameraId: String = CatalogRepository.DEFAULT_CAMERA_ID,
    val selectedLensId: String = CatalogRepository.DEFAULT_LENS_ID,
    val selectedAdapterId: String? = null,
    val cocCriterion: CocCriterion = CocCriterion.STANDARD,
    val compositionGuide: CompositionGuide = CompositionGuide.RULE_OF_THIRDS,
    val aspectMask: AspectMask = AspectMask.SENSOR_NATIVE,
    val frameOrientation: SimulatedFrameOrientation = SimulatedFrameOrientation.LANDSCAPE,
    val showSafeZones: Boolean = false,
    val spotMetering: Boolean = false,
    val pinnedPhysicalLensKey: String? = null,
    val meterCalibratedMode: Boolean = false,
    val evCompensation: Double = 0.0,
    val selectedCalibrationId: String? = null,
    val observerLatDeg: Double = 8.9824,
    val observerLonDeg: Double = -79.5199,
    val observerLocationLabel: String = "Ciudad de Panamá",
    val overlayMode: ViewfinderOverlayMode = ViewfinderOverlayMode.OFF,
    val sceneAssistEnabled: Boolean = false,
    val onboardingCompleted: Boolean = false,
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
)

/** Preferencias persistentes de campo gestionadas con Jetpack DataStore. */
class UserPreferencesRepository(
    private val dataStore: DataStore<Preferences>,
) {
    constructor(context: Context) : this(context.applicationContext.sceneCapturePrefs)

    val preferences: Flow<UserPreferences> = dataStore.data.map { p ->
        UserPreferences(
            selectedCameraId = p[KEY_CAMERA_ID] ?: CatalogRepository.DEFAULT_CAMERA_ID,
            selectedLensId = p[KEY_LENS_ID] ?: CatalogRepository.DEFAULT_LENS_ID,
            selectedAdapterId = p[KEY_ADAPTER_ID]?.takeIf { it.isNotBlank() },
            cocCriterion = runCatching {
                CocCriterion.valueOf(p[KEY_COC] ?: CocCriterion.STANDARD.name)
            }.getOrDefault(CocCriterion.STANDARD),
            compositionGuide = runCatching {
                CompositionGuide.valueOf(p[KEY_GUIDE] ?: CompositionGuide.RULE_OF_THIRDS.name)
            }.getOrDefault(CompositionGuide.RULE_OF_THIRDS),
            aspectMask = runCatching {
                AspectMask.valueOf(p[KEY_ASPECT] ?: AspectMask.SENSOR_NATIVE.name)
            }.getOrDefault(AspectMask.SENSOR_NATIVE),
            frameOrientation = runCatching {
                SimulatedFrameOrientation.valueOf(
                    p[KEY_FRAME_ORIENTATION] ?: SimulatedFrameOrientation.LANDSCAPE.name
                )
            }.getOrDefault(SimulatedFrameOrientation.LANDSCAPE),
            showSafeZones = p[KEY_SAFE_ZONES] ?: false,
            spotMetering = p[KEY_SPOT_METERING] ?: false,
            pinnedPhysicalLensKey = p[KEY_PINNED_LENS]?.takeIf { it.isNotBlank() },
            meterCalibratedMode = p[KEY_METER_CALIBRATED] ?: false,
            evCompensation = p[KEY_EV_COMP] ?: 0.0,
            selectedCalibrationId = p[KEY_SELECTED_CAL_ID]?.takeIf { it.isNotBlank() },
            observerLatDeg = p[KEY_OBSERVER_LAT] ?: 8.9824,
            observerLonDeg = p[KEY_OBSERVER_LON] ?: -79.5199,
            observerLocationLabel = p[KEY_OBSERVER_LABEL] ?: "Ciudad de Panamá",
            overlayMode = runCatching {
                ViewfinderOverlayMode.valueOf(p[KEY_OVERLAY_MODE] ?: ViewfinderOverlayMode.OFF.name)
            }.getOrDefault(ViewfinderOverlayMode.OFF),
            sceneAssistEnabled = p[KEY_SCENE_ASSIST] ?: false,
            onboardingCompleted = p[KEY_ONBOARDING_DONE] ?: false,
            themeMode = runCatching {
                AppThemeMode.valueOf(p[KEY_THEME_MODE] ?: AppThemeMode.SYSTEM.name)
            }.getOrDefault(AppThemeMode.SYSTEM),
        )
    }

    suspend fun selectCamera(cameraId: String) {
        dataStore.edit { it[KEY_CAMERA_ID] = cameraId }
    }

    suspend fun selectLens(lensId: String, adapterId: String?) {
        dataStore.edit {
            it[KEY_LENS_ID] = lensId
            if (adapterId != null) it[KEY_ADAPTER_ID] = adapterId else it.remove(KEY_ADAPTER_ID)
        }
    }

    suspend fun setKitSelection(cameraId: String, lensId: String, adapterId: String?) {
        dataStore.edit {
            it[KEY_CAMERA_ID] = cameraId
            it[KEY_LENS_ID] = lensId
            if (adapterId != null) it[KEY_ADAPTER_ID] = adapterId else it.remove(KEY_ADAPTER_ID)
        }
    }

    suspend fun setCocCriterion(criterion: CocCriterion) {
        dataStore.edit { it[KEY_COC] = criterion.name }
    }

    suspend fun setCompositionGuide(guide: CompositionGuide) {
        dataStore.edit { it[KEY_GUIDE] = guide.name }
    }

    suspend fun setAspectMask(mask: AspectMask) {
        dataStore.edit { it[KEY_ASPECT] = mask.name }
    }

    suspend fun setFrameOrientation(orientation: SimulatedFrameOrientation) {
        dataStore.edit { it[KEY_FRAME_ORIENTATION] = orientation.name }
    }

    suspend fun setShowSafeZones(enabled: Boolean) {
        dataStore.edit { it[KEY_SAFE_ZONES] = enabled }
    }

    suspend fun setSpotMetering(enabled: Boolean) {
        dataStore.edit { it[KEY_SPOT_METERING] = enabled }
    }

    suspend fun setPinnedPhysicalLensKey(key: String?) {
        dataStore.edit {
            if (key != null) it[KEY_PINNED_LENS] = key else it.remove(KEY_PINNED_LENS)
        }
    }

    suspend fun setMeterCalibratedMode(enabled: Boolean) {
        dataStore.edit { it[KEY_METER_CALIBRATED] = enabled }
    }

    suspend fun setEvCompensation(ev: Double) {
        dataStore.edit { it[KEY_EV_COMP] = ev }
    }

    suspend fun setSelectedCalibrationId(id: String?) {
        dataStore.edit {
            if (id != null) it[KEY_SELECTED_CAL_ID] = id else it.remove(KEY_SELECTED_CAL_ID)
        }
    }

    suspend fun setObserverLocation(latDeg: Double, lonDeg: Double, label: String) {
        dataStore.edit {
            it[KEY_OBSERVER_LAT] = latDeg
            it[KEY_OBSERVER_LON] = lonDeg
            it[KEY_OBSERVER_LABEL] = label
        }
    }

    suspend fun setOverlayMode(mode: ViewfinderOverlayMode) {
        dataStore.edit { it[KEY_OVERLAY_MODE] = mode.name }
    }

    suspend fun setSceneAssistEnabled(enabled: Boolean) {
        dataStore.edit { it[KEY_SCENE_ASSIST] = enabled }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        dataStore.edit { it[KEY_ONBOARDING_DONE] = completed }
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        dataStore.edit { it[KEY_THEME_MODE] = mode.name }
    }

    private companion object {
        val KEY_CAMERA_ID = stringPreferencesKey("selected_camera_id")
        val KEY_LENS_ID = stringPreferencesKey("selected_lens_id")
        val KEY_ADAPTER_ID = stringPreferencesKey("selected_adapter_id")
        val KEY_COC = stringPreferencesKey("coc_criterion")
        val KEY_GUIDE = stringPreferencesKey("composition_guide")
        val KEY_ASPECT = stringPreferencesKey("aspect_mask")
        val KEY_FRAME_ORIENTATION = stringPreferencesKey("frame_orientation")
        val KEY_SAFE_ZONES = booleanPreferencesKey("show_safe_zones")
        val KEY_SPOT_METERING = booleanPreferencesKey("spot_metering")
        val KEY_PINNED_LENS = stringPreferencesKey("pinned_physical_lens_key")
        val KEY_METER_CALIBRATED = booleanPreferencesKey("meter_calibrated_mode")
        val KEY_EV_COMP = doublePreferencesKey("ev_compensation")
        val KEY_SELECTED_CAL_ID = stringPreferencesKey("selected_calibration_id")
        val KEY_OBSERVER_LAT = doublePreferencesKey("observer_lat_deg")
        val KEY_OBSERVER_LON = doublePreferencesKey("observer_lon_deg")
        val KEY_OBSERVER_LABEL = stringPreferencesKey("observer_location_label")
        val KEY_OVERLAY_MODE = stringPreferencesKey("viewfinder_overlay_mode")
        val KEY_SCENE_ASSIST = booleanPreferencesKey("scene_assist_enabled")
        val KEY_ONBOARDING_DONE = booleanPreferencesKey("onboarding_completed")
        val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
    }
}
