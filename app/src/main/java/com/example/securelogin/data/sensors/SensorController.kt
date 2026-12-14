package com.example.securelogin.data.sensors

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import com.example.securelogin.domain.challenge.ProximityVerifier
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlin.math.asin
import kotlin.math.sqrt

/**
 * Hardware sensors as cold flows: the listener is registered when collection starts and
 * unregistered when it stops. A null return means the sensor does not exist on this device.
 */
class SensorController(context: Context) {
    private val manager = context.getSystemService(SensorManager::class.java)

    /** Emits true while something is near the proximity sensor. */
    fun proximity(): Flow<Boolean>? {
        val sensor = manager.getDefaultSensor(Sensor.TYPE_PROXIMITY) ?: return null
        return sensor.events { ProximityVerifier.isCovered(it.values[0], sensor.maximumRange) }
    }

    /** Emits once per detected step. Needs ACTIVITY_RECOGNITION on API 29+. */
    fun steps(): Flow<Unit>? {
        val sensor = manager.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR) ?: return null
        return sensor.events(SensorManager.SENSOR_DELAY_FASTEST) { }
    }

    /**
     * Left/right tilt in degrees: positive when the right edge goes down (clockwise as the user
     * sees it). Prefers the gyro-fused rotation vector, falls back to gravity / accelerometer.
     * Computed as the elevation of the device's x-axis, so it works held upright or flat.
     */
    fun tilt(): Flow<Float>? {
        val rotationVector = manager.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
            ?: manager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        if (rotationVector != null) {
            val matrix = FloatArray(9)
            return rotationVector.events {
                SensorManager.getRotationMatrixFromVector(matrix, it.values)
                // matrix[6] = world "up" expressed on the device x-axis.
                elevationDegrees(matrix[6], 1f)
            }
        }
        val gravity = manager.getDefaultSensor(Sensor.TYPE_GRAVITY)
            ?: manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            ?: return null
        return gravity.events { e ->
            val (x, y, z) = e.values
            elevationDegrees(x, sqrt(x * x + y * y + z * z))
        }
    }

    private fun elevationDegrees(upOnX: Float, norm: Float): Float {
        if (norm == 0f) return 0f
        return Math.toDegrees(asin((-upOnX / norm).coerceIn(-1f, 1f).toDouble())).toFloat()
    }

    private fun <T> Sensor.events(
        rate: Int = SensorManager.SENSOR_DELAY_GAME,
        map: (SensorEvent) -> T,
    ): Flow<T> = callbackFlow {
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                trySend(map(event))
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        manager.registerListener(listener, this@events, rate)
        awaitClose { manager.unregisterListener(listener) }
    }
}
