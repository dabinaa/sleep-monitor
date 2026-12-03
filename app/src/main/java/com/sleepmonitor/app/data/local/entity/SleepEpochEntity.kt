package com.sleepmonitor.app.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 每分钟采样时间窗（Epoch）数据，用于绘制深浅睡曲线
 */
@Entity(
    tableName = "sleep_epochs",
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
data class SleepEpochEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val sessionId: Long,
    val timestampMs: Long,
    /** 归一化体动强度（0.0 ~ 10.0） */
    val movementScore: Float,
    /** 当分钟平均环境分贝 */
    val avgDb: Float,
    /** 当分钟峰值分贝 */
    val peakDb: Float,
    /** 当分钟是否触发过亮屏 */
    val screenOn: Boolean,
    /** 分期结果：DEEP / LIGHT / AWAKE */
    val stage: String
)
