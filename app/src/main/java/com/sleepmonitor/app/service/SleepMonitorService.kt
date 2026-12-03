package com.sleepmonitor.app.service

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.sleepmonitor.app.MainActivity
import com.sleepmonitor.app.SleepMonitorApp
import com.sleepmonitor.app.data.local.entity.AudioClipEntity
import com.sleepmonitor.app.data.local.entity.SleepEpochEntity
import com.sleepmonitor.app.data.local.entity.SleepSessionEntity
import com.sleepmonitor.app.data.model.SleepStage
import com.sleepmonitor.app.domain.EpochFeature
import com.sleepmonitor.app.domain.SleepStageClassifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class MonitoringLiveState(
    val isMonitoring: Boolean = false,
    val sessionId: Long = 0L,
    val startTimeMs: Long = 0L,
    val elapsedSec: Long = 0L,
    val currentDb: Float = 25f,
    val currentMovement: Float = 0f,
    val currentStage: SleepStage = SleepStage.AWAKE,
    val recordedClipCount: Int = 0,
    val screenOnCount: Int = 0,
    val isAlarmRinging: Boolean = false,
    val targetAlarmTimeMs: Long = 0L,
    val lastCompletedSessionId: Long? = null
)

/**
 * 夜间睡眠监测前台服务：
 * 持续协调加速度计、麦克风分贝/触发录音、亮屏监听与浅睡期智能闹钟
 */
