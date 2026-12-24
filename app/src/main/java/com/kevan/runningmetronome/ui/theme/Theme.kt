package com.kevan.runningmetronome.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val SplitColors = darkColorScheme(
    primary = Lime,
    onPrimary = Ink,
    background = Ink,
    onBackground = Paper,
    surface = Ink,
    onSurface = Paper,
    surfaceVariant = Ink,
    onSurfaceVariant = Paper,
    surfaceContainerLow = Ink,
    surfaceContainerHighest = Olive,
    outline = Olive,
)

@Composable
fun RunningMetronomeTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = SplitColors, content = content)
}
