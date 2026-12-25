package io.scenecapture.core.catalog

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.buildClassSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonEncoder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.math.ln
import kotlin.math.pow

@Serializable
data class SourceRef(
    val url: String,
    val retrieved: String,
    val note: String? = null,
)

@Serializable
data class EntityMeta(
    val sources: List<SourceRef>,
    val verification: String,
    val contributors: List<String>? = null,
    val notes: String? = null,
)

@Serializable
data class MountSpec(
    val schemaVersion: Int = 1,
    val kind: String = "mount",
    val id: String,
    val name: String,
    val brand: String? = null,
    val flangeDistanceMm: Double,
    val throatDiameterMm: Double? = null,
    val meta: EntityMeta,
)

@Serializable
data class ResolutionPx(val w: Int, val h: Int)

@Serializable
data class SensorSpec(
    val format: String,
    val widthMm: Double,
    val heightMm: Double,
    val resolutionPx: ResolutionPx? = null,
    val cocMmOverride: Double? = null,
)

@Serializable
data class CropModeSpec(
    val id: String,
    val label: String,
    val widthMm: Double,
    val heightMm: Double,
)

@Serializable
data class IsoRangeSpec(
    val nativeMin: Int,
    val nativeMax: Int,
    val extendedMin: Int? = null,
    val extendedMax: Int? = null,
)

@Serializable
data class ShutterRangeSpec(
    val mechanicalFastestS: Double? = null,
    val electronicFastestS: Double? = null,
    val slowestS: Double? = null,
)

@Serializable
data class CameraSpec(
    val schemaVersion: Int = 1,
    val kind: String = "camera",
    val id: String,
    val brand: String,
    val model: String,
    val aliases: List<String>? = null,
    val releaseYear: Int? = null,
    val mount: String,
    val sensor: SensorSpec,
    val cropModes: List<CropModeSpec>? = null,
    val iso: IsoRangeSpec? = null,
    val shutter: ShutterRangeSpec? = null,
    val exposureStepEv: Double? = null,
    val ibis: Boolean? = null,
    val meta: EntityMeta,
)

@Serializable
data class FocalRangeSpec(
    val min: Double,
    val max: Double,
)

@Serializable
data class AperturePoint(
    val focalMm: Double,
    val fNumber: Double,
)

@Serializable(with = MaxApertureSerializer::class)
sealed interface MaxAperture {
    /** Apertura máxima luminosa (número f más bajo) a la distancia focal dada. */
    fun maxFNumberAt(focalMm: Double): Double

    data class Fixed(val fNumber: Double) : MaxAperture {
        override fun maxFNumberAt(focalMm: Double): Double = fNumber
    }

    data class Variable(val points: List<AperturePoint>) : MaxAperture {
        init {
            require(points.size >= 2) { "Variable MaxAperture requiere al menos 2 puntos" }
        }

        override fun maxFNumberAt(focalMm: Double): Double {
            val sorted = points.sortedBy { it.focalMm }
            if (focalMm <= sorted.first().focalMm) return sorted.first().fNumber
            if (focalMm >= sorted.last().focalMm) return sorted.last().fNumber
            for (i in 0 until sorted.lastIndex) {
                val a = sorted[i]
                val b = sorted[i + 1]
                if (focalMm in a.focalMm..b.focalMm) {
                    // Interpolación en escala logarítmica para reflejar pasos EV reales.
                    val t = (ln(focalMm) - ln(a.focalMm)) / (ln(b.focalMm) - ln(a.focalMm))
                    return a.fNumber * (b.fNumber / a.fNumber).pow(t)
                }
            }
            return sorted.last().fNumber
        }
    }
}

object MaxApertureSerializer : KSerializer<MaxAperture> {
    override val descriptor: SerialDescriptor = buildClassSerialDescriptor("MaxAperture")

    override fun deserialize(decoder: Decoder): MaxAperture {
        val jsonDecoder = decoder as? JsonDecoder
            ?: error("MaxApertureSerializer solo soporta JSON")
        return when (val element = jsonDecoder.decodeJsonElement()) {
            is JsonPrimitive -> MaxAperture.Fixed(element.double)
            is JsonArray -> {
                val pts = element.map { item ->
                    val obj = item.jsonObject
                    AperturePoint(
                        focalMm = obj.getValue("focalMm").jsonPrimitive.double,
                        fNumber = obj.getValue("fNumber").jsonPrimitive.double,
                    )
                }
                MaxAperture.Variable(pts)
            }
            else -> error("Formato inválido para maxAperture: $element")
        }
    }

