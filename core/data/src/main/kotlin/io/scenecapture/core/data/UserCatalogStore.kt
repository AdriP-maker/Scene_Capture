package io.scenecapture.core.data

import android.content.ContentValues
import android.content.Context
import io.scenecapture.core.catalog.AdapterSpec
import io.scenecapture.core.catalog.CameraSpec
import io.scenecapture.core.catalog.CatalogBundle
import io.scenecapture.core.catalog.CatalogJson
import io.scenecapture.core.catalog.CatalogRepository
import io.scenecapture.core.catalog.JsonMergePatch
import io.scenecapture.core.catalog.KitSpec
import io.scenecapture.core.catalog.LensSpec
import io.scenecapture.core.catalog.PhoneCalibrationSpec
import io.scenecapture.core.catalog.UserBundleCodec
import io.scenecapture.core.catalog.UserEntityOverride
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.encodeToJsonElement
import java.time.Instant

/** Resumen de una importación de `.scbundle.json`. */
data class ImportSummary(
    val overridesImported: Int,
    val camerasImported: Int,
    val lensesImported: Int,
    val adaptersImported: Int,
    val kitsImported: Int,
    val calibrationsImported: Int = 0,
) {
    val total: Int
        get() = overridesImported + camerasImported + lensesImported +
            adaptersImported + kitsImported + calibrationsImported
}

/**
 * Repositorio persistente offline que combina el catálogo comunitario (`assets/catalog-bundle.json`)
 * con perfiles locales (`user.*`), overrides RFC 7396 (`basedOn`) y kits del usuario.
 */
