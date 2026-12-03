package com.sleepmonitor.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sleepmonitor.app.data.preferences.SleepSettings
import com.sleepmonitor.app.service.MonitoringLiveState
import com.sleepmonitor.app.ui.theme.AwakeColor
import com.sleepmonitor.app.ui.theme.DangerRed
import com.sleepmonitor.app.ui.theme.IndigoAccent
import com.sleepmonitor.app.ui.theme.LightSleepColor
import com.sleepmonitor.app.ui.theme.NightSurface
import com.sleepmonitor.app.ui.theme.NightSurfaceVariant
import com.sleepmonitor.app.ui.theme.TextPrimary
import com.sleepmonitor.app.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(
    liveState: MonitoringLiveState,
    settings: SleepSettings,
    onRequestStartMonitoring: () -> Unit,
    onStopMonitoring: () -> Unit,
    onDismissAlarm: () -> Unit,
    onToggleAlarm: (Boolean) -> Unit,
    onToggleRecording: (Boolean) -> Unit,
    onGoToSettings: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = if (liveState.isMonitoring) "正在守护你的睡眠" else "今晚准备睡个好觉",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = TextPrimary
        )

        if (liveState.isAlarmRinging) {
            AlarmRingingCard(
                onDismissAlarm = onDismissAlarm,
                onStopAll = {
                    onDismissAlarm()
                    onStopMonitoring()
                }
            )
        }

        if (liveState.isMonitoring) {
            LiveMonitoringCard(liveState = liveState)
        } else {
            BedtimeTipsCard(onGoToSettings = onGoToSettings)
        }

        // 智能闹钟快捷卡片
        Card(
            colors = CardDefaults.cardColors(containerColor = NightSurface),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Alarm,
                        contentDescription = null,
                        tint = IndigoAccent
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "浅睡期智能闹钟",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        val alarmText = String.format(
                            Locale.getDefault(),
                            "目标 %02d:%02d（提前 %d 分钟浅睡唤醒）",
                            settings.alarmHour,
                            settings.alarmMinute,
                            settings.alarmWindowMinutes
                        )
                        Text(
                            text = if (settings.smartAlarmEnabled) alarmText else "已关闭",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
                Switch(
                    checked = settings.smartAlarmEnabled,
                    onCheckedChange = onToggleAlarm,
                    enabled = !liveState.isMonitoring
                )
            }
        }

        // 打鼾/梦话触发录音快捷开关
        Card(
            colors = CardDefaults.cardColors(containerColor = NightSurface),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Mic,
                        contentDescription = null,
                        tint = LightSleepColor
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "打鼾 / 梦话触发录音",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = "超过 ${settings.snoreThresholdDb.toInt()} dB 自动录制（纯本地保存）",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
                Switch(
                    checked = settings.recordingEnabled,
                    onCheckedChange = onToggleRecording
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // 主操作大按钮
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            if (!liveState.isMonitoring) {
                Button(
                    onClick = onRequestStartMonitoring,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(60.dp),
                    shape = RoundedCornerShape(30.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = IndigoAccent)
                ) {
                    Icon(Icons.Rounded.Bedtime, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "开始夜间监测",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            } else {
                Button(
                    onClick = onStopMonitoring,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(60.dp),
                    shape = RoundedCornerShape(30.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = DangerRed)
                ) {
                    Icon(Icons.Rounded.Stop, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "起床 · 结束并生成报告",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun AlarmRingingCard(
    onDismissAlarm: () -> Unit,
    onStopAll: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFF3A2418)),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.NotificationsActive,
                    contentDescription = null,
                    tint = AwakeColor,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "浅睡期智能闹钟响铃中",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = AwakeColor
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = onDismissAlarm,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = NightSurfaceVariant)
                ) {
                    Text("仅关闭闹钟", color = TextPrimary)
                }
                Button(
                    onClick = onStopAll,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = AwakeColor)
                ) {
                    Text("起床看报告", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun LiveMonitoringCard(liveState: MonitoringLiveState) {
    val hours = liveState.elapsedSec / 3600
    val minutes = (liveState.elapsedSec % 3600) / 60
    val seconds = liveState.elapsedSec % 60
    val elapsedFormatted = String.format(Locale.getDefault(), "%02d:%02d:%02d", hours, minutes, seconds)

    Card(
        colors = CardDefaults.cardColors(containerColor = NightSurface),
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(IndigoAccent.copy(alpha = 0.16f))
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Text(
                    text = "当前估算状态：${liveState.currentStage.label}",
                    color = IndigoAccent,
                    style = MaterialTheme.typography.labelLarge
                )
            }

            Text(
                text = elapsedFormatted,
                fontSize = 42.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                MetricPill(
                    label = "实时音量",
                    value = "${liveState.currentDb.toInt()} dB"
                )
                MetricPill(
                    label = "体动指数",
                    value = String.format(Locale.getDefault(), "%.1f", liveState.currentMovement)
                )
                MetricPill(
                    label = "触发录音",
                    value = "${liveState.recordedClipCount} 段"
                )
            }

            if (liveState.targetAlarmTimeMs > 0L) {
                val fmt = SimpleDateFormat("HH:mm", Locale.getDefault())
                Text(
                    text = "兜底闹钟：${fmt.format(Date(liveState.targetAlarmTimeMs))} · 夜间亮屏 ${liveState.screenOnCount} 次",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }
    }
}

@Composable
private fun MetricPill(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = TextPrimary)
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
    }
}

@Composable
private fun BedtimeTipsCard(onGoToSettings: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = NightSurface),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = IndigoAccent)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "单人枕边监测摆放建议",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
            }
            Text(
                text = "• 将手机屏幕朝下放在枕头旁或床垫边缘，不要被厚被子捂住麦克风。\n" +
                    "• 建议连接充电器使用，整晚监测更安心。\n" +
                    "• 首次使用请到「设置与保活」开启电池白名单，防止半夜被系统杀后台。",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                lineHeight = 20.sp
            )
            Button(
                onClick = onGoToSettings,
                colors = ButtonDefaults.buttonColors(containerColor = NightSurfaceVariant),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("检查权限与防杀后台设置", color = IndigoAccent)
            }
        }
    }
}
