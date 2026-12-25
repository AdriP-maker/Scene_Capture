package io.scenecapture.core.optics

import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.hypot
import kotlin.math.min

/** Tipo de proyección óptica soportada para el cálculo de FOV. */
enum class LensProjection {
    RECTILINEAR,
    FISHEYE_EQUISOLID,
    FISHEYE_EQUIDISTANT,
    FISHEYE_STEREOGRAPHIC,
}

/** Campo de visión calculado en grados sexagesimales. */
data class FovResult(
    val horizontalDeg: Double,
    val verticalDeg: Double,
    val diagonalDeg: Double,
)

object Fov {
    /** Diagonal del fotograma 35 mm / Full Frame (36 × 24 mm). */
    val FULL_FRAME_DIAGONAL_MM: Double = hypot(36.0, 24.0)

    /** Factor de recorte respecto a Full Frame (36 × 24 mm). */
    fun cropFactor(widthMm: Double, heightMm: Double): Double {
        val diag = CircleOfConfusion.sensorDiagonalMm(widthMm, heightMm)
        return FULL_FRAME_DIAGONAL_MM / diag
    }

    /** FOV rectilíneo en grados para una dimensión de sensor (con squeeze anamórfico opcional). */
    fun rectilinearFovDeg(
        dimensionMm: Double,
        effectiveFocalMm: Double,
        anamorphicSqueeze: Double = 1.0,
    ): Double {
        require(dimensionMm > 0.0) { "dimensionMm debe ser > 0" }
        require(effectiveFocalMm > 0.0) { "effectiveFocalMm debe ser > 0" }
        require(anamorphicSqueeze >= 1.0) { "anamorphicSqueeze debe ser >= 1.0" }
        val rad = 2.0 * atan((dimensionMm * anamorphicSqueeze) / (2.0 * effectiveFocalMm))
        return Math.toDegrees(rad)
    }

    /** FOV en grados para objetivos ojo de pez según su ley de proyección. */
    fun fisheyeFovDeg(
        dimensionMm: Double,
        focalMm: Double,
        projection: LensProjection,
    ): Double {
        require(dimensionMm > 0.0 && focalMm > 0.0) { "Dimensión y focal deben ser > 0" }
        val rad = when (projection) {
            LensProjection.RECTILINEAR -> 2.0 * atan(dimensionMm / (2.0 * focalMm))
            LensProjection.FISHEYE_EQUIDISTANT -> min(Math.PI, dimensionMm / focalMm)
            LensProjection.FISHEYE_EQUISOLID -> {
                val ratio = (dimensionMm / (4.0 * focalMm)).coerceIn(-1.0, 1.0)
                4.0 * asin(ratio)
            }
            LensProjection.FISHEYE_STEREOGRAPHIC -> 4.0 * atan(dimensionMm / (4.0 * focalMm))
        }
        return Math.toDegrees(rad)
    }

    /** Calcula FOV horizontal, vertical y diagonal. */
    fun computeFov(
        widthMm: Double,
        heightMm: Double,
        focalMm: Double,
        projection: LensProjection = LensProjection.RECTILINEAR,
        anamorphicSqueeze: Double = 1.0,
    ): FovResult {
        require(anamorphicSqueeze >= 1.0) { "anamorphicSqueeze debe ser >= 1.0" }
        val effWidth = widthMm * anamorphicSqueeze
        val diag = hypot(effWidth, heightMm)
        val hDeg = if (projection == LensProjection.RECTILINEAR) {
            rectilinearFovDeg(widthMm, focalMm, anamorphicSqueeze)
        } else {
            fisheyeFovDeg(effWidth, focalMm, projection)
        }
        val vDeg = if (projection == LensProjection.RECTILINEAR) {
            rectilinearFovDeg(heightMm, focalMm, 1.0)
        } else {
            fisheyeFovDeg(heightMm, focalMm, projection)
        }
        val dDeg = if (projection == LensProjection.RECTILINEAR) {
            rectilinearFovDeg(diag, focalMm, 1.0)
        } else {
            fisheyeFovDeg(diag, focalMm, projection)
        }
        return FovResult(horizontalDeg = hDeg, verticalDeg = vDeg, diagonalDeg = dDeg)
    }
}
