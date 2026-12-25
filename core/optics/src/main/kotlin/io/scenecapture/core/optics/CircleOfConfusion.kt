package io.scenecapture.core.optics

import kotlin.math.hypot

/**
 * Criterio para derivar el círculo de confusión (CoC) a partir de la diagonal del sensor.
 */
enum class CocCriterion(val divisor: Double) {
    /** Estándar clásico de fotografía (diagonal / 1500). */
    STANDARD(1500.0),

    /** Criterio más estricto Zeiss (diagonal / 1730). */
    ZEISS(1730.0),
}

object CircleOfConfusion {
    /** Diagonal del sensor en milímetros. */
    fun sensorDiagonalMm(widthMm: Double, heightMm: Double): Double {
        require(widthMm > 0.0 && heightMm > 0.0) { "Las dimensiones del sensor deben ser > 0" }
        return hypot(widthMm, heightMm)
    }

    /** Calcula el círculo de confusión efectivo en mm, respetando un override manual si existe. */
    fun computeMm(
        widthMm: Double,
        heightMm: Double,
        criterion: CocCriterion = CocCriterion.STANDARD,
        overrideMm: Double? = null,
    ): Double {
        if (overrideMm != null) {
            require(overrideMm > 0.0) { "cocMmOverride debe ser > 0" }
            return overrideMm
        }
        return sensorDiagonalMm(widthMm, heightMm) / criterion.divisor
    }
}
