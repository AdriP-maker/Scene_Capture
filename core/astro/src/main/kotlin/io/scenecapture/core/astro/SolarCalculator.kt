package io.scenecapture.core.astro

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.tan

enum class LightPhase {
    NIGHT,
    ASTRONOMICAL_TWILIGHT,
    NAUTICAL_TWILIGHT,
    BLUE_HOUR,
    GOLDEN_HOUR,
    DAYLIGHT,
}

data class SolarPosition(
    val elevationDeg: Double,
    val azimuthDeg: Double,
    val compass8: String,
    val phase: LightPhase,
    val shadowRatio: Double?,
)

data class DailySunSchedule(
    val date: LocalDate,
    val morningBlueHourStart: LocalTime?,
    val morningGoldenHourStart: LocalTime?,
    val sunrise: LocalTime?,
    val morningGoldenHourEnd: LocalTime?,
    val solarNoon: LocalTime,
    val maxElevationDeg: Double,
    val eveningGoldenHourStart: LocalTime?,
    val sunset: LocalTime?,
    val eveningGoldenHourEnd: LocalTime?,
    val eveningBlueHourEnd: LocalTime?,
)

/**
 * Calculadora solar 100 % offline basada en las ecuaciones NOAA (precisión ~1 min / ~0.1°).
 * Módulo Kotlin/JVM puro sin dependencias Android ni de red.
 */
object SolarCalculator {
    private val compassLabels = arrayOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")

    fun solarPosition(
        instant: Instant,
        latDeg: Double,
        lonDeg: Double,
    ): SolarPosition {
        require(latDeg in -90.0..90.0) { "latDeg fuera de [-90, 90]: $latDeg" }
        require(lonDeg in -180.0..180.0) { "lonDeg fuera de [-180, 180]: $lonDeg" }

        val jd = julianDay(instant)
        val t = julianCentury(jd)
        val eqTimeMin = equationOfTimeMinutes(t)
        val declDeg = sunDeclinationDeg(t)

        val utcMinutes = (jd + 0.5 - floor(jd + 0.5)) * 1440.0
        val trueSolarTime = normalizeRange(utcMinutes + eqTimeMin + 4.0 * lonDeg, 1440.0)
        val hourAngleDeg = if (trueSolarTime / 4.0 < 0.0) {
            trueSolarTime / 4.0 + 180.0
        } else {
            trueSolarTime / 4.0 - 180.0
        }

        val latRad = Math.toRadians(latDeg)
        val declRad = Math.toRadians(declDeg)
        val haRad = Math.toRadians(hourAngleDeg)

        val cosZenith = (sin(latRad) * sin(declRad) + cos(latRad) * cos(declRad) * cos(haRad))
            .coerceIn(-1.0, 1.0)
        val zenithRad = acos(cosZenith)
        val zenithDeg = Math.toDegrees(zenithRad)
        val rawElevationDeg = 90.0 - zenithDeg
        val elevationDeg = rawElevationDeg + atmosphericRefractionDeg(rawElevationDeg)

        val denom = cos(latRad) * sin(zenithRad)
        val azimuthDeg = if (abs(denom) < 1e-9) {
            if (latDeg >= 0.0) 180.0 else 0.0
        } else {
            val cosAz = ((sin(latRad) * cosZenith - sin(declRad)) / denom).coerceIn(-1.0, 1.0)
            val az = Math.toDegrees(acos(cosAz))
            if (hourAngleDeg > 0.0) {
                normalizeRange(az + 180.0, 360.0)
            } else {
                normalizeRange(540.0 - az, 360.0)
            }
        }

        val compassIdx = (normalizeRange(azimuthDeg + 22.5, 360.0) / 45.0).toInt() % 8
        val phase = classifyPhase(elevationDeg)
        val shadowRatio = if (elevationDeg > 0.5) {
            1.0 / tan(Math.toRadians(elevationDeg))
        } else {
            null
        }

        return SolarPosition(
            elevationDeg = elevationDeg,
            azimuthDeg = azimuthDeg,
            compass8 = compassLabels[compassIdx],
            phase = phase,
            shadowRatio = shadowRatio,
        )
    }

    fun dailySchedule(
        date: LocalDate,
        latDeg: Double,
        lonDeg: Double,
        zoneId: ZoneId,
    ): DailySunSchedule {
        require(latDeg in -90.0..90.0) { "latDeg fuera de [-90, 90]: $latDeg" }
        require(lonDeg in -180.0..180.0) { "lonDeg fuera de [-180, 180]: $lonDeg" }

        val startOfDayUtc = date.atStartOfDay(ZoneOffset.UTC).toInstant()
        val initialT = julianCentury(julianDay(startOfDayUtc) + 0.5)
        val noonUtcMin = 720.0 - 4.0 * lonDeg - equationOfTimeMinutes(initialT)
        val noonInstant = startOfDayUtc.plusSeconds((noonUtcMin * 60.0).toLong())
        val noonT = julianCentury(julianDay(noonInstant))
        val refinedNoonUtcMin = 720.0 - 4.0 * lonDeg - equationOfTimeMinutes(noonT)
        val refinedNoonInstant = startOfDayUtc.plusSeconds((refinedNoonUtcMin * 60.0).toLong())
        val solarNoon = refinedNoonInstant.atZone(zoneId).toLocalTime()
        val maxElevationDeg = solarPosition(refinedNoonInstant, latDeg, lonDeg).elevationDeg

        fun eventAt(targetElevDeg: Double, morning: Boolean): LocalTime? {
            val latRad = Math.toRadians(latDeg)
            val declRad = Math.toRadians(sunDeclinationDeg(noonT))
            val elevRad = Math.toRadians(targetElevDeg)
            val denom = cos(latRad) * cos(declRad)
            if (abs(denom) < 1e-9) return null
            val cosHa = (sin(elevRad) - sin(latRad) * sin(declRad)) / denom
            if (cosHa < -1.0 || cosHa > 1.0) return null
            val haDeg = Math.toDegrees(acos(cosHa))
            val eqTime = equationOfTimeMinutes(noonT)
            val eventUtcMin = if (morning) {
                720.0 - 4.0 * (lonDeg + haDeg) - eqTime
            } else {
                720.0 - 4.0 * (lonDeg - haDeg) - eqTime
            }
            return startOfDayUtc
                .plusSeconds((eventUtcMin * 60.0).toLong())
                .atZone(zoneId)
                .toLocalTime()
        }

        return DailySunSchedule(
            date = date,
            morningBlueHourStart = eventAt(-6.0, morning = true),
            morningGoldenHourStart = eventAt(-4.0, morning = true),
            sunrise = eventAt(-0.833, morning = true),
            morningGoldenHourEnd = eventAt(6.0, morning = true),
            solarNoon = solarNoon,
            maxElevationDeg = maxElevationDeg,
            eveningGoldenHourStart = eventAt(6.0, morning = false),
            sunset = eventAt(-0.833, morning = false),
            eveningGoldenHourEnd = eventAt(-4.0, morning = false),
            eveningBlueHourEnd = eventAt(-6.0, morning = false),
        )
    }

