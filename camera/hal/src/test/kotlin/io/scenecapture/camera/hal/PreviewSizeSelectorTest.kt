package io.scenecapture.camera.hal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PreviewSizeSelectorTest {
    @Test
    fun `prefiere 4_3 sobre 16_9 en sensor 4_3 respetando techo termico`() {
        val lens = PhysicalLensInfo(
            logicalCameraId = "0",
            physicalCameraId = "main",
            isLogicalMultiCameraChild = true,
            facingBack = true,
            focalLengthsMm = listOf(6.9f),
            activeSensorWidthMm = 9.8f,
            activeSensorHeightMm = 7.35f, // 4:3 exacto
            apertures = listOf(1.8f),
            minFocusDiopters = 10f,
            focusCalibration = FocusCalibrationState.CALIBRATED,
            isoMin = 50,
            isoMax = 3200,
            exposureTimeMinNs = 100_000L,
            exposureTimeMaxNs = 1_000_000_000L,
            hardwareSupportTier = HardwareSupportTier.LEVEL_3,
            supportsManualSensor = true,
            supportsRaw = true,
            supportsDepthOutput = false,
            lockStrategy = PhysicalLockStrategy.PHYSICAL_STREAM_ON_LOGICAL,
            isDirectlyOpenable = false,
        )
        val sizes = listOf(
            PreviewDimensions(3840, 2160), // sobre el techo
            PreviewDimensions(1920, 1080), // 16:9 (recorta altura)
            PreviewDimensions(1440, 1080), // 4:3 exacto <= 1920x1080
            PreviewDimensions(960, 720),   // 4:3 menor
        )
        val chosen = PreviewSizeSelector.chooseBestSize(sizes, lens, maxWidth = 1920, maxHeight = 1080)
        assertEquals(1440, chosen.width)
        assertEquals(1080, chosen.height)
        assertEquals(lens.hfovDeg, chosen.streamHfovDeg, 0.05)
        assertEquals(lens.vfovDeg, chosen.streamVfovDeg, 0.05)

        val thermalCapped = PreviewSizeSelector.chooseBestSize(sizes, lens, maxWidth = 1280, maxHeight = 720)
        assertTrue(thermalCapped.width <= 1280)
        assertEquals(960, thermalCapped.width)
    }
}
