package io.scenecapture.core.catalog

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject

/**
 * Implementación de JSON Merge Patch (RFC 7396) para aplicar `overrides` de perfiles locales
 * (`user.*` con `basedOn`) sobre entidades del catálogo comunitario.
 */
object JsonMergePatch {
    fun apply(target: JsonElement, patch: JsonElement): JsonElement {
        if (patch !is JsonObject) return patch
        val base = if (target is JsonObject) target else JsonObject(emptyMap())
        val result = base.toMutableMap()
        for ((key, value) in patch) {
            if (value is JsonNull) {
                result.remove(key)
            } else {
                val existing = result[key]
                result[key] = if (existing != null && existing is JsonObject && value is JsonObject) {
                    apply(existing, value)
                } else {
                    value
                }
            }
        }
        return buildJsonObject {
            for ((k, v) in result) put(k, v)
        }
    }
}
