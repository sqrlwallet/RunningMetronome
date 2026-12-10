package com.kevan.runningmetronome.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColors = darkColorScheme(
    primary = Ember,
    onPrimary = Color(0xFF2A0E02),
    primaryContainer = Color(0xFF3D1E12),
    onPrimaryContainer = Color(0xFFFFB79C),
    secondary = Color(0xFFFFB79C),
    onSecondary = Color(0xFF2A0E02),
    secondaryContainer = Night3,
    onSecondaryContainer = NightOn,
    tertiary = Sun,
    onTertiary = Color(0xFF2A1B00),
    background = Night0,
    onBackground = NightOn,
    surface = Night0,
    onSurface = NightOn,
    surfaceVariant = Night3,
    onSurfaceVariant = NightOnVariant,
    surfaceContainerLowest = Night0,
    surfaceContainerLow = Night1,
    surfaceContainer = Night1,
    surfaceContainerHigh = Night2,
    surfaceContainerHighest = Night3,
    outline = Night4,
    outlineVariant = Night3,
    error = Color(0xFFFF6B6B),
    onError = Color(0xFF2B0505),
)

private val LightColors = lightColorScheme(
    primary = EmberDeep,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDBCC),
    onPrimaryContainer = Color(0xFF3A1100),
    secondary = Color(0xFF8C4A2F),
    onSecondary = Color.White,
    secondaryContainer = Day3,
    onSecondaryContainer = DayOn,
    tertiary = SunDeep,
    onTertiary = Color.White,
    background = Day0,
    onBackground = DayOn,
    surface = Day0,
    onSurface = DayOn,
    surfaceVariant = Day3,
    onSurfaceVariant = DayOnVariant,
    surfaceContainerLowest = Day1,
    surfaceContainerLow = Day1,
    surfaceContainer = Day1,
    surfaceContainerHigh = Day2,
    surfaceContainerHighest = Day3,
    outline = Day4,
    outlineVariant = Day3,
    error = Color(0xFFC62828),
    onError = Color.White,
)

@Composable
fun RunningMetronomeTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = Typography,
        content = content,
    )
}
