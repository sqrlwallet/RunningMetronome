package com.kevan.runningmetronome

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Handler
import android.os.Looper

/**
 * The phone's step detector. Callbacks arrive on the main thread.
 *
 * The caller must hold ACTIVITY_RECOGNITION before [start]; without it no steps are delivered.
 */
class StepSensor(context: Context) {
    private val manager =
        context.applicationContext.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val sensor: Sensor? = manager.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR)
    private var listener: SensorEventListener? = null
    private var onStep: ((Long) -> Unit)? = null

    val isAvailable: Boolean get() = sensor != null

    /** Starts listening. If already listening, only replaces the callback. */
    fun start(onStep: (atMs: Long) -> Unit) {
        val stepSensor = sensor ?: return
        this.onStep = onStep
        if (listener != null) return
        val newListener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                // event.timestamp is in the SystemClock.elapsedRealtimeNanos() time base.
                this@StepSensor.onStep?.invoke(event.timestamp / 1_000_000)
            }

            override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) = Unit
        }
        val registered = manager.registerListener(
            newListener,
            stepSensor,
            SensorManager.SENSOR_DELAY_FASTEST,
            0, // no batching: report each step as it happens
            Handler(Looper.getMainLooper()),
        )
        if (registered) listener = newListener
    }

    fun stop() {
        listener?.let { manager.unregisterListener(it) }
        listener = null
        onStep = null
    }
}
