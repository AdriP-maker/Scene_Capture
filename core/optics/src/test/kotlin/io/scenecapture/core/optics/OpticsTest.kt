package io.scenecapture.core.optics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OpticsTest {
    @Test
    fun `vector dof obligatorio 50mm f8 coc 0_03 s 5m`() {
        val metrics = Dof.computeDof(
            focalMm = 50.0,
            aperture = 8.0,
            cocMm = 0.03,
            focusDistanceMm = 5000.0,
        )
        // Tolerancia ±0.1 %
        assertEquals(10466.67, metrics.hyperfocalMm, 10466.67 * 0.001)
        assertEquals(3389.4, metrics.nearLimitMm, 3389.4 * 0.001)
        assertEquals(9527.4, metrics.farLimitMm, 9527.4 * 0.001)
        assertFalse(metrics.isInfiniteFar)
    }

    @Test
    fun `en o mas alla de la hiperfocal el limite lejano es infinito`() {
        val h = Dof.hyperfocalMm(focalMm = 35.0, aperture = 8.0, cocMm = 0.02)
        val atH = Dof.computeDof(focalMm = 35.0, aperture = 8.0, cocMm = 0.02, focusDistanceMm = h)
        assertEquals(Double.POSITIVE_INFINITY, atH.farLimitMm, 0.0)
        assertEquals(Double.POSITIVE_INFINITY, atH.totalDofMm, 0.0)
        assertTrue(atH.isInfiniteFar)
    }

    @Test
    fun `hfov 50mm sobre full frame 36mm y crop factors`() {
        val hfov = Fov.rectilinearFovDeg(dimensionMm = 36.0, effectiveFocalMm = 50.0)
        assertEquals(39.60, hfov, 0.05)

        val apscSony = Fov.cropFactor(23.5, 15.6)
        assertEquals(1.534, apscSony, 0.002)

        // Canon EOS R100 (22.3 × 14.9 mm)
        val r100Crop = Fov.cropFactor(22.3, 14.9)
        assertEquals(1.613, r100Crop, 0.002)
    }

    @Test
    fun `hardware fov exceeded reporta grados faltantes`() {
        val sim = Fov.computeFov(36.0, 24.0, 14.0) // ~104.25° H, ~81.2° V
        val phone = Fov.computeFov(36.0, 24.0, 26.0) // ~69.4° H, ~49.5° V
        val mapping = FrameMapping.mapSimulatedToHardwareFov(
            simulatedHfovDeg = sim.horizontalDeg,
            simulatedVfovDeg = sim.verticalDeg,
            hardwareHfovDeg = phone.horizontalDeg,
            hardwareVfovDeg = phone.verticalDeg,
        )
        assertTrue(mapping is FrameMappingResult.HardwareFovExceeded)
        val exceeded = mapping as FrameMappingResult.HardwareFovExceeded
        assertTrue(exceeded.widthRatio > 1.0)
        assertEquals(sim.horizontalDeg - phone.horizontalDeg, exceeded.missingHorizontalDeg, 0.01)
        assertEquals(sim.verticalDeg - phone.verticalDeg, exceeded.missingVerticalDeg, 0.01)
    }

    @Test
    fun `frame mapping cabe cuando el lente simulado es mas tele que el telefono`() {
        val sim = Fov.computeFov(22.3, 14.9, 45.0)
        val phone = Fov.computeFov(36.0, 24.0, 24.0)
        val mapping = FrameMapping.mapSimulatedToHardwareFov(
            simulatedHfovDeg = sim.horizontalDeg,
            simulatedVfovDeg = sim.verticalDeg,
            hardwareHfovDeg = phone.horizontalDeg,
            hardwareVfovDeg = phone.verticalDeg,
        )
        assertTrue(mapping is FrameMappingResult.FitsInsideHardware)
        assertTrue(mapping.widthRatio < 1.0)
    }

    @Test
    fun `speed booster 0_71x sobre 50mm f1_8`() {
        val eff = Equivalence.applyAdapter(focalMm = 50.0, fNumber = 1.8, adapterOpticalFactor = 0.71)
        assertEquals(35.5, eff.focalMm, 0.001)
        assertEquals(1.278, eff.aperture, 0.001)
    }

    @Test
    fun `difraccion detecta cuando disco de Airy supera CoC`() {
        // Canon EOS R100 CoC estándar ≈ 0.0179 mm
        val cocR100 = CircleOfConfusion.computeMm(22.3, 14.9, CocCriterion.STANDARD)
        assertFalse(Diffraction.isDiffractionLimited(aperture = 5.6, cocMm = cocR100))
        assertTrue(Diffraction.isDiffractionLimited(aperture = 22.0, cocMm = cocR100))
    }

    @Test
    fun `distancia sujeto y desenfoque de fondo`() {
        val d = SubjectDistance.distanceForSubjectHeightMm(
            focalMm = 50.0,
            realSubjectHeightMm = 1750.0,
            sensorImageHeightMm = 10.0,
        )
        assertEquals(8800.0, d, 0.01)

        val blur = Dof.backgroundBlurDiskMm(
            focalMm = 85.0,
            aperture = 1.8,
            subjectDistanceMm = 2000.0,
            backgroundDistanceMm = 10000.0,
        )
        assertTrue(blur > 1.5)
    }
}
