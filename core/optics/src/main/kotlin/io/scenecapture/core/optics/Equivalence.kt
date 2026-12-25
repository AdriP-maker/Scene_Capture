package io.scenecapture.core.optics

/** Parámetros ópticos efectivos tras aplicar un adaptador (reductor focal / teleconversor). */
data class EffectiveOptics(
    val focalMm: Double,
    val aperture: Double,
)

object Equivalence {
    /** Distancia focal equivalente en 35 mm / Full Frame. */
    fun equivalentFocalMm(focalMm: Double, cropFactor: Double): Double {
        require(focalMm > 0.0 && cropFactor > 0.0) { "focalMm y cropFactor deben ser > 0" }
        return focalMm * cropFactor
    }

    /**
     * Apertura equivalente **en profundidad de campo** (no en exposición).
     * En la UI siempre se rotula como "eq. DoF".
     */
    fun equivalentDofAperture(fNumber: Double, cropFactor: Double): Double {
        require(fNumber > 0.0 && cropFactor > 0.0) { "fNumber y cropFactor deben ser > 0" }
        return fNumber * cropFactor
    }

    /** Aplica el factor óptico de un adaptador (ej. 0.71x Speed Booster, 1.4x teleconversor). */
    fun applyAdapter(
        focalMm: Double,
        fNumber: Double,
        adapterOpticalFactor: Double = 1.0,
    ): EffectiveOptics {
        require(focalMm > 0.0 && fNumber > 0.0 && adapterOpticalFactor > 0.0) {
            "Los parámetros ópticos deben ser > 0"
        }
        return EffectiveOptics(
            focalMm = focalMm * adapterOpticalFactor,
            aperture = fNumber * adapterOpticalFactor,
        )
    }
}
