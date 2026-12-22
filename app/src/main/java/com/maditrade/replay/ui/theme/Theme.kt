package com.maditrade.replay.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ColorElevated = androidx.compose.ui.graphics.Color(0xFF1E222D)

private val AmberTerminalColorScheme = darkColorScheme(
    primary = AmberPrimary,
    onPrimary = BgObsidian,
    primaryContainer = AmberDim,
    onPrimaryContainer = AmberBright,
    secondary = AccentCyan,
    onSecondary = BgObsidian,
    secondaryContainer = BgSurface2,
    onSecondaryContainer = AccentCyan,
    tertiary = AccentPurple,
    onTertiary = BgObsidian,
    background = BgObsidian,
    onBackground = TextPrimary,
    surface = BgSurface0,
    onSurface = TextPrimary,
    surfaceVariant = BgSurface1,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = BgObsidian,
    surfaceContainerLow = BgSurface0,
    surfaceContainer = BgSurface1,
    surfaceContainerHigh = BgSurface2,
    surfaceContainerHighest = ColorElevated,
    outline = LineStrong,
    outlineVariant = LineSubtle,
    error = DownRed,
    onError = BgObsidian
)

val ReplayShapes = Shapes(
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(10.dp),
    large = RoundedCornerShape(14.dp),
    extraLarge = RoundedCornerShape(20.dp)
)

@Composable
fun ReplayTrainerTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AmberTerminalColorScheme,
        typography = ReplayTypography,
        shapes = ReplayShapes,
        content = content
    )
}
