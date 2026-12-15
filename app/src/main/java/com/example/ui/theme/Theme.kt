package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val EsportsColorScheme = darkColorScheme(
    primary = GoldPrimary,
    onPrimary = ObsidianBg,
    primaryContainer = GoldMuted,
    onPrimaryContainer = GoldBright,
    secondary = NeonCyan,
    onSecondary = ObsidianBg,
    secondaryContainer = CarbonElevated,
    onSecondaryContainer = TextPrimary,
    tertiary = NeonAmber,
    onTertiary = ObsidianBg,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = ObsidianSurface,
    onSurface = TextPrimary,
    surfaceVariant = CarbonCard,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = CarbonCard,
    surfaceContainerHigh = CarbonElevated,
    outline = CarbonBorder,
    outlineVariant = GoldMuted,
    error = NeonCrimson,
    onError = TextPrimary
)

val EsportsShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun EsportsProTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = EsportsColorScheme,
        typography = EsportsTypography,
        shapes = EsportsShapes,
        content = content
    )
}
