package com.sleepmonitor.app.data.model

/**
 * 睡眠分期枚举（手机端单人枕边模式：体动 + 声音综合推算）
 */
enum class SleepStage(val level: Int, val label: String) {
    DEEP(0, "深睡"),
    LIGHT(1, "浅睡"),
    AWAKE(2, "清醒");

    companion object {
        fun fromName(name: String): SleepStage =
            entries.firstOrNull { it.name == name } ?: LIGHT
    }
}
