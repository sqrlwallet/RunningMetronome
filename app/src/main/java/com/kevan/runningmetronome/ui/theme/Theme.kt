package com.kevan.runningmetronome.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val BlackGalaxyColors = darkColorScheme(
    primary = Ember,
    onPrimary = Color(0xFF140500),
    primaryContainer = Color(0xFF2B140C),
    onPrimaryContainer = EmberGlow,
    secondary = EmberGlow,
    onSecondary = Color(0xFF140500),
    secondaryContainer = GalaxySurface2,
    onSecondaryContainer = Starlight,
    tertiary = Sun,
    onTertiary = Color(0xFF1F1400),
    background = GalaxyBlack,
    onBackground = Starlight,
    surface = GalaxyBlack,
    onSurface = Starlight,
    surfaceVariant = GalaxySurface2,
    onSurfaceVariant = StarlightMuted,
    surfaceContainerLowest = GalaxySurface0,
    surfaceContainerLow = GalaxySurface1,
    surfaceContainer = GalaxySurface1,
    surfaceContainerHigh = GalaxySurface2,
    surfaceContainerHighest = GalaxySurface2,
    outline = GalaxyBorder,
    outlineVariant = GalaxyBorderSubtle,
    error = Color(0xFFFF6B6B),
    onError = Color(0xFF2B0505),
)

@Composable
fun RunningMetronomeTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = BlackGalaxyColors,
        typography = Typography,
        content = content,
    )
}
