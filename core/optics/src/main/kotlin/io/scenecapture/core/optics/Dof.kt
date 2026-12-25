package io.scenecapture.core.optics

import kotlin.math.abs

/** Métricas de profundidad de campo (todas en milímetros). */
data class DofMetrics(
    val hyperfocalMm: Double,
    val nearLimitMm: Double,
    val farLimitMm: Double,
    val totalDofMm: Double,
) {
    val isInfiniteFar: Boolean get() = farLimitMm.isInfinite()
}

object Dof {
    /**
     * Distancia hiperfocal (modelo de lente delgada) en milímetros:
     * H = f^2 / (N * c) + f
     */
    fun hyperfocalMm(focalMm: Double, aperture: Double, cocMm: Double): Double {
        require(focalMm > 0.0 && aperture > 0.0 && cocMm > 0.0) {
            "focalMm, aperture y cocMm deben ser > 0"
        }
        return (focalMm * focalMm) / (aperture * cocMm) + focalMm
    }

    /**
     * Calcula hiperfocal, límite cercano (Dn), límite lejano (Df) y DoF total.
     * Si `focusDistanceMm >= H`, `farLimitMm` y `totalDofMm` son `Double.POSITIVE_INFINITY`.
     */
    fun computeDof(
        focalMm: Double,
        aperture: Double,
        cocMm: Double,
        focusDistanceMm: Double,
    ): DofMetrics {
        require(focusDistanceMm > 0.0) { "focusDistanceMm debe ser > 0" }
        val h = hyperfocalMm(focalMm, aperture, cocMm)
        val denomNear = h + focusDistanceMm - 2.0 * focalMm
        val nearMm = if (denomNear <= 0.0) focalMm else (focusDistanceMm * (h - focalMm)) / denomNear
        val farMm = if (focusDistanceMm >= h) {
            Double.POSITIVE_INFINITY
        } else {
            (focusDistanceMm * (h - focalMm)) / (h - focusDistanceMm)
        }
        val totalMm = if (farMm.isInfinite()) Double.POSITIVE_INFINITY else (farMm - nearMm)
        return DofMetrics(
            hyperfocalMm = h,
            nearLimitMm = nearMm,
            farLimitMm = farMm,
            totalDofMm = totalMm,
        )
    }

    /**
     * Diámetro del disco de desenfoque sobre el plano del sensor para un objeto a `backgroundDistanceMm`
     * cuando el foco está en `subjectDistanceMm`.
     */
    fun backgroundBlurDiskMm(
        focalMm: Double,
        aperture: Double,
        subjectDistanceMm: Double,
        backgroundDistanceMm: Double,
    ): Double {
        require(focalMm > 0.0 && aperture > 0.0) { "focalMm y aperture deben ser > 0" }
        require(subjectDistanceMm > focalMm) { "subjectDistanceMm debe ser > focalMm" }
        require(backgroundDistanceMm > 0.0) { "backgroundDistanceMm debe ser > 0" }
        return ((focalMm * focalMm) / (aperture * (subjectDistanceMm - focalMm))) *
            (abs(backgroundDistanceMm - subjectDistanceMm) / backgroundDistanceMm)
    }
}
