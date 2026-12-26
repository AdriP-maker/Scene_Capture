package io.scenecapture.core.astro

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

class SolarCalculatorTest {
    @Test
    fun `ciudad de panama orden cronologico y acimut este a oeste`() {
        val zone = ZoneId.of("America/Panama")
        val date = LocalDate.of(2026, 6, 21)
        val schedule = SolarCalculator.dailySchedule(date, 8.9824, -79.5199, zone)

        val blueAm = schedule.morningBlueHourStart!!
        val goldAmStart = schedule.morningGoldenHourStart!!
        val sunrise = schedule.sunrise!!
        val goldAmEnd = schedule.morningGoldenHourEnd!!
        val noon = schedule.solarNoon
        val goldPmStart = schedule.eveningGoldenHourStart!!
        val sunset = schedule.sunset!!
        val goldPmEnd = schedule.eveningGoldenHourEnd!!
        val bluePmEnd = schedule.eveningBlueHourEnd!!

        assertTrue(blueAm < goldAmStart)
        assertTrue(goldAmStart < sunrise)
        assertTrue(sunrise < goldAmEnd)
        assertTrue(goldAmEnd < noon)
        assertTrue(noon < goldPmStart)
        assertTrue(goldPmStart < sunset)
        assertTrue(sunset < goldPmEnd)
        assertTrue(goldPmEnd < bluePmEnd)

        val morningPos = SolarCalculator.solarPosition(
            date.atTime(LocalTime.of(8, 0)).atZone(zone).toInstant(),
            8.9824,
            -79.5199,
        )
        val eveningPos = SolarCalculator.solarPosition(
            date.atTime(LocalTime.of(17, 0)).atZone(zone).toInstant(),
            8.9824,
            -79.5199,
        )
        assertTrue("Mañana debe estar hacia el Este (<180°): ${morningPos.azimuthDeg}", morningPos.azimuthDeg < 180.0)
        assertTrue("Tarde debe estar hacia el Oeste (>180°): ${eveningPos.azimuthDeg}", eveningPos.azimuthDeg > 180.0)
        assertNotNull(morningPos.shadowRatio)
    }

    @Test
    fun `madrid solsticio de verano elevacion maxima 73 grados`() {
        val zone = ZoneId.of("Europe/Madrid")
        val schedule = SolarCalculator.dailySchedule(LocalDate.of(2026, 6, 21), 40.4168, -3.7038, zone)
        // 90 - 40.42 + 23.44 ≈ 73.02°
        assertEquals(73.0, schedule.maxElevationDeg, 0.4)
    }

    @Test
    fun `latitudes polares manejan sol de medianoche y noche polar sin NaN`() {
        val zone = ZoneId.of("Europe/Oslo")
        val summer = SolarCalculator.dailySchedule(LocalDate.of(2026, 6, 21), 69.6492, 18.9553, zone)
        assertNull(summer.sunrise)
        assertNull(summer.sunset)
        assertFalse(summer.maxElevationDeg.isNaN())
        assertTrue(summer.maxElevationDeg > 40.0)

        val winter = SolarCalculator.dailySchedule(LocalDate.of(2026, 12, 21), 69.6492, 18.9553, zone)
        assertNull(winter.sunrise)
        assertNull(winter.sunset)
        assertFalse(winter.maxElevationDeg.isNaN())
        assertTrue(winter.maxElevationDeg < 0.0)
    }
}
