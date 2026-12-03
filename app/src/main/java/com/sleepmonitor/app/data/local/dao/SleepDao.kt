package com.sleepmonitor.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.sleepmonitor.app.data.local.entity.AudioClipEntity
import com.sleepmonitor.app.data.local.entity.SleepEpochEntity
import com.sleepmonitor.app.data.local.entity.SleepSessionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SleepDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: SleepSessionEntity): Long

    @Update
    suspend fun updateSession(session: SleepSessionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEpoch(epoch: SleepEpochEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEpochs(epochs: List<SleepEpochEntity>)

    @Query("DELETE FROM sleep_epochs WHERE sessionId = :sessionId")
    suspend fun deleteEpochsBySession(sessionId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAudioClip(clip: AudioClipEntity): Long

    @Query("SELECT * FROM sleep_sessions ORDER BY startTimeMs DESC")
    fun observeAllSessions(): Flow<List<SleepSessionEntity>>

    @Query("SELECT * FROM sleep_sessions WHERE id = :sessionId")
    fun observeSessionById(sessionId: Long): Flow<SleepSessionEntity?>

    @Query("SELECT * FROM sleep_sessions WHERE id = :sessionId")
    suspend fun getSessionById(sessionId: Long): SleepSessionEntity?

    @Query("SELECT * FROM sleep_epochs WHERE sessionId = :sessionId ORDER BY timestampMs ASC")
    fun observeEpochsBySession(sessionId: Long): Flow<List<SleepEpochEntity>>

    @Query("SELECT * FROM sleep_epochs WHERE sessionId = :sessionId ORDER BY timestampMs ASC")
    suspend fun getEpochsBySession(sessionId: Long): List<SleepEpochEntity>

    @Query("SELECT * FROM audio_clips WHERE sessionId = :sessionId ORDER BY timestampMs ASC")
    fun observeAudioClipsBySession(sessionId: Long): Flow<List<AudioClipEntity>>

    @Query("SELECT * FROM audio_clips WHERE sessionId = :sessionId")
    suspend fun getAudioClipsBySession(sessionId: Long): List<AudioClipEntity>

    @Query("DELETE FROM audio_clips WHERE id = :clipId")
    suspend fun deleteAudioClipById(clipId: Long)

    @Query("DELETE FROM sleep_sessions WHERE id = :sessionId")
    suspend fun deleteSessionById(sessionId: Long)
}
