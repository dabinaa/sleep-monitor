package com.sleepmonitor.app.service

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.log10
import kotlin.math.sqrt

data class MinuteAudioStats(
    val avgDb: Float,
    val peakDb: Float
)

data class RecordedAudioClip(
    val timestampMs: Long,
    val durationSec: Int,
    val peakDb: Float,
    val filePath: String,
    val tag: String
)

/**
 * 麦克风分贝监测 + 打鼾/梦话触发式 WAV 录音器
 * 使用单个 AudioRecord 统一采集 PCM 流，避免双路抢占麦克风导致录制失败，
 * 并内置 2 秒预录环形缓冲，确保打鼾/梦话开头不被截断。
 */
class AudioMonitorAndRecorder(
    private val context: Context,
    private val scope: CoroutineScope,
    private val onClipSaved: suspend (RecordedAudioClip) -> Unit
) {
    private var job: Job? = null
    private var audioRecord: AudioRecord? = null

    private val statsLock = Any()
    private var dbSum = 0.0
    private var dbCount = 0
    private var minutePeakDb = 25f

    @Volatile
    var currentDb: Float = 25f
        private set

    @Volatile
    var recordingEnabled: Boolean = true

    @Volatile
    var snoreThresholdDb: Float = 52f

    private var savedClipCount = 0

    @SuppressLint("MissingPermission")
    fun start(sessionId: Long) {
        stop()
        savedClipCount = 0

        val minBufBytes = AudioRecord.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(FRAME_SAMPLES * 2)

        val record = try {
            AudioRecord(
                MediaRecorder.AudioSource.MIC,
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minBufBytes * 2
            )
        } catch (_: Exception) {
            return
        }

        if (record.state != AudioRecord.STATE_INITIALIZED) {
            record.release()
            return
        }

        audioRecord = record
        record.startRecording()

        job = scope.launch(Dispatchers.IO) {
            val frameBuffer = ShortArray(FRAME_SAMPLES)
            // 2 秒预录缓冲（10 帧，每帧 200ms）
            val preRollFrames = ArrayDeque<ByteArray>(PRE_ROLL_FRAME_COUNT)

            var consecutiveLoudFrames = 0
            var isRecordingClip = false
            var clipBuffer = ByteArrayOutputStream()
            var clipStartTimeMs = 0L
            var clipPeakDb = 0f
            var clipFrameCount = 0
            var silentFramesDuringClip = 0
            var lastClipEndMs = 0L

            while (isActive) {
                val read = record.read(frameBuffer, 0, frameBuffer.size)
                if (read <= 0) continue

                val db = calculateDb(frameBuffer, read)
                currentDb = db

                synchronized(statsLock) {
                    dbSum += db
                    dbCount++
                    if (db > minutePeakDb) minutePeakDb = db
                }

                val pcmBytes = shortsToLittleEndianBytes(frameBuffer, read)
                if (preRollFrames.size >= PRE_ROLL_FRAME_COUNT) {
                    preRollFrames.removeFirst()
                }
                preRollFrames.addLast(pcmBytes)

                val now = System.currentTimeMillis()
                val threshold = snoreThresholdDb

                if (!isRecordingClip) {
                    val cooldownPassed = (now - lastClipEndMs) >= CLIP_COOLDOWN_MS
                    if (recordingEnabled && savedClipCount < MAX_CLIPS_PER_NIGHT && cooldownPassed) {
                        if (db >= threshold) {
                            consecutiveLoudFrames++
                            // 连续 600ms（3 帧）超阈值则触发录制
                            if (consecutiveLoudFrames >= 3) {
                                isRecordingClip = true
                                clipBuffer = ByteArrayOutputStream()
                                preRollFrames.forEach { clipBuffer.write(it) }
                                clipStartTimeMs = now - 2000L
                                clipPeakDb = db
                                clipFrameCount = preRollFrames.size
                                silentFramesDuringClip = 0
                                consecutiveLoudFrames = 0
                            }
                        } else {
                            consecutiveLoudFrames = 0
                        }
                    }
                } else {
                    clipBuffer.write(pcmBytes)
                    clipFrameCount++
                    if (db > clipPeakDb) clipPeakDb = db

                    if (db < threshold - 5f) {
                        silentFramesDuringClip++
                    } else {
                        silentFramesDuringClip = 0
                    }

                    val maxFramesReached = clipFrameCount >= MAX_CLIP_FRAMES
                    val quietEnded = silentFramesDuringClip >= SILENCE_END_FRAMES &&
                        clipFrameCount >= MIN_CLIP_FRAMES

                    if (maxFramesReached || quietEnded) {
                        val pcmData = clipBuffer.toByteArray()
                        val durationSec = ((clipFrameCount * FRAME_DURATION_MS) / 1000).coerceAtLeast(1)
                        val clipFile = saveWavFile(sessionId, clipStartTimeMs, pcmData)
                        if (clipFile != null) {
                            savedClipCount++
                            val tag = if (clipPeakDb >= threshold + 10f) "疑似打鼾" else "夜间声响 / 梦话"
                            onClipSaved(
                                RecordedAudioClip(
                                    timestampMs = clipStartTimeMs,
                                    durationSec = durationSec,
                                    peakDb = clipPeakDb,
                                    filePath = clipFile.absolutePath,
                                    tag = tag
                                )
                            )
                        }
                        isRecordingClip = false
                        lastClipEndMs = now
                    }
                }
            }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
        runCatching {
            audioRecord?.stop()
            audioRecord?.release()
        }
        audioRecord = null
    }

    fun consumeMinuteAudioStats(): MinuteAudioStats {
        synchronized(statsLock) {
            if (dbCount == 0) return MinuteAudioStats(avgDb = 25f, peakDb = 25f)
            val avg = (dbSum / dbCount).toFloat()
            val peak = minutePeakDb
            dbSum = 0.0
            dbCount = 0
            minutePeakDb = 25f
            return MinuteAudioStats(avgDb = avg, peakDb = peak)
        }
    }

    private fun calculateDb(samples: ShortArray, count: Int): Float {
        var sumSq = 0.0
        for (i in 0 until count) {
            val v = samples[i].toDouble()
            sumSq += v * v
        }
        val rms = sqrt(sumSq / count)
        if (rms <= 1.0) return 20f
        // 近似环境分贝映射（20dB 极静 ~ 95dB 极响）
        return (20.0 * log10(rms) + 5.0).toFloat().coerceIn(20f, 95f)
    }

    private fun shortsToLittleEndianBytes(samples: ShortArray, count: Int): ByteArray {
        val bb = ByteBuffer.allocate(count * 2).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until count) {
            bb.putShort(samples[i])
        }
        return bb.array()
    }

    private fun saveWavFile(sessionId: Long, timestampMs: Long, pcmData: ByteArray): File? {
        return try {
            val dir = File(context.filesDir, "sleep_clips/session_$sessionId")
            if (!dir.exists()) dir.mkdirs()
            val file = File(dir, "clip_$timestampMs.wav")
            FileOutputStream(file).use { out ->
                out.write(ByteArray(44))
                out.write(pcmData)
            }
            writeWavHeader(file, pcmData.size)
            file
        } catch (_: Exception) {
            null
        }
    }

    private fun writeWavHeader(file: File, pcmDataSize: Int) {
        val totalDataLen = pcmDataSize + 36
        val byteRate = SAMPLE_RATE * 1 * 16 / 8
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray())
            putInt(totalDataLen)
            put("WAVE".toByteArray())
            put("fmt ".toByteArray())
            putInt(16) // Subchunk1Size for PCM
            putShort(1) // AudioFormat = PCM
            putShort(1) // NumChannels = Mono
            putInt(SAMPLE_RATE)
            putInt(byteRate)
            putShort(2) // BlockAlign
            putShort(16) // BitsPerSample
            put("data".toByteArray())
            putInt(pcmDataSize)
        }.array()

        RandomAccessFile(file, "rw").use { raf ->
            raf.seek(0)
            raf.write(header)
        }
    }

    companion object {
        private const val SAMPLE_RATE = 16000
        private const val FRAME_DURATION_MS = 200
        private const val FRAME_SAMPLES = SAMPLE_RATE * FRAME_DURATION_MS / 1000 // 3200
        private const val PRE_ROLL_FRAME_COUNT = 10 // 2 秒预录
        private const val MIN_CLIP_FRAMES = 20 // 至少 4 秒
        private const val MAX_CLIP_FRAMES = 75 // 最长 15 秒
        private const val SILENCE_END_FRAMES = 15 // 连续 3 秒安静则结束
        private const val CLIP_COOLDOWN_MS = 20_000L
        private const val MAX_CLIPS_PER_NIGHT = 30
    }
}
