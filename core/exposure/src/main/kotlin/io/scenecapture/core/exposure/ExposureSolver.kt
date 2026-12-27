package io.scenecapture.core.exposure

import kotlin.math.abs
import kotlin.math.log2
import kotlin.math.max
import kotlin.math.pow

/** Límites de exposición de un cuerpo de cámara simulado. */
data class CameraExposureLimits(
    val minIso: Int,
    val maxIso: Int,
    val fastestShutterS: Double,
    val slowestShutterS: Double,
    val stepEv: Double = 1.0 / 3.0,
)

/** Modo de resolución del triángulo de exposición. */
sealed interface ExposureMode {
    data class AperturePriority(
        val aperture: Double,
        val targetIso: Int? = null,
        val equivalentFocalMm: Double? = null,
    ) : ExposureMode
    data class ShutterPriority(val shutterSeconds: Double, val minAperture: Double, val maxAperture: Double) : ExposureMode
    data class ProgramAuto(
        val minAperture: Double,
        val maxAperture: Double,
        val equivalentFocalMm: Double,
    ) : ExposureMode
}

/** Recomendación de exposición cuantizada a pasos fotográficos estándar. */
data class ExposureRecommendation(
    val aperture: Double,
    val shutterSeconds: Double,
    val iso: Int,
    val resultEv100: Double,
    val outOfRangeEv: Double,
) {
    /** Etiqueta legible para UI (ej. `1/125 s` o `2.0 s`). */
    val shutterLabel: String
        get() = if (shutterSeconds >= 0.4) {
            String.format(java.util.Locale.US, "%.1f s", shutterSeconds)
        } else {
            val denom = Math.round(1.0 / shutterSeconds).coerceAtLeast(1)
            "1/$denom s"
        }
}

object ExposureSolver {
    private val THIRD_STOP_APERTURES = listOf(
        1.0, 1.1, 1.2, 1.4, 1.6, 1.8, 2.0, 2.2, 2.5, 2.8, 3.2, 3.5, 4.0,
        4.5, 5.0, 5.6, 6.3, 7.1, 8.0, 9.0, 10.0, 11.0, 13.0, 14.0, 16.0,
        18.0, 20.0, 22.0, 25.0, 29.0, 32.0, 36.0, 40.0, 45.0,
    )

    private val THIRD_STOP_SHUTTERS = listOf(
        30.0, 25.0, 20.0, 15.0, 13.0, 10.0, 8.0, 6.0, 5.0, 4.0, 3.2, 2.5, 2.0, 1.6, 1.3, 1.0,
        1.0 / 1.3, 1.0 / 1.6, 1.0 / 2.0, 1.0 / 2.5, 1.0 / 3.0, 1.0 / 4.0, 1.0 / 5.0, 1.0 / 6.0,
        1.0 / 8.0, 1.0 / 10.0, 1.0 / 13.0, 1.0 / 15.0, 1.0 / 20.0, 1.0 / 25.0, 1.0 / 30.0,
        1.0 / 40.0, 1.0 / 50.0, 1.0 / 60.0, 1.0 / 80.0, 1.0 / 100.0, 1.0 / 125.0, 1.0 / 160.0,
        1.0 / 200.0, 1.0 / 250.0, 1.0 / 320.0, 1.0 / 400.0, 1.0 / 500.0, 1.0 / 640.0,
        1.0 / 800.0, 1.0 / 1000.0, 1.0 / 1250.0, 1.0 / 1600.0, 1.0 / 2000.0, 1.0 / 2500.0,
        1.0 / 3200.0, 1.0 / 4000.0, 1.0 / 5000.0, 1.0 / 6400.0, 1.0 / 8000.0, 1.0 / 16000.0,
    )

    private val THIRD_STOP_ISOS = listOf(
        50, 64, 80, 100, 125, 160, 200, 250, 320, 400, 500, 640, 800,
        1000, 1250, 1600, 2000, 2500, 3200, 4000, 5000, 6400, 8000,
        10000, 12800, 16000, 20000, 25600, 32000, 40000, 51200, 64000, 102400, 204800,
    )

