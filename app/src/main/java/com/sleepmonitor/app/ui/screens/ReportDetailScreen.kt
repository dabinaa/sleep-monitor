package com.sleepmonitor.app.ui.screens

import android.media.MediaPlayer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sleepmonitor.app.data.local.entity.AudioClipEntity
import com.sleepmonitor.app.data.local.entity.SleepEpochEntity
import com.sleepmonitor.app.data.local.entity.SleepSessionEntity
import com.sleepmonitor.app.ui.components.SleepStageChart
import com.sleepmonitor.app.ui.theme.AwakeColor
import com.sleepmonitor.app.ui.theme.DeepSleepColor
import com.sleepmonitor.app.ui.theme.IndigoAccent
import com.sleepmonitor.app.ui.theme.LightSleepColor
import com.sleepmonitor.app.ui.theme.NightSurface
import com.sleepmonitor.app.ui.theme.TextPrimary
import com.sleepmonitor.app.ui.theme.TextSecondary
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ReportDetailScreen(
    session: SleepSessionEntity?,
    epochs: List<SleepEpochEntity>,
    clips: List<AudioClipEntity>,
    onBack: () -> Unit,
    onDeleteClip: (AudioClipEntity) -> Unit
) {
    var playingClipId by remember { mutableStateOf<Long?>(null) }
    var mediaPlayer by remember { mutableStateOf<MediaPlayer?>(null) }

    fun stopPlayback() {
        runCatching {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        }
        mediaPlayer = null
        playingClipId = null
    }

    fun togglePlay(clip: AudioClipEntity) {
        if (playingClipId == clip.id) {
            stopPlayback()
            return
        }
        stopPlayback()
        val file = File(clip.filePath)
        if (!file.exists()) return
        runCatching {
            val mp = MediaPlayer().apply {
                setDataSource(file.absolutePath)
                setOnCompletionListener { stopPlayback() }
                prepare()
                start()
            }
            mediaPlayer = mp
            playingClipId = clip.id
        }
    }

    DisposableEffect(Unit) {
        onDispose { stopPlayback() }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "返回",
                    tint = TextPrimary
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = "睡眠分析报告",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
        }

        if (session == null) {
            Text("记录不存在或已被删除", color = TextSecondary)
            return
        }

        val fullFmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
        val timeFmt = SimpleDateFormat("HH:mm", Locale.getDefault())

        // 综合评分卡
        Card(
            colors = CardDefaults.cardColors(containerColor = NightSurface),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("综合睡眠评分", color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            text = "${fullFmt.format(Date(session.startTimeMs))} ~ ${timeFmt.format(Date(session.endTimeMs))}",
                            color = TextSecondary,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                    Text(
                        text = "${session.sleepScore}",
                        fontSize = 44.sp,
                        fontWeight = FontWeight.Bold,
                        color = IndigoAccent
                    )
                }

                HorizontalDivider(color = Color(0xFF233054))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    StageStatItem("深睡", formatMinutes(session.deepSleepMin), DeepSleepColor)
                    StageStatItem("浅睡", formatMinutes(session.lightSleepMin), LightSleepColor)
                    StageStatItem("清醒", formatMinutes(session.awakeMin), AwakeColor)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "夜间亮屏：${session.screenOnCount} 次",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Text(
                        text = "平均环境音：${session.avgNoiseDb.toInt()} dB",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
        }

        // 深浅睡分期曲线图
        Card(
            colors = CardDefaults.cardColors(containerColor = NightSurface),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text(
                    text = "整晚睡眠分期曲线",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                Spacer(modifier = Modifier.height(12.dp))
                SleepStageChart(epochs = epochs)
            }
        }

        // 打鼾 / 梦话触发录音列表
        Card(
            colors = CardDefaults.cardColors(containerColor = NightSurface),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "夜间声音抓拍（${clips.size} 段）",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )

                if (clips.isEmpty()) {
                    Text(
                        text = "本晚未触发打鼾或异常声音录制，睡眠环境很安静。",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                } else {
                    clips.forEach { clip ->
                        val isPlaying = playingClipId == clip.id
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                IconButton(onClick = { togglePlay(clip) }) {
                                    Icon(
                                        imageVector = if (isPlaying) Icons.Rounded.PauseCircle else Icons.Rounded.PlayCircle,
                                        contentDescription = "播放/暂停",
                                        tint = IndigoAccent
                                    )
                                }
                                Column {
                                    Text(
                                        text = "${timeFmt.format(Date(clip.timestampMs))} · ${clip.tag}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextPrimary
                                    )
                                    Text(
                                        text = "时长 ${clip.durationSec} 秒 · 峰值 ${clip.peakDb.toInt()} dB",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary
                                    )
                                }
                            }
                            IconButton(onClick = {
                                if (isPlaying) stopPlayback()
                                onDeleteClip(clip)
                            }) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "删除音频",
                                    tint = TextSecondary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StageStatItem(label: String, value: String, color: Color) {
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium, color = color)
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = TextPrimary)
    }
}
