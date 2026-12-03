package com.sleepmonitor.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val NightBackground = Color(0xFF0B1020)
val NightSurface = Color(0xFF141C33)
val NightSurfaceVariant = Color(0xFF1D2744)
val IndigoAccent = Color(0xFF7C8BFF)
val DeepSleepColor = Color(0xFF4C6FFF)
val LightSleepColor = Color(0xFF45C4B0)
val AwakeColor = Color(0xFFFFB74D)
val DangerRed = Color(0xFFFF6B6B)
val TextPrimary = Color(0xFFEAF0FF)
val TextSecondary = Color(0xFF9AA8CC)

private val SleepDarkColorScheme = darkColorScheme(
    primary = IndigoAccent,
    onPrimary = Color(0xFF0B1020),
    secondary = LightSleepColor,
    onSecondary = Color(0xFF0B1020),
    tertiary = AwakeColor,
    background = NightBackground,
    onBackground = TextPrimary,
    surface = NightSurface,
    onSurface = TextPrimary,
    surfaceVariant = NightSurfaceVariant,
    onSurfaceVariant = TextSecondary,
    error = DangerRed
)

@Composable
fun SleepMonitorTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = SleepDarkColorScheme,
        content = content
    )
}
