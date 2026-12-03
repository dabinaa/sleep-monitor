package com.sleepmonitor.app.data.preferences

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class SleepSettings(
    val smartAlarmEnabled: Boolean = true,
    val alarmHour: Int = 7,
    val alarmMinute: Int = 30,
    /** 智能唤醒窗口（分钟），例如 30 表示 07:00~07:30 之间在浅睡期唤醒 */
    val alarmWindowMinutes: Int = 30,
    val recordingEnabled: Boolean = true,
    /** 触发录音的分贝阈值（dB），默认 52 dB */
    val snoreThresholdDb: Float = 52f,
    /** 体动灵敏度倍率（0.6 低 / 1.0 标准 / 1.4 高，适配不同床垫软硬） */
    val movementSensitivity: Float = 1.0f
)

class SleepPreferences(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(
        "sleep_monitor_prefs",
        Context.MODE_PRIVATE
    )

    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<SleepSettings> = _settings.asStateFlow()

    private fun load(): SleepSettings = SleepSettings(
        smartAlarmEnabled = prefs.getBoolean(KEY_ALARM_ENABLED, true),
        alarmHour = prefs.getInt(KEY_ALARM_HOUR, 7),
        alarmMinute = prefs.getInt(KEY_ALARM_MINUTE, 30),
        alarmWindowMinutes = prefs.getInt(KEY_ALARM_WINDOW, 30),
        recordingEnabled = prefs.getBoolean(KEY_RECORDING_ENABLED, true),
        snoreThresholdDb = prefs.getFloat(KEY_SNORE_THRESHOLD_DB, 52f),
        movementSensitivity = prefs.getFloat(KEY_MOVEMENT_SENSITIVITY, 1.0f)
    )

    fun update(transform: (SleepSettings) -> SleepSettings) {
        val updated = transform(_settings.value)
        prefs.edit()
            .putBoolean(KEY_ALARM_ENABLED, updated.smartAlarmEnabled)
            .putInt(KEY_ALARM_HOUR, updated.alarmHour.coerceIn(0, 23))
            .putInt(KEY_ALARM_MINUTE, updated.alarmMinute.coerceIn(0, 59))
            .putInt(KEY_ALARM_WINDOW, updated.alarmWindowMinutes.coerceIn(10, 60))
            .putBoolean(KEY_RECORDING_ENABLED, updated.recordingEnabled)
            .putFloat(KEY_SNORE_THRESHOLD_DB, updated.snoreThresholdDb.coerceIn(40f, 75f))
            .putFloat(KEY_MOVEMENT_SENSITIVITY, updated.movementSensitivity.coerceIn(0.6f, 1.6f))
            .apply()
        _settings.value = updated
    }

    companion object {
        private const val KEY_ALARM_ENABLED = "alarm_enabled"
        private const val KEY_ALARM_HOUR = "alarm_hour"
        private const val KEY_ALARM_MINUTE = "alarm_minute"
        private const val KEY_ALARM_WINDOW = "alarm_window"
        private const val KEY_RECORDING_ENABLED = "recording_enabled"
        private const val KEY_SNORE_THRESHOLD_DB = "snore_threshold_db"
        private const val KEY_MOVEMENT_SENSITIVITY = "movement_sensitivity"
    }
}
