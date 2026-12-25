package io.scenecapture.core.optics

object Diffraction {
    const val GREEN_LIGHT_WAVELENGTH_NM = 550.0

    /** Diámetro del disco de Airy en milímetros: 2.44 * λ * N. */
    fun airyDiskMm(aperture: Double, wavelengthNm: Double = GREEN_LIGHT_WAVELENGTH_NM): Double {
        require(aperture > 0.0 && wavelengthNm > 0.0) { "aperture y wavelengthNm deben ser > 0" }
        val wavelengthMm = wavelengthNm * 1e-6
        return 2.44 * wavelengthMm * aperture
    }

    /** Indica si la difracción supera el círculo de confusión configurado. */
    fun isDiffractionLimited(
        aperture: Double,
        cocMm: Double,
        wavelengthNm: Double = GREEN_LIGHT_WAVELENGTH_NM,
    ): Boolean = airyDiskMm(aperture, wavelengthNm) > cocMm
}
