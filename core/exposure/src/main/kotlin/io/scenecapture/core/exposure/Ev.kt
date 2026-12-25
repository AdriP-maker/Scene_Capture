package io.scenecapture.core.exposure

import kotlin.math.log2

object Ev {
    /**
     * Calcula EV100 considerando el boost RAW reportado por Camera2 (`POST_RAW_SENSITIVITY_BOOST`):
     * EV100 = log2(N^2 / t) - log2(S_eff / 100)
     */
    fun computeEv100(
        aperture: Double,
        shutterSeconds: Double,
        isoSensitivity: Int,
        postRawBoost: Int = 100,
    ): Double {
        require(aperture > 0.0) { "aperture debe ser > 0" }
        require(shutterSeconds > 0.0) { "shutterSeconds debe ser > 0" }
        require(isoSensitivity > 0) { "isoSensitivity debe ser > 0" }
        require(postRawBoost > 0) { "postRawBoost debe ser > 0" }
        val effectiveIso = isoSensitivity * (postRawBoost / 100.0)
        return log2((aperture * aperture) / shutterSeconds) - log2(effectiveIso / 100.0)
    }

    /** Convierte EV100 a EV equivalente para un ISO objetivo. */
    fun evAtIso(ev100: Double, iso: Int): Double {
        require(iso > 0) { "iso debe ser > 0" }
        return ev100 + log2(iso / 100.0)
    }
}