    override fun serialize(encoder: Encoder, value: MaxAperture) {
        val jsonEncoder = encoder as? JsonEncoder
            ?: error("MaxApertureSerializer solo soporta JSON")
        when (value) {
            is MaxAperture.Fixed -> jsonEncoder.encodeJsonElement(JsonPrimitive(value.fNumber))
            is MaxAperture.Variable -> {
                val arr = JsonArray(
                    value.points.map { p ->
                        kotlinx.serialization.json.buildJsonObject {
                            put("focalMm", JsonPrimitive(p.focalMm))
                            put("fNumber", JsonPrimitive(p.fNumber))
                        }
                    }
                )
                jsonEncoder.encodeJsonElement(arr)
            }
        }
    }
}

@Serializable
data class LensSpec(
    val schemaVersion: Int = 1,
    val kind: String = "lens",
    val id: String,
    val brand: String,
    val model: String,
    val aliases: List<String>? = null,
    val mounts: List<String>,
    val coverage: String,
    val type: String,
    val projection: String,
    val anamorphicSqueeze: Double = 1.0,
    val focalLengthMm: FocalRangeSpec,
    val maxAperture: MaxAperture,
    val minAperture: Double? = null,
    val tStop: Double? = null,
    val minFocusDistanceM: Double,
    val maxMagnification: Double? = null,
    val apertureBlades: Int? = null,
    val bladesRounded: Boolean? = null,
    val opticalStabilization: Boolean? = null,
    val meta: EntityMeta,
)

@Serializable
data class AdapterSpec(
    val schemaVersion: Int = 1,
    val kind: String = "adapter",
    val id: String,
    val brand: String,
    val model: String,
    val lensMount: String,
    val bodyMount: String,
    val type: String,
    val opticalFactor: Double,
    val lightLossEv: Double? = null,
    val electronic: Boolean,
    val meta: EntityMeta,
)

@Serializable
data class DeviceInfoSpec(
    val manufacturer: String,
    val model: String,
    val buildModel: String? = null,
)

@Serializable
data class LensSignatureSpec(
    val focalMm: Double,
    val sensorWidthMm: Double,
    val sensorHeightMm: Double,
    val tolerance: Double,
)

@Serializable
data class MeterCalibrationSpec(
    val slope: Double,
    val interceptEv: Double,
    val samples: Int,
    val rSquared: Double,
    val reference: String,
    val conditions: String? = null,
)

@Serializable
data class FovCalibrationSpec(
    val measuredHfovDeg: Double,
    val method: String? = null,
)

@Serializable
data class FocusTableEntry(
    val diopters: Double,
    val meters: Double,
)

@Serializable
data class FocusDistanceCalibrationSpec(
    val table: List<FocusTableEntry>,
)

@Serializable
data class PhoneCalibrationSpec(
    val schemaVersion: Int = 1,
    val kind: String = "phone-calibration",
    val id: String,
    val device: DeviceInfoSpec,
    val lensSignature: LensSignatureSpec,
    val meter: MeterCalibrationSpec,
    val fov: FovCalibrationSpec? = null,
    val focusDistance: FocusDistanceCalibrationSpec? = null,
    val meta: EntityMeta,
)

@Serializable
data class IsoOffsetEntry(
    val iso: Int,
    val offsetEv: Double,
)

@Serializable
data class CameraExposureProfileSpec(
    val schemaVersion: Int = 1,
    val kind: String = "camera-exposure-profile",
    val id: String,
    val cameraId: String,
    val isoOffsetsEv: List<IsoOffsetEntry>,
    val meta: EntityMeta,
)

@Serializable
data class KitSpec(
    val origin: String = "user",
    val kind: String = "kit",
    val id: String,
    val name: String,
    val camera: String,
    val lenses: List<String>,
    val adapters: List<String> = emptyList(),
)

@Serializable
data class BundleAppInfo(
    val id: String,
    val version: String,
)

@Serializable
data class CatalogBundle(
    val schemaVersion: Int = 1,
    val generatedAt: String = "",
    val mounts: List<MountSpec> = emptyList(),
    val cameras: List<CameraSpec> = emptyList(),
    val lenses: List<LensSpec> = emptyList(),
    val adapters: List<AdapterSpec> = emptyList(),
    val phoneCalibrations: List<PhoneCalibrationSpec> = emptyList(),
    val cameraExposureProfiles: List<CameraExposureProfileSpec> = emptyList(),
)
