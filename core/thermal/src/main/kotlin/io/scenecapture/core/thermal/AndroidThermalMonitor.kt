package io.scenecapture.core.thermal

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Monitor térmico Android basado en `PowerManager.addThermalStatusListener` (API 29+),
 * `getThermalHeadroom(10)` (API 30+) y `isPowerSaveMode`.
 */
class AndroidThermalMonitor(context: Context) {
    private val appContext = context.applicationContext
    private val powerManager = appContext.getSystemService(Context.POWER_SERVICE) as PowerManager
    private val policy = ThermalGovernorPolicy()

    private val _budget = MutableStateFlow(readCurrentBudget(ThermalLevel.NOMINAL))
    val budget: StateFlow<ThermalBudget> = _budget.asStateFlow()

    private var registered = false

    private val statusListener = PowerManager.OnThermalStatusChangedListener { status ->
        _budget.value = readCurrentBudget(mapOsStatus(status))
    }

    private val powerSaveReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == PowerManager.ACTION_POWER_SAVE_MODE_CHANGED) {
                refresh()
            }
        }
    }

    fun start() {
        if (registered) return
        _budget.value = readCurrentBudget(mapOsStatus(powerManager.currentThermalStatus))
        powerManager.addThermalStatusListener(statusListener)
        ContextCompat.registerReceiver(
            appContext,
            powerSaveReceiver,
            IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        registered = true
    }

    fun stop() {
        if (!registered) return
        try {
            powerManager.removeThermalStatusListener(statusListener)
        } catch (_: IllegalArgumentException) {
            // Ya había sido eliminado por el sistema.
        }
        runCatching { appContext.unregisterReceiver(powerSaveReceiver) }
        registered = false
    }

    fun refresh() {
        _budget.value = readCurrentBudget(mapOsStatus(powerManager.currentThermalStatus))
    }

    fun forceResumeIfCooled() {
        val osLevel = mapOsStatus(powerManager.currentThermalStatus)
        _budget.value = policy.forceResumeFromCritical(
            osThermalLevel = osLevel,
            powerSaveActive = powerManager.isPowerSaveMode,
            nowMs = SystemClock.elapsedRealtime(),
        )
    }

    private fun readCurrentBudget(osLevel: ThermalLevel): ThermalBudget {
        val headroom = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                powerManager.getThermalHeadroom(10).takeIf { !it.isNaN() && it >= 0f }
            } catch (_: Exception) {
                null
            }
        } else {
            null
        }
        return policy.evaluate(
            osThermalLevel = osLevel,
            thermalHeadroom = headroom,
            powerSaveActive = powerManager.isPowerSaveMode,
            nowMs = SystemClock.elapsedRealtime(),
        )
    }

    private fun mapOsStatus(status: Int): ThermalLevel = when (status) {
        PowerManager.THERMAL_STATUS_NONE -> ThermalLevel.NOMINAL
        PowerManager.THERMAL_STATUS_LIGHT -> ThermalLevel.LIGHT
        PowerManager.THERMAL_STATUS_MODERATE -> ThermalLevel.MODERATE
        PowerManager.THERMAL_STATUS_SEVERE -> ThermalLevel.SEVERE
        PowerManager.THERMAL_STATUS_CRITICAL,
        PowerManager.THERMAL_STATUS_EMERGENCY,
        PowerManager.THERMAL_STATUS_SHUTDOWN,
        -> ThermalLevel.CRITICAL
        else -> ThermalLevel.NOMINAL
    }
}
