package com.sleepmonitor.app.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat

/**
 * 兜底闹钟广播接收器：当到达目标起床时间上限时，即使系统节电延迟了轮询，也会立刻唤醒响铃
 */
class FallbackAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val serviceIntent = Intent(context, SleepMonitorService::class.java).apply {
            action = SleepMonitorService.ACTION_TRIGGER_FALLBACK_ALARM
        }
        ContextCompat.startForegroundService(context, serviceIntent)
    }
}
