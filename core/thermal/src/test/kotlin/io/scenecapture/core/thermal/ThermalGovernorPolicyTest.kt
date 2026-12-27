package io.scenecapture.core.thermal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThermalGovernorPolicyTest {
    @Test
    fun `sube inmediatamente y aplica histeresis de 30s al enfriar`() {
        val policy = ThermalGovernorPolicy()

        val nominal = policy.evaluate(ThermalLevel.NOMINAL, thermalHeadroom = null, powerSaveActive = false, nowMs = 0L)
        assertEquals(ThermalLevel.NOMINAL, nominal.level)
        assertEquals(30, nominal.targetFpsMax)
        assertTrue(nominal.allowGpuOverlays)
        assertTrue(nominal.allowBokehPreview)
        assertEquals(5, nominal.analysisMaxFps)
        assertFalse(nominal.pauseCamera)

        val light = policy.evaluate(ThermalLevel.LIGHT, thermalHeadroom = null, powerSaveActive = false, nowMs = 500L)
        assertEquals(ThermalLevel.LIGHT, light.level)
        assertTrue(light.allowGpuOverlays)
        assertTrue(light.allowBokehPreview)
        assertEquals(3, light.analysisMaxFps)

        val moderate = policy.evaluate(ThermalLevel.MODERATE, thermalHeadroom = null, powerSaveActive = false, nowMs = 1_000L)
        assertEquals(ThermalLevel.MODERATE, moderate.level)
        assertEquals(24, moderate.targetFpsMax)
        assertEquals(1280, moderate.maxPreviewWidth)
        assertTrue(moderate.allowGpuOverlays)
        assertTrue(moderate.allowBokehPreview)
        assertEquals(2, moderate.analysisMaxFps)

        val severe = policy.evaluate(ThermalLevel.SEVERE, thermalHeadroom = null, powerSaveActive = false, nowMs = 1_500L)
        assertEquals(ThermalLevel.SEVERE, severe.level)
        assertFalse(severe.allowGpuOverlays)
        assertFalse(severe.allowBokehPreview)
        assertEquals(0, severe.analysisMaxFps)
        assertFalse(severe.pauseCamera)

        val critical = policy.evaluate(ThermalLevel.CRITICAL, thermalHeadroom = null, powerSaveActive = false, nowMs = 2_000L)
        assertEquals(ThermalLevel.CRITICAL, critical.level)
        assertFalse(critical.allowGpuOverlays)
        assertFalse(critical.allowBokehPreview)
        assertEquals(0, critical.analysisMaxFps)
        assertTrue(critical.pauseCamera)

        // A los 10 s de enfriar debe seguir en CRITICAL por histéresis
        val stillHot = policy.evaluate(ThermalLevel.NOMINAL, thermalHeadroom = null, powerSaveActive = false, nowMs = 12_000L)
        assertEquals(ThermalLevel.CRITICAL, stillHot.level)
        assertTrue(stillHot.pauseCamera)

        // A los 30.5 s ya desciende limpiamente
        val cooled = policy.evaluate(ThermalLevel.NOMINAL, thermalHeadroom = null, powerSaveActive = false, nowMs = 32_500L)
        assertEquals(ThermalLevel.NOMINAL, cooled.level)
        assertFalse(cooled.pauseCamera)
        assertTrue(cooled.allowGpuOverlays)
        assertEquals(5, cooled.analysisMaxFps)
        assertEquals(30, cooled.targetFpsMax)
    }

    @Test
    fun `headroom alto eleva a light y ahorro de bateria limita fps`() {
        val policy = ThermalGovernorPolicy()
        val budget = policy.evaluate(ThermalLevel.NOMINAL, thermalHeadroom = 0.90f, powerSaveActive = true, nowMs = 0L)
        assertEquals(ThermalLevel.LIGHT, budget.level)
        assertEquals(24, budget.targetFpsMax)
        assertTrue(budget.powerSaveActive)
        assertTrue(budget.allowGpuOverlays)
        assertTrue(budget.allowBokehPreview)
        assertEquals(2, budget.analysisMaxFps)
        assertFalse(budget.pauseCamera)

        val moderatePowerSave = ThermalBudget.forLevel(ThermalLevel.MODERATE, powerSaveActive = true)
        assertTrue(moderatePowerSave.allowGpuOverlays)
        assertFalse(moderatePowerSave.allowBokehPreview)
    }
}
