package io.scenecapture.camera.hal

import io.scenecapture.core.optics.Fov
import io.scenecapture.core.optics.FrameMappingResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PhysicalLensSelectorTest {
    private fun fakeLens(id: String, focalMm: Float, sensorW: Float, sensorH: Float) = PhysicalLensInfo(
        logicalCameraId = "0",
        physicalCameraId = id,
        isLogicalMultiCameraChild = true,
        facingBack = true,
        focalLengthsMm = listOf(focalMm),
        activeSensorWidthMm = sensorW,
        activeSensorHeightMm = sensorH,
        apertures = listOf(1.8f),
        minFocusDiopters = 10f,
        focusCalibration = FocusCalibrationState.APPROXIMATE,
        isoMin = 50,
        isoMax = 3200,
        exposureTimeMinNs = 100_000L,
        exposureTimeMaxNs = 1_000_000_000L,
        hardwareSupportTier = HardwareSupportTier.FULL,
        supportsManualSensor = true,
        supportsRaw = false,
        supportsDepthOutput = false,
        lockStrategy = PhysicalLockStrategy.PHYSICAL_STREAM_ON_LOGICAL,
        isDirectlyOpenable = false,
    )

    private val lenses = listOf(
        fakeLens("uw", 2.0f, 5.6f, 4.2f),     // ~109° H
        fakeLens("main", 6.9f, 9.8f, 7.4f),   // ~71° H
        fakeLens("tele", 18.0f, 5.6f, 4.2f),  // ~17.7° H
    )

    @Test
    fun `elige el lente de menor FOV que aun contenga el marco simulado`() {
        // Canon EOS R100 @ 18 mm APS-C (22.3x14.9) -> ~63.5° H
        val r100Wide = Fov.computeFov(22.3, 14.9, 18.0)
        val sel = PhysicalLensSelector.selectOptimalLens(lenses, r100Wide.horizontalDeg, r100Wide.verticalDeg)
        assertNotNull(sel)
        assertEquals("main", sel!!.lens.physicalCameraId)
        assertTrue(sel.mapping is FrameMappingResult.FitsInsideHardware)
        assertFalse(sel.isManuallyPinned)
    }

    @Test
    fun `elige el mas angular con HardwareFovExceeded si ningun lente alcanza`() {
        val ultraWideSim = Fov.computeFov(36.0, 24.0, 10.0) // ~122° H
        val sel = PhysicalLensSelector.selectOptimalLens(lenses, ultraWideSim.horizontalDeg, ultraWideSim.verticalDeg)
        assertNotNull(sel)
        assertEquals("uw", sel!!.lens.physicalCameraId)
        assertTrue(sel.mapping is FrameMappingResult.HardwareFovExceeded)
        val exceeded = sel.mapping as FrameMappingResult.HardwareFovExceeded
        assertTrue(exceeded.missingHorizontalDeg > 5.0)
    }

    @Test
    fun `respeta lente fijado manualmente`() {
        val sim = Fov.computeFov(22.3, 14.9, 45.0)
        val sel = PhysicalLensSelector.selectOptimalLens(
            lenses,
            sim.horizontalDeg,
            sim.verticalDeg,
            pinnedKey = "uw",
        )
        assertEquals("uw", sel!!.lens.physicalCameraId)
        assertTrue(sel.isManuallyPinned)
    }

    @Test
    fun `en vertical intercambia ejes del sensor y salta al ultra gran angular si main no cubre 18mm horizontal`() {
        val s23Like = listOf(
            fakeLens("uw", 2.2f, 5.6f, 4.2f),     // ~103.7° × 87.3° -> vertical: 87.3° H × 103.7° V
            fakeLens("main", 5.4f, 8.16f, 6.12f), // ~74.1° × 59.1° -> vertical: 59.1° H × 74.1° V
            fakeLens("tele", 7.0f, 3.65f, 2.74f), // ~29.2° × 22.1°
        )
        // Canon EOS R100 @ 18mm horizontal 3:2 (~63.6° H × 45.0° V)
        val r100Wide = Fov.computeFov(22.3, 14.9, 18.0)
        val sel = PhysicalLensSelector.selectOptimalLens(
            lenses = s23Like,
            simulatedHfovDeg = r100Wide.horizontalDeg,
            simulatedVfovDeg = r100Wide.verticalDeg,
            swapHardwareAxes = true,
        )
        assertNotNull(sel)
        assertEquals("uw", sel!!.lens.physicalCameraId)
        assertTrue(sel.mapping is FrameMappingResult.FitsInsideHardware)
    }
}
