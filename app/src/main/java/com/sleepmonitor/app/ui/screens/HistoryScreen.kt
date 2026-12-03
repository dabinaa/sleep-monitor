package com.sleepmonitor.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sleepmonitor.app.data.local.entity.SleepSessionEntity
import com.sleepmonitor.app.ui.theme.DeepSleepColor
import com.sleepmonitor.app.ui.theme.IndigoAccent
import com.sleepmonitor.app.ui.theme.LightSleepColor
import com.sleepmonitor.app.ui.theme.NightSurface
import com.sleepmonitor.app.ui.theme.TextPrimary
import com.sleepmonitor.app.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HistoryScreen(
    sessions: List<SleepSessionEntity>,
    onOpenReport: (Long) -> Unit,
    onDeleteSession: (Long) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        Text(
            text = "历史睡眠记录",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = TextPrimary
        )
        Spacer(modifier = Modifier.height(12.dp))

        if (sessions.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "还没有睡眠记录，今晚在首页点击开始监测吧",
                    color = TextSecondary
                )
            }
            return
        }

        val dateFmt = SimpleDateFormat("MM月dd日 EEEE", Locale.CHINA)
        val timeFmt = SimpleDateFormat("HH:mm", Locale.getDefault())

        LazyColumn(
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(sessions, key = { it.id }) { session ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = NightSurface),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenReport(session.id) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = dateFmt.format(Date(session.startTimeMs)),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            )
                            Text(
                                text = "${timeFmt.format(Date(session.startTimeMs))} - ${timeFmt.format(Date(session.endTimeMs))}  ·  共 ${formatMinutes(session.totalDurationMin)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(
                                    text = "深睡 ${formatMinutes(session.deepSleepMin)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = DeepSleepColor
                                )
                                Text(
                                    text = "浅睡 ${formatMinutes(session.lightSleepMin)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = LightSleepColor
                                )
                                Text(
                                    text = "录音 ${session.snoreCount} 段",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = TextSecondary
                                )
                            }
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "${session.sleepScore}分",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = IndigoAccent
                            )
                            IconButton(onClick = { onDeleteSession(session.id) }) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "删除记录",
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

fun formatMinutes(totalMin: Int): String {
    val h = totalMin / 60
    val m = totalMin % 60
    return if (h > 0) "${h}小时${m}分" else "${m}分钟"
}
