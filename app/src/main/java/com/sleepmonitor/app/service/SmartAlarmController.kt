package com.sleepmonitor.app.service

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.sleepmonitor.app.data.model.SleepStage
import com.sleepmonitor.app.data.preferences.SleepSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Calendar

/**
 * 浅睡期智能闹钟控制器：
 * - 在「目标时间 - 窗口」至「目标时间」之间，若检测到浅睡或清醒则提前渐强响铃
 * - 同时通过 AlarmManager 注册兜底闹钟，确保到点必响
 */
class SmartAlarmController(
    private val context: Context,
    private val scope: CoroutineScope
) {
    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    private var mediaPlayer: MediaPlayer? = null
    private var fadeInJob: Job? = null

    var targetAlarmTimeMs: Long = 0L
        private set
    var windowStartTimeMs: Long = 0L
        private set

    @Volatile
    var isRinging: Boolean = false
        private set

    @Volatile
    private var alreadyTriggeredThisSession: Boolean = false

    fun scheduleForSession(settings: SleepSettings) {
        alreadyTriggeredThisSession = false
        stopRinging()
        cancelFallbackAlarm()

        if (!settings.smartAlarmEnabled) {
            targetAlarmTimeMs = 0L
            windowStartTimeMs = 0L
            return
        }

        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, settings.alarmHour)
            set(Calendar.MINUTE, settings.alarmMinute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= now.timeInMillis + 60_000L) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }

        targetAlarmTimeMs = target.timeInMillis
        windowStartTimeMs = targetAlarmTimeMs - settings.alarmWindowMinutes * 60_000L
        scheduleFallbackAlarm(targetAlarmTimeMs)
    }

    /**
     * 每分钟评估一次是否满足浅睡期智能唤醒条件
     */
    fun evaluateAndMaybeRing(nowMs: Long, currentStage: SleepStage): Boolean {
        if (targetAlarmTimeMs <= 0L || alreadyTriggeredThisSession) return false

        val inWindow = nowMs >= windowStartTimeMs
        val reachedDeadline = nowMs >= targetAlarmTimeMs
        val goodStageToWake = currentStage == SleepStage.LIGHT || currentStage == SleepStage.AWAKE

        if (reachedDeadline || (inWindow && goodStageToWake)) {
            startRinging()
            return true
        }
        return false
    }

    fun startRinging() {
        if (isRinging || alreadyTriggeredThisSession) return
        alreadyTriggeredThisSession = true
        isRinging = true
        cancelFallbackAlarm()

        val alarmUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)

        try {
            mediaPlayer = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                setDataSource(context, alarmUri)
                isLooping = true
                setVolume(0.15f, 0.15f)
                prepare()
                start()
            }
        } catch (_: Exception) {
            // 忽略极端设备无默认铃声异常，保留震动
        }

        // 20 秒音量渐强，避免惊醒
        fadeInJob = scope.launch(Dispatchers.Main) {
            var vol = 0.15f
            while (isActive && isRinging && vol < 1.0f) {
                delay(2000L)
                vol = (vol + 0.085f).coerceAtMost(1.0f)
                runCatching { mediaPlayer?.setVolume(vol, vol) }
            }
        }

        startVibration()
    }

    fun stopRinging() {
        isRinging = false
        fadeInJob?.cancel()
        fadeInJob = null
        runCatching {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        }
        mediaPlayer = null
        stopVibration()
    }

    fun release() {
        stopRinging()
        cancelFallbackAlarm()
    }

    private fun scheduleFallbackAlarm(triggerAtMs: Long) {
        val pi = fallbackPendingIntent()
        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }
        runCatching {
            if (canExact) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pi)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pi)
            }
        }
    }

    private fun cancelFallbackAlarm() {
        runCatching { alarmManager.cancel(fallbackPendingIntent()) }
    }

    private fun fallbackPendingIntent(): PendingIntent {
        val intent = Intent(context, FallbackAlarmReceiver::class.java)
        return PendingIntent.getBroadcast(
            context,
            FALLBACK_ALARM_REQ_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun startVibration() {
        val pattern = longArrayOf(0, 600, 800, 600, 1200)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                vm.defaultVibrator.vibrate(VibrationEffect.createWaveform(pattern, 0))
            } else {
                @Suppress("DEPRECATION")
                val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
                vibrator.vibrate(VibrationEffect.createWaveform(pattern, 0))
            }
        }
    }

    private fun stopVibration() {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                vm.defaultVibrator.cancel()
            } else {
                @Suppress("DEPRECATION")
                val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
                vibrator.cancel()
            }
        }
    }

    companion object {
        private const val FALLBACK_ALARM_REQ_CODE = 9001
    }
}
