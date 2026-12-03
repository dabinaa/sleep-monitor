package com.sleepmonitor.app.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.sleepmonitor.app.data.preferences.SleepSettings
import com.sleepmonitor.app.ui.theme.AwakeColor
import com.sleepmonitor.app.ui.theme.IndigoAccent
import com.sleepmonitor.app.ui.theme.LightSleepColor
import com.sleepmonitor.app.ui.theme.NightSurface
import com.sleepmonitor.app.ui.theme.NightSurfaceVariant
import com.sleepmonitor.app.ui.theme.TextPrimary
import com.sleepmonitor.app.ui.theme.TextSecondary
import java.util.Locale

@SuppressLint("BatteryLife")
@Composable
fun SettingsAndKeepAliveScreen(
    settings: SleepSettings,
    onUpdateSettings: ((SleepSettings) -> SleepSettings) -> Unit,
    onRequestRuntimePermissions: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var refreshTrigger by remember { mutableIntStateOf(0) }

    // 每次从系统设置页返回时刷新权限状态
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshTrigger++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val micGranted = remember(refreshTrigger) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
    }
    val notificationGranted = remember(refreshTrigger) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }
    val batteryIgnored = remember(refreshTrigger) {
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        pm.isIgnoringBatteryOptimizations(context.packageName)
    }
    val exactAlarmGranted = remember(refreshTrigger) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            am.canScheduleExactAlarms()
        } else {
            true
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "监测设置与后台保活",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = TextPrimary
        )

        // 1. 智能闹钟时间设置
        Card(
            colors = CardDefaults.cardColors(containerColor = NightSurface),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "浅睡期智能闹钟设置",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = String.format(
                            Locale.getDefault(),
                            "目标起床时间：%02d:%02d",
                            settings.alarmHour,
                            settings.alarmMinute
                        ),
                        style = MaterialTheme.typography.titleMedium,
                        color = IndigoAccent
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onClick = {
                            onUpdateSettings { s -> s.copy(alarmHour = (s.alarmHour + 23) % 24) }
                        }) { Text("-1时") }
                        OutlinedButton(onClick = {
                            onUpdateSettings { s -> s.copy(alarmHour = (s.alarmHour + 1) % 24) }
                        }) { Text("+1时") }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    OutlinedButton(onClick = {
                        onUpdateSettings { s ->
                            val nextMin = (s.alarmMinute + 55) % 60
                            s.copy(alarmMinute = nextMin)
                        }
                    }) { Text("-5分") }
                    Spacer(modifier = Modifier.width(6.dp))
                    OutlinedButton(onClick = {
                        onUpdateSettings { s ->
                            val nextMin = (s.alarmMinute + 5) % 60
                            s.copy(alarmMinute = nextMin)
                        }
                    }) { Text("+5分") }
                }

                Text(
                    text = "智能唤醒窗口：提前 ${settings.alarmWindowMinutes} 分钟",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Slider(
                    value = settings.alarmWindowMinutes.toFloat(),
                    onValueChange = { v ->
                        onUpdateSettings { it.copy(alarmWindowMinutes = v.toInt()) }
                    },
                    valueRange = 10f..45f,
                    steps = 6
                )
            }
        }

        // 2. 声音与体动灵敏度设置
        Card(
            colors = CardDefaults.cardColors(containerColor = NightSurface),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "声音与床垫体动灵敏度",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )

                Text(
                    text = "打鼾/梦话触发录音阈值：${settings.snoreThresholdDb.toInt()} dB（数值越低越灵敏）",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Slider(
                    value = settings.snoreThresholdDb,
                    onValueChange = { v ->
                        onUpdateSettings { it.copy(snoreThresholdDb = v) }
                    },
                    valueRange = 42f..70f
                )

                Text(
                    text = "床垫体动灵敏度（偏硬床垫建议选高，偏软记忆棉选标准/低）",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val options = listOf(0.7f to "低", 1.0f to "标准", 1.4f to "高")
                    options.forEach { (value, label) ->
                        FilterChip(
                            selected = kotlin.math.abs(settings.movementSensitivity - value) < 0.1f,
                            onClick = { onUpdateSettings { it.copy(movementSensitivity = value) } },
                            label = { Text(label) }
                        )
                    }
                }
            }
        }

        // 3. 权限与保活自检清单
        Card(
            colors = CardDefaults.cardColors(containerColor = NightSurface),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "权限与防杀后台自检",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )

                PermissionCheckRow(
                    title = "麦克风与通知权限",
                    granted = micGranted && notificationGranted,
                    actionText = "去授权",
                    onAction = onRequestRuntimePermissions
                )

                PermissionCheckRow(
                    title = "忽略电池优化（核心保活）",
                    granted = batteryIgnored,
                    actionText = "去开启",
                    onAction = {
                        val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                            data = Uri.parse("package:${context.packageName}")
                        }
                        runCatching { context.startActivity(intent) }
                            .onFailure { openAppDetails(context) }
                    }
                )

                PermissionCheckRow(
                    title = "精确闹钟权限（兜底唤醒）",
                    granted = exactAlarmGranted,
                    actionText = "去设置",
                    onAction = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                data = Uri.parse("package:${context.packageName}")
                            }
                            runCatching { context.startActivity(intent) }
                                .onFailure { openAppDetails(context) }
                        }
                    }
                )

                Button(
                    onClick = { openAppDetails(context) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = NightSurfaceVariant),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("打开系统「应用详情」设置自启动/省电策略", color = IndigoAccent)
                }
            }
        }

        // 4. 国产 ROM 保活小贴士
        Card(
            colors = CardDefaults.cardColors(containerColor = NightSurface),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "国产手机防半夜杀后台指南",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                Text(
                    text = "• 小米 / 澎湃 OS：应用详情 → 省电策略设为「无限制」+ 开启「允许自启动」+ 多任务卡片下拉加锁。\n" +
                        "• 华为 / 鸿蒙：设置 → 应用启动管理 → 关闭自动管理，改为「手动管理」全开。\n" +
                        "• OPPO / 一加 / Realme：应用信息 → 耗电管理 → 开启「允许完全后台行为」。\n" +
                        "• vivo / iQOO：应用信息 → 耗电 → 后台耗电管理设为「允许后台高耗电」。",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    lineHeight = 20.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun PermissionCheckRow(
    title: String,
    granted: Boolean,
    actionText: String,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = if (granted) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                contentDescription = null,
                tint = if (granted) LightSleepColor else AwakeColor
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = TextPrimary
            )
        }
        if (granted) {
            Text("已就绪", style = MaterialTheme.typography.labelMedium, color = LightSleepColor)
        } else {
            OutlinedButton(onClick = onAction) {
                Text(actionText)
            }
        }
    }
}

private fun openAppDetails(context: Context) {
    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
        data = Uri.parse("package:${context.packageName}")
    }
    runCatching { context.startActivity(intent) }
}
