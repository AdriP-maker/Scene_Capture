package io.scenecapture.core.catalog

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Parche RFC 7396 de usuario sobre una entidad base del catálogo comunitario. */
data class UserEntityOverride(
    val id: String,
    val kind: String,
    val basedOn: String,
    val overrides: JsonObject,
)

/** Contenido decodificado de un archivo `.scbundle.json` (esquema v1). */
data class ParsedUserBundle(
    val schemaVersion: Int,
    val exportedAt: String,
    val appId: String,
    val appVersion: String,
    val overrides: List<UserEntityOverride>,
    val customCameras: List<CameraSpec>,
    val customLenses: List<LensSpec>,
    val customAdapters: List<AdapterSpec>,
    val customCalibrations: List<PhoneCalibrationSpec> = emptyList(),
    val kits: List<KitSpec>,
)

/**
 * Codificador/decodificador conforme a `catalog/schema/v1/user-bundle.schema.json`.
 */
object UserBundleCodec {
    private val json: Json = CatalogJson.instance

    fun decodeBundle(jsonText: String): ParsedUserBundle {
        val root = json.decodeFromString<JsonObject>(jsonText)
        val schemaVersion = root["schemaVersion"]?.jsonPrimitive?.int
            ?: error("Falta 'schemaVersion' en user-bundle")
        require(schemaVersion == 1) { "Versión de esquema no soportada: $schemaVersion (esperada 1)" }
        val kind = root["kind"]?.jsonPrimitive?.content
        require(kind == "user-bundle") { "Se esperaba kind='user-bundle', recibido '$kind'" }

        val exportedAt = root["exportedAt"]?.jsonPrimitive?.content ?: ""
        val appObj = root["app"]?.jsonObject
        val appId = appObj?.get("id")?.jsonPrimitive?.content ?: "io.scenecapture.app"
        val appVersion = appObj?.get("version")?.jsonPrimitive?.content ?: "0.1.0"

        val entities = root["entities"]?.jsonArray ?: JsonArray(emptyList())
        val overrides = mutableListOf<UserEntityOverride>()
        val cameras = mutableListOf<CameraSpec>()
        val lenses = mutableListOf<LensSpec>()
        val adapters = mutableListOf<AdapterSpec>()
        val calibrations = mutableListOf<PhoneCalibrationSpec>()
        val kits = mutableListOf<KitSpec>()

        for (element in entities) {
            val obj = element.jsonObject
            val id = obj["id"]?.jsonPrimitive?.content ?: error("Entidad sin 'id' en user-bundle")
            require(id.startsWith("user.")) { "Los IDs locales deben iniciar con 'user.' ($id)" }
            val entityKind = obj["kind"]?.jsonPrimitive?.content
                ?: error("Entidad '$id' sin 'kind'")

            if (obj.containsKey("basedOn") && obj.containsKey("overrides")) {
                overrides += UserEntityOverride(
                    id = id,
                    kind = entityKind,
                    basedOn = obj.getValue("basedOn").jsonPrimitive.content,
                    overrides = obj.getValue("overrides").jsonObject,
                )
            } else {
                val stripped = stripOrigin(obj)
                when (entityKind) {
                    "camera" -> cameras += json.decodeFromJsonElement<CameraSpec>(stripped)
                    "lens" -> lenses += json.decodeFromJsonElement<LensSpec>(stripped)
                    "adapter" -> adapters += json.decodeFromJsonElement<AdapterSpec>(stripped)
                    "phone-calibration" -> calibrations += json.decodeFromJsonElement<PhoneCalibrationSpec>(stripped)
                    "kit" -> kits += json.decodeFromJsonElement<KitSpec>(obj)
                    else -> error("kind no soportado en user-bundle: $entityKind")
                }
            }
        }

        return ParsedUserBundle(
            schemaVersion = schemaVersion,
            exportedAt = exportedAt,
            appId = appId,
            appVersion = appVersion,
            overrides = overrides,
            customCameras = cameras,
            customLenses = lenses,
            customAdapters = adapters,
            customCalibrations = calibrations,
            kits = kits,
        )
    }

    fun encodeBundle(
        appId: String,
        appVersion: String,
        exportedAt: String,
        overrides: List<UserEntityOverride> = emptyList(),
        customCameras: List<CameraSpec> = emptyList(),
        customLenses: List<LensSpec> = emptyList(),
        customAdapters: List<AdapterSpec> = emptyList(),
        customCalibrations: List<PhoneCalibrationSpec> = emptyList(),
        kits: List<KitSpec> = emptyList(),
    ): String {
        val entities = buildJsonArray {
            overrides.forEach { ov ->
                add(
                    buildJsonObject {
                        put("origin", JsonPrimitive("user"))
                        put("kind", JsonPrimitive(ov.kind))
                        put("id", JsonPrimitive(ov.id))
                        put("basedOn", JsonPrimitive(ov.basedOn))
                        put("overrides", ov.overrides)
                    }
                )
            }
            customCameras.forEach { cam -> add(withOriginUser(json.encodeToJsonElement(cam).jsonObject)) }
            customLenses.forEach { lens -> add(withOriginUser(json.encodeToJsonElement(lens).jsonObject)) }
            customAdapters.forEach { ad -> add(withOriginUser(json.encodeToJsonElement(ad).jsonObject)) }
            customCalibrations.forEach { cal -> add(withOriginUser(json.encodeToJsonElement(cal).jsonObject)) }
            kits.forEach { kit -> add(withOriginUser(json.encodeToJsonElement(kit).jsonObject)) }
        }

        val bundle = buildJsonObject {
            put("schemaVersion", JsonPrimitive(1))
            put("kind", JsonPrimitive("user-bundle"))
            put("exportedAt", JsonPrimitive(exportedAt))
            put(
                "app",
                buildJsonObject {
                    put("id", JsonPrimitive(appId))
                    put("version", JsonPrimitive(appVersion))
                },
            )
            put("entities", entities)
        }
        return Json { prettyPrint = true }.encodeToString(JsonObject.serializer(), bundle)
    }

    private fun stripOrigin(obj: JsonObject): JsonObject =
        JsonObject(obj.filterKeys { it != "origin" })

    private fun withOriginUser(obj: JsonObject): JsonObject = JsonObject(
        buildMap {
            put("origin", JsonPrimitive("user"))
            for ((k, v) in obj) {
                if (k != "schemaVersion") put(k, v)
            }
        }
    )
}