class UserCatalogStore(
    context: Context,
    private val baseBundle: CatalogBundle,
    databaseName: String = SceneCaptureSqliteHelper.DATABASE_NAME,
) {
    private val dbHelper = SceneCaptureSqliteHelper(context, databaseName)
    private val json = CatalogJson.instance

    private val _repository = MutableStateFlow(buildRepository())
    val repository: StateFlow<CatalogRepository> = _repository.asStateFlow()

    init {
        ensureDefaultKitSeeded()
        reload()
    }

    private fun ensureDefaultKitSeeded() {
        val db = dbHelper.readableDatabase
        val count = db.rawQuery("SELECT COUNT(*) FROM ${SceneCaptureSqliteHelper.TABLE_USER_KITS}", null)
            .use { c -> if (c.moveToFirst()) c.getInt(0) else 0 }
        if (count == 0) {
            val defaultKit = KitSpec(
                origin = "user",
                kind = "kit",
                id = DEFAULT_KIT_ID,
                name = "Kit Canon EOS R100",
                camera = CatalogRepository.DEFAULT_CAMERA_ID,
                lenses = listOf(
                    CatalogRepository.DEFAULT_LENS_ID,
                    "canon.rf-50mm-f1.8-stm",
                ),
                adapters = listOf("canon.ef-eos-r"),
            )
            writeKit(defaultKit)
        }
    }

    fun reload() {
        _repository.value = buildRepository()
    }

    fun close() {
        dbHelper.close()
    }

    private fun buildRepository(): CatalogRepository {
        val baseRepo = CatalogRepository(baseBundle)
        val db = dbHelper.readableDatabase

        val customCameras = mutableListOf<CameraSpec>()
        val customLenses = mutableListOf<LensSpec>()
        val customAdapters = mutableListOf<AdapterSpec>()
        val customCalibrations = mutableListOf<PhoneCalibrationSpec>()

        db.rawQuery(
            "SELECT id, kind, based_on, payload_json FROM ${SceneCaptureSqliteHelper.TABLE_USER_ENTITIES} ORDER BY id",
            null,
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val id = cursor.getString(0)
                val kind = cursor.getString(1)
                val basedOn = cursor.getString(2)
                val payload = cursor.getString(3)
                try {
                    if (basedOn != null) {
                        val patch = json.decodeFromString<JsonObject>(payload)
                        when (kind) {
                            "camera" -> customCameras += baseRepo.applyCameraOverride(basedOn, id, patch, json)
                            "lens" -> {
                                val base = baseRepo.findLens(basedOn) ?: continue
                                val merged = JsonMergePatch.apply(json.encodeToJsonElement(base), patch) as JsonObject
                                customLenses += json.decodeFromJsonElement<LensSpec>(
                                    JsonObject(merged.toMutableMap().apply { put("id", JsonPrimitive(id)) })
                                )
                            }
                            "adapter" -> {
                                val base = baseRepo.findAdapter(basedOn) ?: continue
                                val merged = JsonMergePatch.apply(json.encodeToJsonElement(base), patch) as JsonObject
                                customAdapters += json.decodeFromJsonElement<AdapterSpec>(
                                    JsonObject(merged.toMutableMap().apply { put("id", JsonPrimitive(id)) })
                                )
                            }
                        }
                    } else {
                        when (kind) {
                            "camera" -> customCameras += json.decodeFromString<CameraSpec>(payload)
                            "lens" -> customLenses += json.decodeFromString<LensSpec>(payload)
                            "adapter" -> customAdapters += json.decodeFromString<AdapterSpec>(payload)
                            "phone-calibration" -> customCalibrations += json.decodeFromString<PhoneCalibrationSpec>(payload)
                        }
                    }
                } catch (_: Exception) {
                    // Ignora registros corruptos sin tumbar la app.
                }
            }
        }

        val kits = mutableListOf<KitSpec>()
        db.rawQuery(
            "SELECT payload_json FROM ${SceneCaptureSqliteHelper.TABLE_USER_KITS} ORDER BY name",
            null,
        ).use { cursor ->
            while (cursor.moveToNext()) {
                try {
                    kits += json.decodeFromString<KitSpec>(cursor.getString(0))
                } catch (_: Exception) {
                    // Ignora kit corrupto.
                }
            }
        }

        return CatalogRepository(
            bundle = baseBundle,
            userCameras = customCameras,
            userLenses = customLenses,
            userAdapters = customAdapters,
            userCalibrations = customCalibrations,
            kits = kits,
        )
    }

    fun saveCustomCamera(camera: CameraSpec) {
        val safe = ensureUserPrefix(camera.id)
        val normalized = camera.copy(id = safe)
        writeEntity(
            id = normalized.id,
            kind = "camera",
            brand = normalized.brand,
            model = normalized.model,
            basedOn = null,
            payloadJson = json.encodeToString(normalized),
        )
        reload()
    }

    fun saveCameraOverride(id: String, basedOn: String, overrides: JsonObject) {
        val safe = ensureUserPrefix(id)
        val modelLabel = (overrides["model"] as? JsonPrimitive)?.content ?: basedOn
        writeEntity(
            id = safe,
            kind = "camera",
            brand = "user",
            model = modelLabel,
            basedOn = basedOn,
            payloadJson = json.encodeToString(overrides),
        )
        reload()
    }

    fun saveCustomLens(lens: LensSpec) {
        val safe = ensureUserPrefix(lens.id)
        val normalized = lens.copy(id = safe)
        writeEntity(
            id = normalized.id,
            kind = "lens",
            brand = normalized.brand,
            model = normalized.model,
            basedOn = null,
            payloadJson = json.encodeToString(normalized),
        )
        reload()
    }

    fun saveCustomAdapter(adapter: AdapterSpec) {
        val safe = ensureUserPrefix(adapter.id)
        val normalized = adapter.copy(id = safe)
        writeEntity(
            id = normalized.id,
            kind = "adapter",
            brand = normalized.brand,
            model = normalized.model,
            basedOn = null,
            payloadJson = json.encodeToString(normalized),
        )
        reload()
    }

    fun savePhoneCalibration(calibration: PhoneCalibrationSpec) {
        val safe = ensureUserPrefix(calibration.id)
        val normalized = calibration.copy(id = safe)
        writeEntity(
            id = normalized.id,
            kind = "phone-calibration",
            brand = normalized.device.manufacturer,
            model = normalized.device.model,
            basedOn = null,
            payloadJson = json.encodeToString(normalized),
        )
        reload()
    }

    fun saveKit(kit: KitSpec) {
        val safe = ensureUserPrefix(kit.id)
        writeKit(kit.copy(id = safe))
        reload()
    }

    fun deleteEntity(id: String) {
        if (!id.startsWith("user.")) return
        dbHelper.writableDatabase.delete(
            SceneCaptureSqliteHelper.TABLE_USER_ENTITIES,
            "id = ?",
            arrayOf(id),
        )
        reload()
    }

    fun deleteKit(id: String) {
        if (!id.startsWith("user.")) return
        dbHelper.writableDatabase.delete(
            SceneCaptureSqliteHelper.TABLE_USER_KITS,
            "id = ?",
            arrayOf(id),
        )
        reload()
    }

    fun exportScBundleJson(appId: String, appVersion: String): String {
        val db = dbHelper.readableDatabase
        val overrides = mutableListOf<UserEntityOverride>()
        val cameras = mutableListOf<CameraSpec>()
        val lenses = mutableListOf<LensSpec>()
        val adapters = mutableListOf<AdapterSpec>()
        val calibrations = mutableListOf<PhoneCalibrationSpec>()

        db.rawQuery(
            "SELECT id, kind, based_on, payload_json FROM ${SceneCaptureSqliteHelper.TABLE_USER_ENTITIES} ORDER BY id",
            null,
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val id = cursor.getString(0)
                val kind = cursor.getString(1)
                val basedOn = cursor.getString(2)
                val payload = cursor.getString(3)
                if (basedOn != null) {
                    overrides += UserEntityOverride(
                        id = id,
                        kind = kind,
                        basedOn = basedOn,
                        overrides = json.decodeFromString(payload),
                    )
                } else {
                    when (kind) {
                        "camera" -> cameras += json.decodeFromString<CameraSpec>(payload)
                        "lens" -> lenses += json.decodeFromString<LensSpec>(payload)
                        "adapter" -> adapters += json.decodeFromString<AdapterSpec>(payload)
                        "phone-calibration" -> calibrations += json.decodeFromString<PhoneCalibrationSpec>(payload)
                    }
                }
            }
        }

        val kits = _repository.value.kits
        return UserBundleCodec.encodeBundle(
            appId = appId,
            appVersion = appVersion,
            exportedAt = Instant.now().toString(),
            overrides = overrides,
            customCameras = cameras,
            customLenses = lenses,
            customAdapters = adapters,
            customCalibrations = calibrations,
            kits = kits,
        )
    }

    fun importScBundleJson(jsonText: String): ImportSummary {
        val parsed = UserBundleCodec.decodeBundle(jsonText)
        val db = dbHelper.writableDatabase
        db.beginTransaction()
        try {
            parsed.overrides.forEach { ov ->
                val modelLabel = (ov.overrides["model"] as? JsonPrimitive)?.content ?: ov.basedOn
                writeEntityOnDb(
                    db = db,
                    id = ov.id,
                    kind = ov.kind,
                    brand = "user",
                    model = modelLabel,
                    basedOn = ov.basedOn,
                    payloadJson = json.encodeToString(ov.overrides),
                )
            }
            parsed.customCameras.forEach { cam ->
                writeEntityOnDb(db, cam.id, "camera", cam.brand, cam.model, null, json.encodeToString(cam))
            }
            parsed.customLenses.forEach { lens ->
                writeEntityOnDb(db, lens.id, "lens", lens.brand, lens.model, null, json.encodeToString(lens))
            }
            parsed.customAdapters.forEach { ad ->
                writeEntityOnDb(db, ad.id, "adapter", ad.brand, ad.model, null, json.encodeToString(ad))
            }
            parsed.customCalibrations.forEach { cal ->
                writeEntityOnDb(
                    db,
                    cal.id,
                    "phone-calibration",
                    cal.device.manufacturer,
                    cal.device.model,
                    null,
                    json.encodeToString(cal),
                )
            }
            parsed.kits.forEach { kit ->
                writeKitOnDb(db, kit)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        reload()
        return ImportSummary(
            overridesImported = parsed.overrides.size,
            camerasImported = parsed.customCameras.size,
            lensesImported = parsed.customLenses.size,
            adaptersImported = parsed.customAdapters.size,
            kitsImported = parsed.kits.size,
            calibrationsImported = parsed.customCalibrations.size,
        )
    }

    private fun writeEntity(
        id: String,
        kind: String,
        brand: String,
        model: String,
        basedOn: String?,
        payloadJson: String,
    ) = writeEntityOnDb(dbHelper.writableDatabase, id, kind, brand, model, basedOn, payloadJson)

    private fun writeEntityOnDb(
        db: android.database.sqlite.SQLiteDatabase,
        id: String,
        kind: String,
        brand: String,
        model: String,
        basedOn: String?,
        payloadJson: String,
    ) {
        val values = ContentValues().apply {
            put("id", id)
            put("kind", kind)
            put("brand", brand)
            put("model", model)
            put("based_on", basedOn)
            put("schema_version", 1)
            put("payload_json", payloadJson)
            put("updated_at", System.currentTimeMillis())
        }
        db.insertWithOnConflict(
            SceneCaptureSqliteHelper.TABLE_USER_ENTITIES,
            null,
            values,
            android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE,
        )
    }

    private fun writeKit(kit: KitSpec) = writeKitOnDb(dbHelper.writableDatabase, kit)

    private fun writeKitOnDb(db: android.database.sqlite.SQLiteDatabase, kit: KitSpec) {
        val values = ContentValues().apply {
            put("id", kit.id)
            put("name", kit.name)
            put("camera_id", kit.camera)
            put("payload_json", json.encodeToString(kit))
            put("updated_at", System.currentTimeMillis())
        }
        db.insertWithOnConflict(
            SceneCaptureSqliteHelper.TABLE_USER_KITS,
            null,
            values,
            android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE,
        )
    }

    private fun ensureUserPrefix(rawId: String): String {
        val cleaned = rawId.trim().lowercase()
            .replace(Regex("[^a-z0-9.\\-]"), "-")
            .replace(Regex("-+"), "-")
            .trim('-', '.')
        val bare = cleaned.removePrefix("user.").trim('-', '.')
        val slug = if (bare.isBlank() || bare in RESERVED_BARE_IDS) {
            "custom-${System.currentTimeMillis()}"
        } else {
            bare
        }
        return "user.$slug"
    }

    companion object {
        const val DEFAULT_KIT_ID = "user.kit-eos-r100"
        private val RESERVED_BARE_IDS = setOf("kit", "cal", "cam", "lens", "adapter")

        /**
         * Genera un identificador local seguro (`user.<prefix>-<slug>`) que nunca colisiona
         * cuando el nombre está vacío, solo tiene símbolos o usa alfabetos no ASCII (ej. árabe).
         */
        fun safeUserId(prefix: String, rawName: String): String {
            val cleanPrefix = prefix.trim().lowercase()
                .replace(Regex("[^a-z0-9]+"), "")
                .ifBlank { "custom" }
            val asciiSlug = rawName.trim().lowercase()
                .replace(Regex("[^a-z0-9]+"), "-")
                .trim('-')
            val suffix = asciiSlug.ifBlank { System.currentTimeMillis().toString() }
            return "user.$cleanPrefix-$suffix"
        }
    }
}
