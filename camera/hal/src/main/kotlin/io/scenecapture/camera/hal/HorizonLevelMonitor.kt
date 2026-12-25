package io.scenecapture.camera.hal

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.sqrt

/** Lectura filtrada del horizonte electrónico. */
data class LevelReading(
    val rollDeg: Float = 0f,
    val pitchDeg: Float = 0f,
    val available: Boolean = false,
) {
    val isLevel: Boolean get() = available && abs(rollDeg) <= 0.5f
}

/**
 * Nivel electrónico usando `TYPE_GAME_ROTATION_VECTOR` (sin deriva magnética)
 * con respaldo a `TYPE_ACCELEROMETER`. Se activa en `ON_RESUME` y se detiene en `ON_PAUSE`.
 */
class HorizonLevelMonitor(context: Context) : SensorEventListener {
    private val sensorManager =
        context.applicationContext.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val rotationSensor: Sensor? =
        sensorManager.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
    private val accelSensor: Sensor? =
        sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    private val rotationMatrix = FloatArray(9)
    private val orientation = FloatArray(3)
    private var smoothRoll = 0f
    private var smoothPitch = 0f
    private var lastEmittedRoll = Float.NaN
    private var lastEmittedPitch = Float.NaN
    private var registered = false

    private val _reading = MutableStateFlow(
        LevelReading(available = rotationSensor != null || accelSensor != null)
    )
    val reading: StateFlow<LevelReading> = _reading.asStateFlow()

    fun start() {
        if (registered) return
        val sensor = rotationSensor ?: accelSensor ?: return
        sensorManager.registerListener(this, sensor, SensorManager.SENSOR_DELAY_UI)
        registered = true
    }

    fun stop() {
        if (!registered) return
        sensorManager.unregisterListener(this)
        lastEmittedRoll = Float.NaN
        lastEmittedPitch = Float.NaN
        registered = false
    }

    override fun onSensorChanged(event: SensorEvent) {
        val rawRoll: Float
        val rawPitch: Float
        when (event.sensor.type) {
            Sensor.TYPE_GAME_ROTATION_VECTOR -> {
                SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                SensorManager.getOrientation(rotationMatrix, orientation)
                rawPitch = Math.toDegrees(orientation[1].toDouble()).toFloat()
                rawRoll = Math.toDegrees(orientation[2].toDouble()).toFloat()
            }

            Sensor.TYPE_ACCELEROMETER -> {
                val ax = event.values[0]
                val ay = event.values[1]
                val az = event.values[2]
                rawRoll = Math.toDegrees(atan2(ax.toDouble(), ay.toDouble())).toFloat()
                rawPitch = Math.toDegrees(
                    atan2(az.toDouble(), sqrt((ax * ax + ay * ay).toDouble()))
                ).toFloat()
            }

            else -> return
        }

        // Filtro paso-bajo suave (alpha = 0.18)
        smoothRoll += 0.18f * (rawRoll - smoothRoll)
        smoothPitch += 0.18f * (rawPitch - smoothPitch)
        if (
            lastEmittedRoll.isNaN() ||
            abs(smoothRoll - lastEmittedRoll) >= 0.1f ||
            abs(smoothPitch - lastEmittedPitch) >= 0.1f
        ) {
            lastEmittedRoll = smoothRoll
            lastEmittedPitch = smoothPitch
            _reading.value = LevelReading(
                rollDeg = smoothRoll,
                pitchDeg = smoothPitch,
                available = true,
            )
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
