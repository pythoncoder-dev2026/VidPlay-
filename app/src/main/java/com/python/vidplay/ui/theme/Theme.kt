package com.python.vidplay.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val VidPlayDarkColorScheme = darkColorScheme(
    primary = CyanElectric,
    onPrimary = ObsidianBg,
    primaryContainer = CyanContainer,
    onPrimaryContainer = CyanElectric,
    secondary = VioletGlow,
    onSecondary = TextPrimary,
    secondaryContainer = ObsidianSurfaceBright,
    onSecondaryContainer = TextPrimary,
    tertiary = CoralPulse,
    onTertiary = ObsidianBg,
    tertiaryContainer = CoralContainer,
    onTertiaryContainer = CoralPulse,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = ObsidianSurface,
    onSurface = TextPrimary,
    surfaceVariant = ObsidianSurfaceVariant,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceVariant,
    surfaceContainerHigh = ObsidianSurfaceBright,
    outline = OutlineSubtle,
    outlineVariant = TextMuted,
    error = CoralPulse,
    onError = ObsidianBg
)

val VidPlayShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun VidPlayTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = VidPlayDarkColorScheme,
        typography = VidPlayTypography,
        shapes = VidPlayShapes,
        content = content
    )
}
