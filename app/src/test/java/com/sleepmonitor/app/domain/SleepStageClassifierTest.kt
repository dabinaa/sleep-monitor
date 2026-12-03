package com.sleepmonitor.app.domain

import com.sleepmonitor.app.data.model.SleepStage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SleepStageClassifierTest {

    @Test
    fun screenOnAlwaysClassifiesAsAwake() {
        val stage = SleepStageClassifier.classifyRaw(
            EpochFeature(movementScore = 0.05f, avgDb = 26f, peakDb = 28f, screenOn = true)
        )
        assertEquals(SleepStage.AWAKE, stage)
    }

    @Test
    fun calmLowNoiseClassifiesAsDeep() {
        val stage = SleepStageClassifier.classifyRaw(
            EpochFeature(movementScore = 0.15f, avgDb = 28f, peakDb = 33f, screenOn = false)
        )
        assertEquals(SleepStage.DEEP, stage)
    }

    @Test
    fun smoothStagesPreventsDeepSleepInFirstFiveMinutes() {
        val features = List(15) {
            EpochFeature(movementScore = 0.1f, avgDb = 28f, peakDb = 31f, screenOn = false)
        }
        val stages = SleepStageClassifier.smoothStages(features)
        assertTrue(stages.take(5).all { it == SleepStage.LIGHT })
        assertTrue(stages.drop(5).all { it == SleepStage.DEEP })
    }

    @Test
    fun healthyNightGetsHighScore() {
        val score = SleepStageClassifier.calculateSleepScore(
            totalDurationMin = 480,
            deepSleepMin = 120,
            lightSleepMin = 340,
            awakeMin = 20,
            screenOnCount = 0
        )
        assertTrue("Expected score >= 90, actual=$score", score >= 90)
    }
}
