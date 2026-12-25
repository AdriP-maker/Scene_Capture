package io.scenecapture.core.optics

object SubjectDistance {
    /**
     * Estima la distancia al sujeto (mm) a partir de su altura real y su altura proyectada en el sensor:
     * d = f * (1 + H_real / h_imagen)
     */
    fun distanceForSubjectHeightMm(
        focalMm: Double,
        realSubjectHeightMm: Double,
        sensorImageHeightMm: Double,
    ): Double {
        require(focalMm > 0.0 && realSubjectHeightMm > 0.0 && sensorImageHeightMm > 0.0) {
            "Todos los parámetros deben ser > 0"
        }
        return focalMm * (1.0 + realSubjectHeightMm / sensorImageHeightMm)
    }
}
