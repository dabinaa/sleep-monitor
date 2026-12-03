package com.sleepmonitor.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 单晚睡眠记录汇总表
 */
@Entity(tableName = "sleep_sessions")
data class SleepSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val startTimeMs: Long,
    val endTimeMs: Long,
    val totalDurationMin: Int,
    val deepSleepMin: Int,
    val lightSleepMin: Int,
    val awakeMin: Int,
    val sleepScore: Int,
    val snoreCount: Int,
    val screenOnCount: Int,
    val avgNoiseDb: Float
)
