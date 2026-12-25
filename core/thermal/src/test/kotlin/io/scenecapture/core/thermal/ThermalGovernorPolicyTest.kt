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
        assertFalse(nominal.pauseCamera)

        val moderate = policy.evaluate(ThermalLevel.MODERATE, thermalHeadroom = null, powerSaveActive = false, nowMs = 1_000L)
        assertEquals(ThermalLevel.MODERATE, moderate.level)
        assertEquals(24, moderate.targetFpsMax)
        assertEquals(1280, moderate.maxPreviewWidth)

        val critical = policy.evaluate(ThermalLevel.CRITICAL, thermalHeadroom = null, powerSaveActive = false, nowMs = 2_000L)
        assertEquals(ThermalLevel.CRITICAL, critical.level)
        assertTrue(critical.pauseCamera)

        // A los 10 s de enfriar debe seguir en CRITICAL por histéresis
        val stillHot = policy.evaluate(ThermalLevel.NOMINAL, thermalHeadroom = null, powerSaveActive = false, nowMs = 12_000L)
        assertEquals(ThermalLevel.CRITICAL, stillHot.level)
        assertTrue(stillHot.pauseCamera)

        // A los 30.5 s ya desciende limpiamente
        val cooled = policy.evaluate(ThermalLevel.NOMINAL, thermalHeadroom = null, powerSaveActive = false, nowMs = 32_500L)
        assertEquals(ThermalLevel.NOMINAL, cooled.level)
        assertFalse(cooled.pauseCamera)
        assertEquals(30, cooled.targetFpsMax)
    }

    @Test
    fun `headroom alto eleva a light y ahorro de bateria limita fps`() {
        val policy = ThermalGovernorPolicy()
        val budget = policy.evaluate(ThermalLevel.NOMINAL, thermalHeadroom = 0.90f, powerSaveActive = true, nowMs = 0L)
        assertEquals(ThermalLevel.LIGHT, budget.level)
        assertEquals(24, budget.targetFpsMax)
        assertTrue(budget.powerSaveActive)
        assertFalse(budget.pauseCamera)
    }
}
