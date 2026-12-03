package com.sleepmonitor.app.data.repository

import com.sleepmonitor.app.data.local.dao.SleepDao
import com.sleepmonitor.app.data.local.entity.AudioClipEntity
import com.sleepmonitor.app.data.local.entity.SleepEpochEntity
import com.sleepmonitor.app.data.local.entity.SleepSessionEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File

class SleepRepository(private val dao: SleepDao) {

    fun observeAllSessions(): Flow<List<SleepSessionEntity>> = dao.observeAllSessions()

    fun observeSessionById(sessionId: Long): Flow<SleepSessionEntity?> =
        dao.observeSessionById(sessionId)

    fun observeEpochsBySession(sessionId: Long): Flow<List<SleepEpochEntity>> =
        dao.observeEpochsBySession(sessionId)

    fun observeAudioClipsBySession(sessionId: Long): Flow<List<AudioClipEntity>> =
        dao.observeAudioClipsBySession(sessionId)

    suspend fun createSession(startTimeMs: Long): Long {
        val initial = SleepSessionEntity(
            startTimeMs = startTimeMs,
            endTimeMs = startTimeMs,
            totalDurationMin = 0,
            deepSleepMin = 0,
            lightSleepMin = 0,
            awakeMin = 0,
            sleepScore = 0,
            snoreCount = 0,
            screenOnCount = 0,
            avgNoiseDb = 0f
        )
        return dao.insertSession(initial)
    }

    suspend fun saveEpoch(epoch: SleepEpochEntity) {
        dao.insertEpoch(epoch)
    }

    suspend fun replaceEpochs(sessionId: Long, epochs: List<SleepEpochEntity>) {
        dao.deleteEpochsBySession(sessionId)
        dao.insertEpochs(epochs)
    }

    suspend fun saveAudioClip(clip: AudioClipEntity) {
        dao.insertAudioClip(clip)
    }

    suspend fun getEpochs(sessionId: Long): List<SleepEpochEntity> =
        dao.getEpochsBySession(sessionId)

    suspend fun getAudioClips(sessionId: Long): List<AudioClipEntity> =
        dao.getAudioClipsBySession(sessionId)

    suspend fun updateSession(session: SleepSessionEntity) {
        dao.updateSession(session)
    }

    suspend fun deleteAudioClip(clip: AudioClipEntity) {
        withContext(Dispatchers.IO) {
            runCatching { File(clip.filePath).delete() }
            dao.deleteAudioClipById(clip.id)
        }
    }

    suspend fun deleteSession(sessionId: Long) {
        withContext(Dispatchers.IO) {
            val clips = dao.getAudioClipsBySession(sessionId)
            clips.forEach { clip ->
                runCatching { File(clip.filePath).delete() }
            }
            dao.deleteSessionById(sessionId)
        }
    }
}
