package com.sleepmonitor.app.domain

import com.sleepmonitor.app.data.model.SleepStage
import kotlin.math.roundToInt

/**
 * 单个 1 分钟采样窗口的特征输入
 */
data class EpochFeature(
    val movementScore: Float,
    val avgDb: Float,
    val peakDb: Float,
    val screenOn: Boolean
)

/**
 * 手机单人枕边模式深浅睡分期算法（体动 + 声音平稳度 + 滑动窗口平滑）
 */
object SleepStageClassifier {

    /**
     * 实时单分钟粗判（用于监测中展示与智能闹钟触发）
     */
    fun classifyRaw(feature: EpochFeature, sensitivity: Float = 1.0f): SleepStage {
        if (feature.screenOn) return SleepStage.AWAKE

        val adjustedMovement = feature.movementScore * sensitivity
        val noiseSpike = (feature.peakDb - feature.avgDb).coerceAtLeast(0f)

        return when {
            adjustedMovement >= 2.2f -> SleepStage.AWAKE
            adjustedMovement <= 0.35f && noiseSpike < 12f -> SleepStage.DEEP
            else -> SleepStage.LIGHT
        }
    }

    /**
     * 整晚回溯平滑：
     * 1. 保留亮屏对应的清醒点
     * 2. 使用 5 分钟滑动窗口消除单分钟噪点抖动
     * 3. 要求连续安静进入深睡（至少持续 5 分钟的平稳段才判为深睡）
     */
    fun smoothStages(features: List<EpochFeature>, sensitivity: Float = 1.0f): List<SleepStage> {
        if (features.isEmpty()) return emptyList()

        val raw = features.map { classifyRaw(it, sensitivity) }
        val smoothed = MutableList(raw.size) { SleepStage.LIGHT }

        for (i in raw.indices) {
            if (features[i].screenOn) {
                smoothed[i] = SleepStage.AWAKE
                continue
            }
            val start = (i - 2).coerceAtLeast(0)
            val end = (i + 2).coerceAtMost(raw.lastIndex)
            val window = raw.subList(start, end + 1)

            val awakeCount = window.count { it == SleepStage.AWAKE }
            val deepCount = window.count { it == SleepStage.DEEP }
            val requiredDeep = if (window.size >= 5) 4 else window.size

            smoothed[i] = when {
                awakeCount >= 2 -> SleepStage.AWAKE
                deepCount >= requiredDeep && raw[i] == SleepStage.DEEP -> SleepStage.DEEP
                else -> SleepStage.LIGHT
            }
        }

        // 入睡前 5 分钟通常不会直接进入深睡，做生理规律修正
        val onsetLimit = minOf(5, smoothed.size)
        for (i in 0 until onsetLimit) {
            if (smoothed[i] == SleepStage.DEEP) {
                smoothed[i] = SleepStage.LIGHT
            }
        }

        return smoothed
    }

    /**
     * 计算综合睡眠评分（0 ~ 100）
     */
    fun calculateSleepScore(
        totalDurationMin: Int,
        deepSleepMin: Int,
        lightSleepMin: Int,
        awakeMin: Int,
        screenOnCount: Int
    ): Int {
        if (totalDurationMin <= 0) return 0

        val asleepMin = (deepSleepMin + lightSleepMin).coerceAtLeast(0)
        val efficiency = asleepMin.toFloat() / totalDurationMin.toFloat()
        val deepRatio = if (asleepMin > 0) deepSleepMin.toFloat() / asleepMin.toFloat() else 0f

        // 1. 时长分（满分 40，7~9 小时为最佳区间）
        val durationScore = when {
            asleepMin in 420..540 -> 40f
            asleepMin < 420 -> (asleepMin / 420f) * 40f
            else -> (40f - ((asleepMin - 540) / 120f) * 10f).coerceAtLeast(25f)
        }

        // 2. 深睡比例分（满分 30，目标 20%~35%）
        val deepScore = when {
            deepRatio in 0.20f..0.35f -> 30f
            deepRatio < 0.20f -> (deepRatio / 0.20f) * 30f
            else -> (30f - (deepRatio - 0.35f) * 20f).coerceAtLeast(20f)
        }

        // 3. 睡眠效率分（满分 30）
        val efficiencyScore = (efficiency * 30f).coerceIn(0f, 30f)

        // 4. 夜间频繁亮屏扣分（每次 -2，最多扣 10 分）
        val screenPenalty = (screenOnCount * 2).coerceAtMost(10)

        return (durationScore + deepScore + efficiencyScore - screenPenalty)
            .roundToInt()
            .coerceIn(0, 100)
    }
}
