package io.scenecapture.core.exposure

/** Muestra emparejada para calibrar el exposímetro del teléfono contra una referencia externa. */
data class CalibrationSample(
    val phoneEv: Double,
    val referenceEv: Double,
)

/** Ajuste lineal por mínimos cuadrados ordinarios: `referenceEv = slope * phoneEv + interceptEv`. */
data class LinearCalibrationFit(
    val slope: Double,
    val interceptEv: Double,
    val rSquared: Double,
    val sampleCount: Int,
) {
    /** Aplica la calibración del teléfono más el offset de ISO real del cuerpo simulado. */
    fun apply(phoneEv: Double, cameraIsoOffsetEv: Double = 0.0): Double {
        return slope * phoneEv + interceptEv + cameraIsoOffsetEv
    }
}

object Calibration {
    /** Ajusta pendiente, ordenada al origen y coeficiente R² usando mínimos cuadrados. */
    fun fitLinearCalibration(samples: List<CalibrationSample>): LinearCalibrationFit {
        require(samples.size >= 2) { "Se requieren al menos 2 muestras para calibrar" }
        val n = samples.size.toDouble()
        val meanX = samples.sumOf { it.phoneEv } / n
        val meanY = samples.sumOf { it.referenceEv } / n

        var sxx = 0.0
        var sxy = 0.0
        var syy = 0.0
        for (s in samples) {
            val dx = s.phoneEv - meanX
            val dy = s.referenceEv - meanY
            sxx += dx * dx
            sxy += dx * dy
            syy += dy * dy
        }
        require(sxx > 1e-12) { "Las muestras de teléfono no tienen varianza suficiente" }

        val slope = sxy / sxx
        val intercept = meanY - slope * meanX
        val rSquared = if (syy <= 1e-12) {
            1.0
        } else {
            var ssRes = 0.0
            for (s in samples) {
                val pred = slope * s.phoneEv + intercept
                val err = s.referenceEv - pred
                ssRes += err * err
            }
            (1.0 - ssRes / syy).coerceIn(0.0, 1.0)
        }

        return LinearCalibrationFit(
            slope = slope,
            interceptEv = intercept,
            rSquared = rSquared,
            sampleCount = samples.size,
        )
    }
}
