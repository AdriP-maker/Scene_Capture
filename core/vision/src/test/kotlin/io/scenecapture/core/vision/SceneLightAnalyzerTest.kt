package io.scenecapture.core.vision

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SceneLightAnalyzerTest {
    private fun createFrame(width: Int, height: Int, pixel: (x: Int, y: Int) -> Int): ByteArray {
        val data = ByteArray(width * height)
        for (y in 0 until height) {
            for (x in 0 until width) {
                data[y * width + x] = pixel(x, y).coerceIn(0, 255).toByte()
            }
        }
        return data
    }

    @Test
    fun uniformMidGrayIsSoftFrontEvenWithUniformBalance() {
        val frame = createFrame(120, 90) { _, _ -> 128 }
        val result = SceneLightAnalyzer.analyzeYPlane(frame, 120, 90, 120, rotationCwDeg = 0)

        assertEquals(32, result.histogram32.size)
        assertEquals(100, result.histogram32.maxOrNull())
        assertEquals(128f, result.meanLuma, 0.5f)
        assertEquals(0f, result.highlightClipPct, 0.01f)
        assertEquals(0f, result.shadowCrushPct, 0.01f)
        assertEquals(LightingDirection.FRONT_EVEN, result.lightingDirection)
        assertEquals(LightingQuality.SOFT_EVEN, result.lightingQuality)
        assertEquals(FramingBalance.UNIFORM, result.framingBalance)
        assertNull(result.subjectRoi)
    }

    @Test
    fun directionalLightHandlesRotation90CwCorrectly() {
        // Borde izquierdo (en espacio sensor) brillante, derecho oscuro
        val frame = createFrame(120, 90) { x, _ -> if (x < 60) 200 else 60 }

        val upright0 = SceneLightAnalyzer.analyzeYPlane(frame, 120, 90, 120, rotationCwDeg = 0)
        assertEquals(LightingDirection.LEFT_SIDE, upright0.lightingDirection)

        // Al rotar 90° en sentido horario, el lado izquierdo del sensor pasa arriba (TOP_DOWN)
        val upright90 = SceneLightAnalyzer.analyzeYPlane(frame, 120, 90, 120, rotationCwDeg = 90)
        assertEquals(LightingDirection.TOP_DOWN, upright90.lightingDirection)

        // Al rotar 180°, el lado izquierdo pasa a la derecha (RIGHT_SIDE)
        val upright180 = SceneLightAnalyzer.analyzeYPlane(frame, 120, 90, 120, rotationCwDeg = 180)
        assertEquals(LightingDirection.RIGHT_SIDE, upright180.lightingDirection)
    }

    @Test
    fun backlitClippedBorderDetectsBacklitAndClippedHighlights() {
        val frame = createFrame(120, 90) { x, y ->
            val inCenter = x in 40..79 && y in 30..59
            if (inCenter) 70 else 250
        }
        val result = SceneLightAnalyzer.analyzeYPlane(frame, 120, 90, 120)

        assertEquals(LightingDirection.BACKLIT, result.lightingDirection)
        assertEquals(LightingQuality.CLIPPED_HIGHLIGHTS, result.lightingQuality)
        assertTrue(result.highlightClipPct > 50f)
    }

    @Test
    fun lowKeyDarkFrameDetectsLowKeyAndUnderexposed() {
        val frame = createFrame(120, 90) { x, _ -> if (x % 4 == 0) 25 else 8 }
        val result = SceneLightAnalyzer.analyzeYPlane(frame, 120, 90, 120)

        assertEquals(LightingDirection.LOW_KEY, result.lightingDirection)
        assertEquals(LightingQuality.UNDEREXPOSED, result.lightingQuality)
        assertTrue(result.shadowCrushPct > 50f)
    }

    @Test
    fun highContrastSubjectOnLeftThirdProducesLeftRoi() {
        val frame = createFrame(160, 120) { x, y ->
            val inSubject = x in 20..44 && y in 36..84
            if (inSubject && ((x + y) % 2 == 0)) 230 else if (inSubject) 20 else 110
        }
        val result = SceneLightAnalyzer.analyzeYPlane(frame, 160, 120, 160)

        assertEquals(FramingBalance.RULE_OF_THIRDS_LEFT, result.framingBalance)
        assertNotNull(result.subjectRoi)
        val roi = result.subjectRoi!!
        assertTrue("ROI should sit on left half: $roi", roi.right <= 0.55f)
        assertTrue("ROI confidence should be positive: ${roi.confidence}", roi.confidence > 0.2f)
    }

    @Test
    fun respectsRowStrideGreaterThanWidth() {
        val width = 80
        val height = 60
        val stride = 96
        val buf = ByteArray(stride * height)
        for (y in 0 until height) {
            for (x in 0 until width) {
                buf[y * stride + x] = 180.toByte()
            }
            for (x in width until stride) {
                buf[y * stride + x] = 0
            }
        }
        val result = SceneLightAnalyzer.analyzeYPlane(buf, width, height, stride)
        assertEquals(180f, result.meanLuma, 0.5f)
        assertEquals(0f, result.shadowCrushPct, 0.01f)
    }
}
