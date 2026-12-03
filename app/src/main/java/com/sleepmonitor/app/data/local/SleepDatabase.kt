package com.sleepmonitor.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.sleepmonitor.app.data.local.dao.SleepDao
import com.sleepmonitor.app.data.local.entity.AudioClipEntity
import com.sleepmonitor.app.data.local.entity.SleepEpochEntity
import com.sleepmonitor.app.data.local.entity.SleepSessionEntity

@Database(
    entities = [
        SleepSessionEntity::class,
        SleepEpochEntity::class,
        AudioClipEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class SleepDatabase : RoomDatabase() {
    abstract fun sleepDao(): SleepDao

    companion object {
        @Volatile
        private var instance: SleepDatabase? = null

        fun getInstance(context: Context): SleepDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    SleepDatabase::class.java,
                    "sleep_monitor.db"
                ).build().also { instance = it }
            }
        }
    }
}
