package io.scenecapture.core.optics

/** Parámetros normalizados para el shader GPU de previsualización de Bokeh (disco de desenfoque). */
data class BokehRenderParams(
    val blurStrength: Float,
    val anamorphicScaleX: Float,
    val focusCenterX: Float,
    val focusCenterY: Float,
    val focusRadiusX: Float,
    val focusRadiusY: Float,
    val blurDiskMm: Double,
    val cocRatio: Double,
)

/**
 * Traduce la física óptica de [Dof.backgroundBlurDiskMm] a parámetros GPU acotados y estables
 * para renderizar un disco de desenfoque tipo Vogel spiral en tiempo real.
 */
object BokehPhysics {
    private const val SENSOR_WIDTH_REF_FRACTION = 0.025
    private const val MIN_RADIUS = 0.18f
    private const val MAX_RADIUS = 0.38f

    fun compute(
        focalMm: Double,
        aperture: Double,
        sensorWidthMm: Double,
        cocMm: Double,
        focusDistanceM: Double,
        backgroundDistanceM: Double = (focusDistanceM * 4.0).coerceAtLeast(focusDistanceM + 3.0),
        anamorphicSqueeze: Double = 1.0,
        focusCenterX: Float = 0.5f,
        focusCenterY: Float = 0.5f,
        roiWidthNorm: Float? = null,
        roiHeightNorm: Float? = null,
    ): BokehRenderParams {
        val safeFocal = focalMm.coerceAtLeast(1.0)
        val safeAperture = aperture.coerceAtLeast(0.5)
        val safeSensorW = sensorWidthMm.coerceAtLeast(1.0)
        val safeCoc = cocMm.coerceAtLeast(0.001)
        val subjectMm = (focusDistanceM * 1000.0).coerceAtLeast(safeFocal + 1.0)
        val backgroundMm = (backgroundDistanceM * 1000.0).coerceAtLeast(subjectMm + 100.0)

        val blurDiskMm = Dof.backgroundBlurDiskMm(
            focalMm = safeFocal,
            aperture = safeAperture,
            subjectDistanceMm = subjectMm,
            backgroundDistanceMm = backgroundMm,
        )
        val cocRatio = blurDiskMm / safeCoc
        val blurStrength = (blurDiskMm / (safeSensorW * SENSOR_WIDTH_REF_FRACTION))
            .coerceIn(0.0, 1.0)
            .toFloat()
        val anamorphicScaleX = (1.0 / anamorphicSqueeze.coerceAtLeast(1.0))
            .coerceIn(0.5, 1.0)
            .toFloat()

        val defaultRadius = (MAX_RADIUS - 0.20f * blurStrength).coerceIn(MIN_RADIUS, MAX_RADIUS)
        val focusRadiusX = (roiWidthNorm?.let { it * 0.5f } ?: defaultRadius)
            .coerceIn(MIN_RADIUS, MAX_RADIUS)
        val focusRadiusY = (roiHeightNorm?.let { it * 0.5f } ?: defaultRadius)
            .coerceIn(MIN_RADIUS, MAX_RADIUS)

        return BokehRenderParams(
            blurStrength = blurStrength,
            anamorphicScaleX = anamorphicScaleX,
            focusCenterX = focusCenterX.coerceIn(0f, 1f),
            focusCenterY = focusCenterY.coerceIn(0f, 1f),
            focusRadiusX = focusRadiusX,
            focusRadiusY = focusRadiusY,
            blurDiskMm = blurDiskMm,
            cocRatio = cocRatio,
        )
    }
}
