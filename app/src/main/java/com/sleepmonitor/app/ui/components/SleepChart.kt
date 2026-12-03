package com.sleepmonitor.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.sleepmonitor.app.data.local.entity.SleepEpochEntity
import com.sleepmonitor.app.data.model.SleepStage
import com.sleepmonitor.app.ui.theme.AwakeColor
import com.sleepmonitor.app.ui.theme.DeepSleepColor
import com.sleepmonitor.app.ui.theme.LightSleepColor
import com.sleepmonitor.app.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 睡眠分期阶梯曲线图（Hypnogram）：
 * 纵轴自上而下依次为 清醒 / 浅睡 / 深睡，横轴为时间
 */
@Composable
fun SleepStageChart(
    epochs: List<SleepEpochEntity>,
    modifier: Modifier = Modifier
) {
    if (epochs.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(160.dp),
            contentAlignment = Alignment.Center
        ) {
            Text("暂无分期采样数据", color = TextSecondary)
        }
        return
    }

    val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
    val startLabel = timeFormat.format(Date(epochs.first().timestampMs))
    val midLabel = timeFormat.format(Date(epochs[epochs.size / 2].timestampMs))
    val endLabel = timeFormat.format(Date(epochs.last().timestampMs))

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            LegendDot(color = AwakeColor, label = "清醒")
            LegendDot(color = LightSleepColor, label = "浅睡")
            LegendDot(color = DeepSleepColor, label = "深睡")
        }

        Spacer(modifier = Modifier.height(12.dp))

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(160.dp)
        ) {
            val w = size.width
            val h = size.height
            val padV = 16.dp.toPx()
            val usableH = h - padV * 2

            val yAwake = padV
            val yLight = padV + usableH * 0.5f
            val yDeep = padV + usableH

            // 三条水平参考线
            val gridColor = Color(0xFF283558)
            drawLine(gridColor, Offset(0f, yAwake), Offset(w, yAwake), strokeWidth = 1.dp.toPx())
            drawLine(gridColor, Offset(0f, yLight), Offset(w, yLight), strokeWidth = 1.dp.toPx())
            drawLine(gridColor, Offset(0f, yDeep), Offset(w, yDeep), strokeWidth = 1.dp.toPx())

            fun stageToY(stage: SleepStage): Float = when (stage) {
                SleepStage.AWAKE -> yAwake
                SleepStage.LIGHT -> yLight
                SleepStage.DEEP -> yDeep
            }

            fun stageToColor(stage: SleepStage): Color = when (stage) {
                SleepStage.AWAKE -> AwakeColor
                SleepStage.LIGHT -> LightSleepColor
                SleepStage.DEEP -> DeepSleepColor
            }

            if (epochs.size == 1) {
                val stage = SleepStage.fromName(epochs.first().stage)
                drawCircle(
                    color = stageToColor(stage),
                    radius = 6.dp.toPx(),
                    center = Offset(w / 2f, stageToY(stage))
                )
                return@Canvas
            }

            val stepX = w / (epochs.size - 1).toFloat()

            // 分段绘制彩色折线
            for (i in 0 until epochs.lastIndex) {
                val s1 = SleepStage.fromName(epochs[i].stage)
                val s2 = SleepStage.fromName(epochs[i + 1].stage)
                val x1 = i * stepX
                val y1 = stageToY(s1)
                val x2 = (i + 1) * stepX
                val y2 = stageToY(s2)

                val path = Path().apply {
                    moveTo(x1, y1)
                    lineTo(x2, y1)
                    lineTo(x2, y2)
                }
                drawPath(
                    path = path,
                    color = stageToColor(s1),
                    style = Stroke(
                        width = 3.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(startLabel, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            Text(midLabel, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            Text(endLabel, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(color, CircleShape)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = TextSecondary)
    }
}
