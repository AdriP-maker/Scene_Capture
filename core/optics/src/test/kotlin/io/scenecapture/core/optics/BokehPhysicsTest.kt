package io.scenecapture.core.optics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BokehPhysicsTest {
    @Test
    fun `apertura mas abierta produce mayor disco y blurStrength que f16`() {
        val wide = BokehPhysics.compute(
            focalMm = 50.0,
            aperture = 1.4,
            sensorWidthMm = 36.0,
            cocMm = 0.03,
            focusDistanceM = 2.0,
        )
        val stopped = BokehPhysics.compute(
            focalMm = 50.0,
            aperture = 16.0,
            sensorWidthMm = 36.0,
            cocMm = 0.03,
            focusDistanceM = 2.0,
        )
        assertTrue(wide.blurDiskMm > stopped.blurDiskMm)
        assertTrue(wide.blurStrength > stopped.blurStrength)
        assertTrue(wide.cocRatio > stopped.cocRatio)
    }

    @Test
    fun `focal mas larga incrementa el disco de desenfoque`() {
        val shortFocal = BokehPhysics.compute(
            focalMm = 24.0,
            aperture = 2.8,
            sensorWidthMm = 36.0,
            cocMm = 0.03,
            focusDistanceM = 3.0,
        )
        val longFocal = BokehPhysics.compute(
            focalMm = 85.0,
            aperture = 2.8,
            sensorWidthMm = 36.0,
            cocMm = 0.03,
            focusDistanceM = 3.0,
        )
        assertTrue(longFocal.blurDiskMm > shortFocal.blurDiskMm)
    }

    @Test
    fun `anamorfico 2x reduce anamorphicScaleX a 0_5`() {
        val params = BokehPhysics.compute(
            focalMm = 50.0,
            aperture = 2.0,
            sensorWidthMm = 36.0,
            cocMm = 0.03,
            focusDistanceM = 2.0,
            anamorphicSqueeze = 2.0,
        )
        assertEquals(0.5f, params.anamorphicScaleX, 0.0001f)
    }

    @Test
    fun `propaga coordenadas de toque y ROI acotado`() {
        val params = BokehPhysics.compute(
            focalMm = 50.0,
            aperture = 2.8,
            sensorWidthMm = 22.3,
            cocMm = 0.019,
            focusDistanceM = 2.0,
            focusCenterX = 0.72f,
            focusCenterY = 0.34f,
            roiWidthNorm = 0.5f,
            roiHeightNorm = 0.2f,
        )
        assertEquals(0.72f, params.focusCenterX, 0.0001f)
        assertEquals(0.34f, params.focusCenterY, 0.0001f)
        assertEquals(0.25f, params.focusRadiusX, 0.0001f)
        assertEquals(0.18f, params.focusRadiusY, 0.0001f)
    }
}
