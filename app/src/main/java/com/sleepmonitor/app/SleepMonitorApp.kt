package com.sleepmonitor.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.sleepmonitor.app.data.local.SleepDatabase
import com.sleepmonitor.app.data.preferences.SleepPreferences
import com.sleepmonitor.app.data.repository.SleepRepository

class SleepMonitorApp : Application() {

    lateinit var database: SleepDatabase
        private set
    lateinit var repository: SleepRepository
        private set
    lateinit var preferences: SleepPreferences
        private set

    override fun onCreate() {
        super.onCreate()
        database = SleepDatabase.getInstance(this)
        repository = SleepRepository(database.sleepDao())
        preferences = SleepPreferences(this)
        createNotificationChannels()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)
            val monitoringChannel = NotificationChannel(
                CHANNEL_MONITORING,
                "夜间睡眠监测",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "保持夜间体动与声音监测在后台稳定运行"
                setShowBadge(false)
            }
            manager.createNotificationChannel(monitoringChannel)
        }
    }

    companion object {
        const val CHANNEL_MONITORING = "sleep_monitoring_channel"
    }
}