class SleepMonitorService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private lateinit var accelerometerMonitor: AccelerometerMonitor
    private lateinit var audioMonitor: AudioMonitorAndRecorder
    private lateinit var screenReceiver: ScreenStateReceiver
    private lateinit var alarmController: SmartAlarmController

    private var wakeLock: PowerManager.WakeLock? = null
    private var monitorLoopJob: Job? = null

    private var activeSessionId: Long = 0L
    private var sessionStartMs: Long = 0L
    private var clipCount: Int = 0

    override fun onCreate() {
        super.onCreate()
        accelerometerMonitor = AccelerometerMonitor(this)
        screenReceiver = ScreenStateReceiver(this)
        alarmController = SmartAlarmController(this, serviceScope)
        audioMonitor = AudioMonitorAndRecorder(
            context = this,
            scope = serviceScope,
            onClipSaved = { clip ->
                val app = application as SleepMonitorApp
                if (activeSessionId > 0L) {
                    app.repository.saveAudioClip(
                        AudioClipEntity(
                            sessionId = activeSessionId,
                            timestampMs = clip.timestampMs,
                            durationSec = clip.durationSec,
                            peakDb = clip.peakDb,
                            filePath = clip.filePath,
                            tag = clip.tag
                        )
                    )
                    clipCount++
                }
            }
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> startMonitoring()
            ACTION_STOP -> stopMonitoringAndFinalize()
            ACTION_DISMISS_ALARM -> {
                alarmController.stopRinging()
                _liveState.value = _liveState.value.copy(isAlarmRinging = false)
            }
            ACTION_TRIGGER_FALLBACK_ALARM -> {
                if (_liveState.value.isMonitoring) {
                    alarmController.startRinging()
                    _liveState.value = _liveState.value.copy(isAlarmRinging = true)
                    openAppForAlarm()
                }
            }
        }
        return START_STICKY
    }

    private fun startMonitoring() {
        if (_liveState.value.isMonitoring) return

        startForegroundNotification()
        acquireWakeLock()

        val app = application as SleepMonitorApp
        val settings = app.preferences.settings.value

        sessionStartMs = System.currentTimeMillis()
        clipCount = 0

        serviceScope.launch {
            activeSessionId = app.repository.createSession(sessionStartMs)

            audioMonitor.recordingEnabled = settings.recordingEnabled
            audioMonitor.snoreThresholdDb = settings.snoreThresholdDb

            accelerometerMonitor.start()
            screenReceiver.start()
            audioMonitor.start(activeSessionId)
            alarmController.scheduleForSession(settings)

            _liveState.value = MonitoringLiveState(
                isMonitoring = true,
                sessionId = activeSessionId,
                startTimeMs = sessionStartMs,
                targetAlarmTimeMs = alarmController.targetAlarmTimeMs,
                lastCompletedSessionId = null
            )

            startSamplingLoop()
        }
    }

    private fun startSamplingLoop() {
        monitorLoopJob?.cancel()
        monitorLoopJob = serviceScope.launch {
            val app = application as SleepMonitorApp
            var secondTick = 0

            while (isActive) {
                delay(1000L)
                secondTick++

                val now = System.currentTimeMillis()
                val elapsed = (now - sessionStartMs) / 1000L

                _liveState.value = _liveState.value.copy(
                    elapsedSec = elapsed,
                    currentDb = audioMonitor.currentDb,
                    currentMovement = accelerometerMonitor.currentMovementLevel,
                    recordedClipCount = clipCount,
                    screenOnCount = screenReceiver.getTotalScreenOnCount(),
                    isAlarmRinging = alarmController.isRinging
                )

                // 每 60 秒聚合一次 Epoch 并评估智能闹钟
                if (secondTick % 60 == 0) {
                    val settings = app.preferences.settings.value
                    audioMonitor.recordingEnabled = settings.recordingEnabled
                    audioMonitor.snoreThresholdDb = settings.snoreThresholdDb

                    val moveScore = accelerometerMonitor.consumeMinuteMovementScore()
                    val audioStats = audioMonitor.consumeMinuteAudioStats()
                    val screenOn = screenReceiver.consumeMinuteScreenOn()

                    val stage = SleepStageClassifier.classifyRaw(
                        EpochFeature(moveScore, audioStats.avgDb, audioStats.peakDb, screenOn),
                        settings.movementSensitivity
                    )

                    app.repository.saveEpoch(
                        SleepEpochEntity(
                            sessionId = activeSessionId,
                            timestampMs = now,
                            movementScore = moveScore,
                            avgDb = audioStats.avgDb,
                            peakDb = audioStats.peakDb,
                            screenOn = screenOn,
                            stage = stage.name
                        )
                    )

                    val alarmTriggered = alarmController.evaluateAndMaybeRing(now, stage)
                    if (alarmTriggered) {
                        openAppForAlarm()
                    }

                    _liveState.value = _liveState.value.copy(
                        currentStage = stage,
                        isAlarmRinging = alarmController.isRinging
                    )
                }
            }
        }
    }

    private fun stopMonitoringAndFinalize() {
        monitorLoopJob?.cancel()
        monitorLoopJob = null

        accelerometerMonitor.stop()
        audioMonitor.stop()
        screenReceiver.stop()
        alarmController.release()

        val finishedSessionId = activeSessionId
        val startMs = sessionStartMs
        val endMs = System.currentTimeMillis()
        val totalScreenOn = screenReceiver.getTotalScreenOnCount()

        serviceScope.launch {
            val app = application as SleepMonitorApp
            val sensitivity = app.preferences.settings.value.movementSensitivity

            if (finishedSessionId > 0L) {
                val rawEpochs = app.repository.getEpochs(finishedSessionId).toMutableList()
                // 若监测不足 1 分钟也补一条兜底数据，避免报告页空白
                if (rawEpochs.isEmpty()) {
                    val moveScore = accelerometerMonitor.consumeMinuteMovementScore()
                    val audioStats = audioMonitor.consumeMinuteAudioStats()
                    rawEpochs.add(
                        SleepEpochEntity(
                            sessionId = finishedSessionId,
                            timestampMs = endMs,
                            movementScore = moveScore,
                            avgDb = audioStats.avgDb,
                            peakDb = audioStats.peakDb,
                            screenOn = false,
                            stage = SleepStage.LIGHT.name
                        )
                    )
                }

                val features = rawEpochs.map {
                    EpochFeature(it.movementScore, it.avgDb, it.peakDb, it.screenOn)
                }
                val smoothedStages = SleepStageClassifier.smoothStages(features, sensitivity)
                val updatedEpochs = rawEpochs.mapIndexed { idx, epoch ->
                    epoch.copy(id = 0L, stage = smoothedStages[idx].name)
                }
                app.repository.replaceEpochs(finishedSessionId, updatedEpochs)

                val deepMin = smoothedStages.count { it == SleepStage.DEEP }
                val lightMin = smoothedStages.count { it == SleepStage.LIGHT }
                val awakeMin = smoothedStages.count { it == SleepStage.AWAKE }
                val totalMin = smoothedStages.size
                val avgDb = rawEpochs.map { it.avgDb }.average().toFloat()
                val clips = app.repository.getAudioClips(finishedSessionId)
                val score = SleepStageClassifier.calculateSleepScore(
                    totalDurationMin = totalMin,
                    deepSleepMin = deepMin,
                    lightSleepMin = lightMin,
                    awakeMin = awakeMin,
                    screenOnCount = totalScreenOn
                )

                app.repository.updateSession(
                    SleepSessionEntity(
                        id = finishedSessionId,
                        startTimeMs = startMs,
                        endTimeMs = endMs,
                        totalDurationMin = totalMin,
                        deepSleepMin = deepMin,
                        lightSleepMin = lightMin,
                        awakeMin = awakeMin,
                        sleepScore = score,
                        snoreCount = clips.size,
                        screenOnCount = totalScreenOn,
                        avgNoiseDb = avgDb
                    )
                )
            }

            _liveState.value = MonitoringLiveState(
                isMonitoring = false,
                lastCompletedSessionId = if (finishedSessionId > 0L) finishedSessionId else null
            )

            releaseWakeLock()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun startForegroundNotification() {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, SleepMonitorService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification: Notification = NotificationCompat.Builder(
            this,
            SleepMonitorApp.CHANNEL_MONITORING
        )
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("正在监测夜间睡眠")
            .setContentText("已开启体动与声音监测，请将手机放在枕边或床垫上")
            .setOngoing(true)
            .setContentIntent(openIntent)
            .addAction(0, "结束监测", stopIntent)
            .build()

        val serviceType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
        } else {
            0
        }
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, serviceType)
    }

    private fun openAppForAlarm() {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        runCatching { startActivity(intent) }
    }

    private fun acquireWakeLock() {
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "SleepMonitor::NightMonitorWakeLock"
        ).apply {
            // 安全上限 12 小时，防止异常情况下永久持锁
            acquire(12 * 60 * 60 * 1000L)
        }
    }

    private fun releaseWakeLock() {
        runCatching {
            if (wakeLock?.isHeld == true) wakeLock?.release()
        }
        wakeLock = null
    }

    override fun onDestroy() {
        super.onDestroy()
        monitorLoopJob?.cancel()
        accelerometerMonitor.stop()
        audioMonitor.stop()
        screenReceiver.stop()
        alarmController.release()
        releaseWakeLock()
        serviceScope.cancel()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_START = "com.sleepmonitor.app.action.START"
        const val ACTION_STOP = "com.sleepmonitor.app.action.STOP"
        const val ACTION_DISMISS_ALARM = "com.sleepmonitor.app.action.DISMISS_ALARM"
        const val ACTION_TRIGGER_FALLBACK_ALARM = "com.sleepmonitor.app.action.FALLBACK_ALARM"
        private const val NOTIFICATION_ID = 1001

        private val _liveState = MutableStateFlow(MonitoringLiveState())
        val liveState: StateFlow<MonitoringLiveState> = _liveState.asStateFlow()

        fun clearCompletedSessionFlag() {
            _liveState.value = _liveState.value.copy(lastCompletedSessionId = null)
        }
    }
}
