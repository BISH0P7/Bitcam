package com.example.camera

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlin.math.abs
import kotlin.math.atan2

/**
 * Minimal-battery horizon level listener using accelerometer with SENSOR_DELAY_UI.
 * Always stopped immediately when hidden or app pauses.
 */
class LevelSensorManager(
    context: Context,
    private val onRollDegrees: (Float, Boolean) -> Unit
) : SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val accelerometer = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private var smoothedAngle = 0f
    private var isListening = false

    fun start() {
        if (isListening || accelerometer == null) return
        sensorManager?.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_UI)
        isListening = true
    }

    fun stop() {
        if (!isListening) return
        sensorManager?.unregisterListener(this)
        isListening = false
    }

    override fun onSensorChanged(event: SensorEvent) {
        val x = event.values[0]
        val y = event.values[1]
        val z = event.values[2]
        // Ignore when phone is nearly flat on a table
        if (abs(z) > 9.0f) {
            onRollDegrees(0f, true)
            return
        }
        val rawAngle = Math.toDegrees(atan2(x.toDouble(), y.toDouble())).toFloat()
        smoothedAngle += (rawAngle - smoothedAngle) * 0.2f
        val normalized = when {
            smoothedAngle in -45f..45f -> smoothedAngle
            smoothedAngle > 45f && smoothedAngle <= 135f -> smoothedAngle - 90f
            smoothedAngle < -45f && smoothedAngle >= -135f -> smoothedAngle + 90f
            else -> if (smoothedAngle > 0) smoothedAngle - 180f else smoothedAngle + 180f
        }
        val isLevel = abs(normalized) < 1.2f
        onRollDegrees(normalized, isLevel)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
