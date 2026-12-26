package io.scenecapture.app.ui

import io.scenecapture.core.catalog.LensSpec
import io.scenecapture.core.optics.LensProjection
import java.util.Locale

internal fun fmt(value: Double, decimals: Int): String =
    String.format(Locale.US, "%.${decimals}f", value)

internal fun formatMeters(meters: Double): String =
    if (meters < 1.0) "${fmt(meters * 100.0, 1)} cm" else "${fmt(meters, 2)} m"

/**
 * Envuelve valores numéricos con unidades entre aisladores BiDi LTR (`\u2066...\u2069`)
 * para evitar inversiones en idiomas RTL como árabe (`m 4.04` → `4.04 m`).
 */
internal fun ltrIsolate(text: String): String = "\u2066$text\u2069"

internal fun LensSpec.toLensProjection(): LensProjection = when (projection) {
    "fisheye-equisolid" -> LensProjection.FISHEYE_EQUISOLID
    "fisheye-equidistant" -> LensProjection.FISHEYE_EQUIDISTANT
    "fisheye-stereographic" -> LensProjection.FISHEYE_STEREOGRAPHIC
    else -> LensProjection.RECTILINEAR
}
