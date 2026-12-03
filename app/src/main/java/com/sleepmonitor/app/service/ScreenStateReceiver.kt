package com.sleepmonitor.app.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/**
 * 夜间亮屏事件监听（记录半夜起夜/看手机次数，并辅助清醒判断）
 */
class ScreenStateReceiver(private val context: Context) {

    private val totalScreenOnCount = AtomicInteger(0)
    private val screenOnThisMinute = AtomicBoolean(false)
    private var registered = false

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_SCREEN_ON) {
                totalScreenOnCount.incrementAndGet()
                screenOnThisMinute.set(true)
            }
        }
    }

    fun start() {
        if (registered) return
        totalScreenOnCount.set(0)
        screenOnThisMinute.set(false)
        context.registerReceiver(receiver, IntentFilter(Intent.ACTION_SCREEN_ON))
        registered = true
    }

    fun stop() {
        if (!registered) return
        runCatching { context.unregisterReceiver(receiver) }
        registered = false
    }

    fun consumeMinuteScreenOn(): Boolean = screenOnThisMinute.getAndSet(false)

    fun getTotalScreenOnCount(): Int = totalScreenOnCount.get()
}
