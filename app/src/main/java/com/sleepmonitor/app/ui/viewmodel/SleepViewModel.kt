package com.sleepmonitor.app.ui.viewmodel

import android.app.Application
import android.content.Intent
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sleepmonitor.app.SleepMonitorApp
import com.sleepmonitor.app.data.local.entity.AudioClipEntity
import com.sleepmonitor.app.data.local.entity.SleepEpochEntity
import com.sleepmonitor.app.data.local.entity.SleepSessionEntity
import com.sleepmonitor.app.data.preferences.SleepSettings
import com.sleepmonitor.app.service.MonitoringLiveState
import com.sleepmonitor.app.service.SleepMonitorService
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SleepViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as SleepMonitorApp
    private val repository = app.repository
    private val preferences = app.preferences

    val liveState: StateFlow<MonitoringLiveState> = SleepMonitorService.liveState

    val settings: StateFlow<SleepSettings> = preferences.settings

    val sessions: StateFlow<List<SleepSessionEntity>> = repository.observeAllSessions()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun observeSession(sessionId: Long): Flow<SleepSessionEntity?> =
        repository.observeSessionById(sessionId)

    fun observeEpochs(sessionId: Long): Flow<List<SleepEpochEntity>> =
        repository.observeEpochsBySession(sessionId)

    fun observeAudioClips(sessionId: Long): Flow<List<AudioClipEntity>> =
        repository.observeAudioClipsBySession(sessionId)

    fun startMonitoring() {
        val intent = Intent(app, SleepMonitorService::class.java).apply {
            action = SleepMonitorService.ACTION_START
        }
        ContextCompat.startForegroundService(app, intent)
    }

    fun stopMonitoring() {
        val intent = Intent(app, SleepMonitorService::class.java).apply {
            action = SleepMonitorService.ACTION_STOP
        }
        app.startService(intent)
    }

    fun dismissAlarm() {
        val intent = Intent(app, SleepMonitorService::class.java).apply {
            action = SleepMonitorService.ACTION_DISMISS_ALARM
        }
        app.startService(intent)
    }

    fun clearCompletedSessionFlag() {
        SleepMonitorService.clearCompletedSessionFlag()
    }

    fun updateSettings(transform: (SleepSettings) -> SleepSettings) {
        preferences.update(transform)
    }

    fun deleteSession(sessionId: Long) {
        viewModelScope.launch {
            repository.deleteSession(sessionId)
        }
    }

    fun deleteAudioClip(clip: AudioClipEntity) {
        viewModelScope.launch {
            repository.deleteAudioClip(clip)
        }
    }
}
