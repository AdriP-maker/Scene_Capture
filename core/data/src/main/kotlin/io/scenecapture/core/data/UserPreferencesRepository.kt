package io.scenecapture.core.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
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
    }
}
