package com.sleepmonitor.app.service

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlin.math.sqrt

/**
 * 加速度计体动监测器：使用低功耗采样率（SENSOR_DELAY_NORMAL）采集床垫微震动与翻身能量
 */
class AccelerometerMonitor(context: Context) : SensorEventListener {

    private val sensorManager =
        context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val accelerometer: Sensor? =
        sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    private val gravity = FloatArray(3)
    private var gravityInitialized = false

    private val lock = Any()
    private var sumSquaredDelta = 0.0
    private var sampleCount = 0

    @Volatile
    var currentMovementLevel: Float = 0f
        private set

    fun start() {
        gravityInitialized = false
        synchronized(lock) {
            sumSquaredDelta = 0.0
            sampleCount = 0
        }
        accelerometer?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL)
        }
    }

    fun stop() {
        sensorManager.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent) {
        val x = event.values[0]
        val y = event.values[1]
        val z = event.values[2]

        if (!gravityInitialized) {
            gravity[0] = x
            gravity[1] = y
            gravity[2] = z
            gravityInitialized = true
            return
        }

        // 一阶低通滤波分离重力分量
        val alpha = 0.8f
        gravity[0] = alpha * gravity[0] + (1 - alpha) * x
        gravity[1] = alpha * gravity[1] + (1 - alpha) * y
        gravity[2] = alpha * gravity[2] + (1 - alpha) * z

        val lx = x - gravity[0]
        val ly = y - gravity[1]
        val lz = z - gravity[2]

        val magnitude = sqrt(lx * lx + ly * ly + lz * lz)
        // 过滤传感器底噪
        val cleaned = (magnitude - 0.04f).coerceAtLeast(0f)

        currentMovementLevel = (cleaned * 4.0f).coerceIn(0f, 10f)

        synchronized(lock) {
            sumSquaredDelta += (cleaned * cleaned).toDouble()
            sampleCount++
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    /**
     * 读取并重置过去 1 分钟的归一化体动分数（0.0 ~ 10.0）
     */
    fun consumeMinuteMovementScore(): Float {
        synchronized(lock) {
            if (sampleCount == 0) return 0f
            val rms = sqrt(sumSquaredDelta / sampleCount).toFloat()
            sumSquaredDelta = 0.0
            sampleCount = 0
            // 放大映射到便于阈值判断的 0~10 区间
            return (rms * 5.0f).coerceIn(0f, 10f)
        }
    }
}
