package com.sleepmonitor.app.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 打鼾 / 梦话 / 异响触发录制的本地音频片段
 */
@Entity(
    tableName = "audio_clips",
    foreignKeys = [
        ForeignKey(
            entity = SleepSessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("sessionId")]
)
data class AudioClipEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val sessionId: Long,
    val timestampMs: Long,
    val durationSec: Int,
    val peakDb: Float,
    val filePath: String,
    /** 声音类型标签：如「疑似打鼾」「夜间声响」 */
    val tag: String
)