    fun solve(
        ev100: Double,
        mode: ExposureMode,
        limits: CameraExposureLimits,
    ): ExposureRecommendation {
        val shutterPool = THIRD_STOP_SHUTTERS.filter { it in limits.fastestShutterS..limits.slowestShutterS }
            .ifEmpty { listOf(limits.fastestShutterS, limits.slowestShutterS) }
        val isoPool = THIRD_STOP_ISOS.filter { it in limits.minIso..limits.maxIso }
            .ifEmpty { listOf(limits.minIso, limits.maxIso) }

        return when (mode) {
            is ExposureMode.AperturePriority -> {
                if (mode.targetIso != null) {
                    val iso = nearestLog(mode.targetIso.toDouble(), isoPool.map(Int::toDouble)).toInt()
                    val rawShutter = (mode.aperture * mode.aperture) / 2.0.pow(Ev.evAtIso(ev100, iso))
                    val shutter = nearestLog(rawShutter, shutterPool)
                    buildResult(ev100, mode.aperture, shutter, iso)
                } else {
                    // Auto-ISO: respeta la regla de pulso (1 / eqFocal) subiendo ISO en poca luz.
                    val minSafeShutter = nearestLog(1.0 / max(30.0, mode.equivalentFocalMm ?: 30.0), shutterPool)
                    val baseIso = isoPool.first()
                    val shutterAtBase = (mode.aperture * mode.aperture) / 2.0.pow(Ev.evAtIso(ev100, baseIso))
                    if (shutterAtBase <= minSafeShutter) {
                        val clampedShutter = nearestLog(shutterAtBase, shutterPool)
                        buildResult(ev100, mode.aperture, clampedShutter, baseIso)
                    } else {
                        val rawIso = 100.0 * ((mode.aperture * mode.aperture) / minSafeShutter) / 2.0.pow(ev100)
                        val iso = nearestLog(rawIso, isoPool.map(Int::toDouble)).toInt()
                        val finalShutter = if (rawIso > isoPool.last()) {
                            nearestLog((mode.aperture * mode.aperture) / 2.0.pow(Ev.evAtIso(ev100, iso)), shutterPool)
                        } else {
                            minSafeShutter
                        }
                        buildResult(ev100, mode.aperture, finalShutter, iso)
                    }
                }
            }

            is ExposureMode.ShutterPriority -> {
                val shutter = nearestLog(mode.shutterSeconds, shutterPool)
                val aperturePool = THIRD_STOP_APERTURES.filter { it in mode.minAperture..mode.maxAperture }
                    .ifEmpty { listOf(mode.minAperture) }
                val baseIso = isoPool.first()
                val rawApertureAtBase = kotlin.math.sqrt(shutter * 2.0.pow(Ev.evAtIso(ev100, baseIso)))
                val aperture = nearestLog(rawApertureAtBase, aperturePool)
                val rawIso = 100.0 * ((aperture * aperture) / shutter) / 2.0.pow(ev100)
                val iso = nearestLog(rawIso, isoPool.map(Int::toDouble)).toInt()
                buildResult(ev100, aperture, shutter, iso)
            }

            is ExposureMode.ProgramAuto -> {
                val minSafeShutter = nearestLog(1.0 / max(30.0, mode.equivalentFocalMm), shutterPool)
                val aperturePool = THIRD_STOP_APERTURES.filter { it in mode.minAperture..mode.maxAperture }
                    .ifEmpty { listOf(mode.minAperture) }
                val startIso = isoPool.first()
                val startAperture = aperturePool.first()
                val shutterAtWide = (startAperture * startAperture) / 2.0.pow(Ev.evAtIso(ev100, startIso))
                return if (shutterAtWide <= minSafeShutter) {
                    // Luz suficiente: mantener ISO base y ajustar velocidad (o cerrar si excede obturación).
                    val clampedShutter = nearestLog(shutterAtWide, shutterPool)
                    if (clampedShutter <= limits.fastestShutterS && shutterAtWide < limits.fastestShutterS) {
                        val rawN = kotlin.math.sqrt(clampedShutter * 2.0.pow(Ev.evAtIso(ev100, startIso)))
                        buildResult(ev100, nearestLog(rawN, aperturePool), clampedShutter, startIso)
                    } else {
                        buildResult(ev100, startAperture, clampedShutter, startIso)
                    }
                } else {
                    // Poca luz: fijar regla de pulso y subir ISO dentro de los límites del cuerpo.
                    val rawIso = 100.0 * ((startAperture * startAperture) / minSafeShutter) / 2.0.pow(ev100)
                    val iso = nearestLog(rawIso, isoPool.map(Int::toDouble)).toInt()
                    val finalShutter = if (rawIso > isoPool.last()) {
                        nearestLog((startAperture * startAperture) / 2.0.pow(Ev.evAtIso(ev100, iso)), shutterPool)
                    } else {
                        minSafeShutter
                    }
                    buildResult(ev100, startAperture, finalShutter, iso)
                }
            }
        }
    }

    private fun buildResult(
        targetEv100: Double,
        aperture: Double,
        shutterSeconds: Double,
        iso: Int,
    ): ExposureRecommendation {
        val actual = Ev.computeEv100(aperture, shutterSeconds, iso)
        return ExposureRecommendation(
            aperture = aperture,
            shutterSeconds = shutterSeconds,
            iso = iso,
            resultEv100 = actual,
            outOfRangeEv = actual - targetEv100,
        )
    }

    private fun nearestLog(target: Double, candidates: List<Double>): Double {
        val safeTarget = target.coerceAtLeast(1e-9)
        return candidates.minBy { abs(log2(it) - log2(safeTarget)) }
    }
}
