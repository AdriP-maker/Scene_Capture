package io.scenecapture.core.catalog

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonPrimitive

/** Lente compatible con un cuerpo dado, ya sea de montura nativa o mediante un adaptador. */
data class CompatibleLens(
    val lens: LensSpec,
    val adapter: AdapterSpec? = null,
    /** Verdadero si el lente cubre un formato menor que el sensor (ej. APS-C sobre Full Frame). */
    val requiresCropMode: Boolean = false,
) {
    val effectiveOpticalFactor: Double get() = adapter?.opticalFactor ?: 1.0
    val isAdapted: Boolean get() = adapter != null
}

object CatalogJson {
    val instance: Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = false
    }
}

class CatalogRepository(
    val bundle: CatalogBundle,
    userCameras: List<CameraSpec> = emptyList(),
    userLenses: List<LensSpec> = emptyList(),
    userAdapters: List<AdapterSpec> = emptyList(),
    userCalibrations: List<PhoneCalibrationSpec> = emptyList(),
    val kits: List<KitSpec> = emptyList(),
) {
    private val mountMap = bundle.mounts.associateBy { it.id }
    val cameras: List<CameraSpec> = (bundle.cameras + userCameras).sortedWith(compareBy({ it.brand }, { it.model }))
    val lenses: List<LensSpec> = (bundle.lenses + userLenses).sortedWith(compareBy({ it.brand }, { it.model }))
    val adapters: List<AdapterSpec> = (bundle.adapters + userAdapters).sortedWith(compareBy({ it.brand }, { it.model }))
    val phoneCalibrations: List<PhoneCalibrationSpec> =
        (bundle.phoneCalibrations + userCalibrations).sortedBy { it.id }
    val cameraExposureProfiles: List<CameraExposureProfileSpec> = bundle.cameraExposureProfiles

    fun findMount(id: String): MountSpec? = mountMap[id]
    fun findCamera(id: String): CameraSpec? = cameras.firstOrNull { it.id == id }
    fun findLens(id: String): LensSpec? = lenses.firstOrNull { it.id == id }
    fun findAdapter(id: String): AdapterSpec? = adapters.firstOrNull { it.id == id }
    fun findCalibration(id: String): PhoneCalibrationSpec? = phoneCalibrations.firstOrNull { it.id == id }

    /**
     * Busca el perfil de calibración más específico para el dispositivo y sensor físico actual.
     * Ignora los perfiles marcados como `verification = "example"` salvo selección explícita.
     */
    fun findMatchingCalibration(
        manufacturer: String,
        model: String,
        focalMm: Double,
        sensorWidthMm: Double,
        sensorHeightMm: Double,
        preferredId: String? = null,
    ): PhoneCalibrationSpec? {
        if (preferredId != null) {
            findCalibration(preferredId)?.let { return it }
        }
        val candidates = phoneCalibrations.filter {
            it.id.startsWith("user.") || it.meta.verification != "example"
        }
        fun withinTol(actual: Double, expected: Double, tol: Double): Boolean {
            if (expected <= 0.0) return false
            return kotlin.math.abs(actual - expected) / expected <= tol
        }
        val matching = candidates.filter { cal ->
            val modelMatch = cal.device.model.equals(model, ignoreCase = true)
            val mfgMatch = cal.device.manufacturer.equals(manufacturer, ignoreCase = true)
            val sig = cal.lensSignature
            modelMatch && mfgMatch &&
                withinTol(focalMm, sig.focalMm, sig.tolerance) &&
                withinTol(sensorWidthMm, sig.sensorWidthMm, sig.tolerance) &&
                withinTol(sensorHeightMm, sig.sensorHeightMm, sig.tolerance)
        }
        return matching.firstOrNull { it.id.startsWith("user.") } ?: matching.firstOrNull()
    }

    /** Devuelve el offset EV por ISO real del cuerpo simulado, si existe en el catálogo. */
    fun isoOffsetEvFor(cameraId: String, iso: Int): Double {
        val profile = cameraExposureProfiles.firstOrNull { it.cameraId == cameraId } ?: return 0.0
        val entries = profile.isoOffsetsEv.sortedBy { it.iso }
        if (entries.isEmpty()) return 0.0
        entries.firstOrNull { it.iso == iso }?.let { return it.offsetEv }
        if (iso <= entries.first().iso) return entries.first().offsetEv
        if (iso >= entries.last().iso) return entries.last().offsetEv
        for (i in 0 until entries.lastIndex) {
            val a = entries[i]
            val b = entries[i + 1]
            if (iso in a.iso..b.iso) {
                val t = (kotlin.math.ln(iso.toDouble()) - kotlin.math.ln(a.iso.toDouble())) /
                    (kotlin.math.ln(b.iso.toDouble()) - kotlin.math.ln(a.iso.toDouble()))
                return a.offsetEv + t * (b.offsetEv - a.offsetEv)
            }
        }
        return 0.0
    }

    /**
     * Devuelve los lentes compatibles con `camera`:
     * - Montura nativa (`camera.mount in lens.mounts`)
     * - Montura adaptada vía algún `AdapterSpec` (`adapter.bodyMount == camera.mount && adapter.lensMount in lens.mounts`)
     */
    fun compatibleLensesFor(camera: CameraSpec): List<CompatibleLens> {
        val result = mutableListOf<CompatibleLens>()
        val bodyFormatRank = formatRank(camera.sensor.format)
        for (lens in lenses) {
            val lensRank = formatRank(lens.coverage)
            val needsCrop = lensRank < bodyFormatRank
            if (camera.mount in lens.mounts) {
                result += CompatibleLens(lens = lens, adapter = null, requiresCropMode = needsCrop)
            } else {
                val matchingAdapters = adapters.filter {
                    it.bodyMount == camera.mount && it.lensMount in lens.mounts
                }
                for (adapter in matchingAdapters) {
                    result += CompatibleLens(
                        lens = lens,
                        adapter = adapter,
                        requiresCropMode = needsCrop && adapter.type != "focal-reducer",
                    )
                }
            }
        }
        return result.sortedWith(compareBy({ it.isAdapted }, { it.lens.brand }, { it.lens.model }))
    }

    /** Aplica un patch RFC 7396 `overrides` sobre una cámara base del catálogo. */
    fun applyCameraOverride(
        basedOnId: String,
        newUserId: String,
        overrides: JsonObject,
        json: Json = CatalogJson.instance,
    ): CameraSpec {
        val base = findCamera(basedOnId) ?: error("Cámara base no encontrada: $basedOnId")
        val baseElement = json.encodeToJsonElement(base)
        val merged = JsonMergePatch.apply(baseElement, overrides) as JsonObject
        val withId = JsonObject(merged.toMutableMap().apply {
            put("id", kotlinx.serialization.json.JsonPrimitive(newUserId))
        })
        return json.decodeFromJsonElement(withId)
    }

    private fun formatRank(format: String): Int = when (format) {
        "1in" -> 1
        "mft" -> 2
        "aps-c" -> 3
        "aps-h" -> 4
        "full-frame" -> 5
        "medium-44x33" -> 6
        "medium-54x40" -> 7
        else -> 5
    }

    companion object {
        const val DEFAULT_CAMERA_ID = "canon.eos-r100"
        const val DEFAULT_LENS_ID = "canon.rf-s-18-45mm-f4.5-6.3-is-stm"

        fun parseBundle(jsonText: String, json: Json = CatalogJson.instance): CatalogBundle =
            json.decodeFromString(jsonText)
    }
}
