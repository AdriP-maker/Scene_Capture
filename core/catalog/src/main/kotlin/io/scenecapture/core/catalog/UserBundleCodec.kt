package io.scenecapture.core.catalog

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.doubleOrNull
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
    /** Límite máximo de un respaldo `.scbundle.json` (2 MiB) para evitar ANR/OOM. */
    const val MAX_BUNDLE_BYTES: Int = 2 * 1024 * 1024

    private val json: Json = CatalogJson.instance

    fun decodeBundle(jsonText: String): ParsedUserBundle {
        require(jsonText.toByteArray(Charsets.UTF_8).size <= MAX_BUNDLE_BYTES) {
            "El archivo de respaldo excede el límite permitido (2 MB)"
        }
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
                val ov = UserEntityOverride(
                    id = id,
                    kind = entityKind,
                    basedOn = obj.getValue("basedOn").jsonPrimitive.content,
                    overrides = obj.getValue("overrides").jsonObject,
                )
                validateOverride(ov)
                overrides += ov
            } else {
                val stripped = stripOrigin(obj)
                when (entityKind) {
                    "camera" -> {
                        val cam = json.decodeFromJsonElement<CameraSpec>(stripped)
                        validateCamera(cam)
                        cameras += cam
                    }
                    "lens" -> {
                        val lens = json.decodeFromJsonElement<LensSpec>(stripped)
                        validateLens(lens)
                        lenses += lens
                    }
                    "adapter" -> {
                        val adapter = json.decodeFromJsonElement<AdapterSpec>(stripped)
                        validateAdapter(adapter)
                        adapters += adapter
                    }
                    "phone-calibration" -> {
                        val cal = json.decodeFromJsonElement<PhoneCalibrationSpec>(stripped)
                        validateCalibration(cal)
                        calibrations += cal
                    }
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

    private fun validateOverride(ov: UserEntityOverride) {
        if (ov.kind == "camera") {
            val sensorObj = ov.overrides["sensor"] as? JsonObject ?: return
            val cocEl = sensorObj["cocMmOverride"] ?: return
            if (cocEl is JsonNull) return
            val coc = (cocEl as? JsonPrimitive)?.doubleOrNull
            require(coc != null && coc.isFinite() && coc in 0.001..1.0) {
                "cocMmOverride inválido en '${ov.id}' (rango 0.001..1.0 mm)"
            }
        }
    }

    private fun validateCamera(cam: CameraSpec) {
        require(cam.sensor.widthMm.isFinite() && cam.sensor.widthMm in 1.0..200.0) {
            "Ancho de sensor inválido en '${cam.id}': ${cam.sensor.widthMm}"
        }
        require(cam.sensor.heightMm.isFinite() && cam.sensor.heightMm in 1.0..200.0) {
            "Alto de sensor inválido en '${cam.id}': ${cam.sensor.heightMm}"
        }
        val coc = cam.sensor.cocMmOverride
        require(coc == null || (coc.isFinite() && coc in 0.001..1.0)) {
            "cocMmOverride inválido en '${cam.id}': $coc"
        }
    }

    private fun validateLens(lens: LensSpec) {
        val fMin = lens.focalLengthMm.min
        val fMax = lens.focalLengthMm.max
        require(fMin.isFinite() && fMin in 1.0..2000.0) {
            "Focal mínima inválida en '${lens.id}': $fMin"
        }
        require(fMax.isFinite() && fMax in fMin..2000.0) {
            "Focal máxima inválida en '${lens.id}': $fMax (debe ser >= $fMin)"
        }
        val minAp = lens.minAperture
        require(minAp == null || (minAp.isFinite() && minAp in 1.0..128.0)) {
            "Apertura mínima inválida en '${lens.id}': $minAp"
        }
        val apLimit = minAp ?: 128.0
        val maxFAtMin = lens.maxAperture.maxFNumberAt(fMin)
        val maxFAtMax = lens.maxAperture.maxFNumberAt(fMax)
        require(maxFAtMin.isFinite() && maxFAtMin in 0.5..apLimit) {
            "Apertura máxima inválida en '${lens.id}': f/$maxFAtMin (máx permitido f/$apLimit)"
        }
        require(maxFAtMax.isFinite() && maxFAtMax in 0.5..apLimit) {
            "Apertura máxima (tele) inválida en '${lens.id}': f/$maxFAtMax (máx permitido f/$apLimit)"
        }
        require(lens.minFocusDistanceM.isFinite() && lens.minFocusDistanceM in 0.01..100.0) {
            "MFD inválido en '${lens.id}': ${lens.minFocusDistanceM}"
        }
        require(lens.anamorphicSqueeze.isFinite() && lens.anamorphicSqueeze in 0.5..3.0) {
            "Factor anamórfico inválido en '${lens.id}': ${lens.anamorphicSqueeze}"
        }
    }

    private fun validateAdapter(adapter: AdapterSpec) {
        require(adapter.opticalFactor.isFinite() && adapter.opticalFactor in 0.25..4.0) {
            "Factor óptico inválido en '${adapter.id}': ${adapter.opticalFactor}"
        }
    }

    private fun validateCalibration(cal: PhoneCalibrationSpec) {
        require(cal.meter.slope.isFinite() && cal.meter.slope in 0.2..5.0) {
            "Pendiente de calibración inválida en '${cal.id}': ${cal.meter.slope}"
        }
        require(cal.meter.interceptEv.isFinite() && cal.meter.interceptEv in -20.0..20.0) {
            "Intercepto EV inválido en '${cal.id}': ${cal.meter.interceptEv}"
        }
        require(cal.lensSignature.focalMm.isFinite() && cal.lensSignature.focalMm > 0.0) {
            "Focal de firma inválida en '${cal.id}'"
        }
        require(cal.lensSignature.sensorWidthMm.isFinite() && cal.lensSignature.sensorWidthMm > 0.0) {
            "Ancho de sensor de firma inválido en '${cal.id}'"
        }
        require(cal.lensSignature.sensorHeightMm.isFinite() && cal.lensSignature.sensorHeightMm > 0.0) {
            "Alto de sensor de firma inválido en '${cal.id}'"
        }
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