    private fun classifyPhase(elevationDeg: Double): LightPhase = when {
        elevationDeg >= 6.0 -> LightPhase.DAYLIGHT
        elevationDeg >= -4.0 -> LightPhase.GOLDEN_HOUR
        elevationDeg >= -6.0 -> LightPhase.BLUE_HOUR
        elevationDeg >= -12.0 -> LightPhase.NAUTICAL_TWILIGHT
        elevationDeg >= -18.0 -> LightPhase.ASTRONOMICAL_TWILIGHT
        else -> LightPhase.NIGHT
    }

    private fun julianDay(instant: Instant): Double =
        instant.toEpochMilli() / 86_400_000.0 + 2440587.5

    private fun julianCentury(jd: Double): Double = (jd - 2451545.0) / 36525.0

    private fun geomMeanLongSunDeg(t: Double): Double =
        normalizeRange(280.46646 + t * (36000.76983 + 0.0003032 * t), 360.0)

    private fun geomMeanAnomalySunDeg(t: Double): Double =
        357.52911 + t * (35999.05029 - 0.0001537 * t)

    private fun eccentEarthOrbit(t: Double): Double =
        0.016708634 - t * (0.000042037 + 0.0000001267 * t)

    private fun sunEqOfCenterDeg(t: Double): Double {
        val m = Math.toRadians(geomMeanAnomalySunDeg(t))
        return sin(m) * (1.914602 - t * (0.004817 + 0.000014 * t)) +
            sin(2.0 * m) * (0.019993 - 0.000101 * t) +
            sin(3.0 * m) * 0.000289
    }

    private fun sunAppLongDeg(t: Double): Double {
        val trueLong = geomMeanLongSunDeg(t) + sunEqOfCenterDeg(t)
        val omega = Math.toRadians(125.04 - 1934.136 * t)
        return trueLong - 0.00569 - 0.00478 * sin(omega)
    }

    private fun meanObliqEclipticDeg(t: Double): Double {
        val seconds = 21.448 - t * (46.8150 + t * (0.00059 - t * 0.001813))
        return 23.0 + (26.0 + seconds / 60.0) / 60.0
    }

    private fun obliqCorrDeg(t: Double): Double {
        val omega = Math.toRadians(125.04 - 1934.136 * t)
        return meanObliqEclipticDeg(t) + 0.00256 * cos(omega)
    }

    private fun sunDeclinationDeg(t: Double): Double {
        val obliqRad = Math.toRadians(obliqCorrDeg(t))
        val lambdaRad = Math.toRadians(sunAppLongDeg(t))
        return Math.toDegrees(asin((sin(obliqRad) * sin(lambdaRad)).coerceIn(-1.0, 1.0)))
    }

    private fun equationOfTimeMinutes(t: Double): Double {
        val eps = Math.toRadians(obliqCorrDeg(t))
        val l0 = Math.toRadians(geomMeanLongSunDeg(t))
        val e = eccentEarthOrbit(t)
        val m = Math.toRadians(geomMeanAnomalySunDeg(t))
        val halfTan = tan(eps / 2.0)
        val y = halfTan * halfTan
        val eTimeRad = y * sin(2.0 * l0) -
            2.0 * e * sin(m) +
            4.0 * e * y * sin(m) * cos(2.0 * l0) -
            0.5 * y * y * sin(4.0 * l0) -
            1.25 * e * e * sin(2.0 * m)
        return 4.0 * Math.toDegrees(eTimeRad)
    }

    private fun atmosphericRefractionDeg(elevDeg: Double): Double {
        if (elevDeg > 85.0) return 0.0
        val te = tan(Math.toRadians(elevDeg))
        val arcSec = when {
            elevDeg > 5.0 ->
                58.1 / te - 0.07 / (te * te * te) + 0.000086 / (te * te * te * te * te)
            elevDeg > -0.575 ->
                1735.0 + elevDeg * (-518.2 + elevDeg * (103.4 + elevDeg * (-12.79 + elevDeg * 0.711)))
            else -> -20.774 / te
        }
        return (arcSec / 3600.0).coerceIn(-0.5, 1.0)
    }

    private fun normalizeRange(value: Double, mod: Double): Double {
        val r = value % mod
        return if (r < 0.0) r + mod else r
    }
}
