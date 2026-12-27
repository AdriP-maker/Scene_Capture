package io.scenecapture.core.exposure

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExposureTest {
    @Test
    fun `vectores obligatorios ev100 y post raw boost`() {
        val ev1 = Ev.computeEv100(aperture = 8.0, shutterSeconds = 1.0 / 125.0, isoSensitivity = 100)
        assertEquals(12.97, ev1, 0.01)

        val sunny16 = Ev.computeEv100(aperture = 16.0, shutterSeconds = 1.0 / 100.0, isoSensitivity = 100)
        assertEquals(14.64, sunny16, 0.01)

        val boosted = Ev.computeEv100(
            aperture = 8.0,
            shutterSeconds = 1.0 / 125.0,
            isoSensitivity = 100,
            postRawBoost = 200,
        )
        assertEquals(ev1 - 1.0, boosted, 1e-9)
    }

    @Test
    fun `solver respeta limites de la Canon EOS R100`() {
        val r100Limits = CameraExposureLimits(
            minIso = 100,
            maxIso = 12800,
            fastestShutterS = 0.00025, // 1/4000 s
            slowestShutterS = 30.0,
        )
        val rec = ExposureSolver.solve(
            ev100 = 13.0,
            mode = ExposureMode.AperturePriority(aperture = 5.6, targetIso = 100),
            limits = r100Limits,
        )
        assertEquals(100, rec.iso)
        assertEquals(5.6, rec.aperture, 0.001)
        assertTrue(rec.shutterSeconds in r100Limits.fastestShutterS..r100Limits.slowestShutterS)
        assertEquals(0.0, rec.outOfRangeEv, 0.25)

        val lowLight = ExposureSolver.solve(
            ev100 = 2.0,
            mode = ExposureMode.ProgramAuto(minAperture = 4.5, maxAperture = 32.0, equivalentFocalMm = 29.0),
            limits = r100Limits,
        )
        assertTrue(lowLight.iso in 100..12800)
        assertTrue(lowLight.shutterSeconds in r100Limits.fastestShutterS..r100Limits.slowestShutterS)
    }

    @Test
    fun `calibracion lineal recupera pendiente ordenada y r2 exactos`() {
        val samples = listOf(4.0, 6.5, 9.0, 12.0, 15.0).map { x ->
            CalibrationSample(phoneEv = x, referenceEv = 0.98 * x - 0.30)
        }
        val fit = Calibration.fitLinearCalibration(samples)
        assertEquals(0.98, fit.slope, 0.001)
        assertEquals(-0.30, fit.interceptEv, 0.001)
        assertEquals(1.0, fit.rSquared, 0.0001)
        assertEquals(5, fit.sampleCount)
        assertEquals(0.98 * 10.0 - 0.30 + 0.15, fit.apply(10.0, cameraIsoOffsetEv = 0.15), 1e-6)
    }

    @Test
    fun `aperturePriority con targetIso null usa Auto-ISO con regla de pulso`() {
        val limits = CameraExposureLimits(
            minIso = 100,
            maxIso = 12800,
            fastestShutterS = 0.00025,
            slowestShutterS = 30.0,
        )

        val bright = ExposureSolver.solve(
            ev100 = 14.0,
            mode = ExposureMode.AperturePriority(aperture = 4.5, targetIso = null, equivalentFocalMm = 29.0),
            limits = limits,
        )
        assertEquals(100, bright.iso)
        assertTrue(bright.shutterSeconds <= 1.0 / 250.0)

        val indoor = ExposureSolver.solve(
            ev100 = 4.5,
            mode = ExposureMode.AperturePriority(aperture = 4.5, targetIso = null, equivalentFocalMm = 29.0),
            limits = limits,
        )
        assertTrue("Expected ISO > 100 indoors, got ${indoor.iso}", indoor.iso > 100)
        assertTrue("Expected handheld shutter <= 1/25 s, got ${indoor.shutterSeconds}", indoor.shutterSeconds <= 1.0 / 25.0)

        val tele = ExposureSolver.solve(
            ev100 = 5.5,
            mode = ExposureMode.AperturePriority(aperture = 1.8, targetIso = null, equivalentFocalMm = 81.0),
            limits = limits,
        )
        assertTrue("Expected telephoto shutter <= 1/60 s, got ${tele.shutterSeconds}", tele.shutterSeconds <= 1.0 / 60.0)

        val extremeDark = ExposureSolver.solve(
            ev100 = -2.0,
            mode = ExposureMode.AperturePriority(aperture = 4.5, targetIso = null, equivalentFocalMm = 29.0),
            limits = limits,
        )
        assertEquals(12800, extremeDark.iso)
        assertTrue(extremeDark.shutterSeconds > 1.0 / 30.0)
    }
}
