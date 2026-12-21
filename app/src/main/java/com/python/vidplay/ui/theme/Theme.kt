package com.python.vidplay.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.python.vidplay.data.model.ThemeMode

private val VidPlayDarkColorScheme = darkColorScheme(
    primary = BrandCyanDark,
    onPrimary = DarkBg,
    primaryContainer = BrandCyanContainerDark,
    onPrimaryContainer = BrandCyanDark,
    secondary = BrandVioletDark,
    onSecondary = DarkBg,
    secondaryContainer = DarkSurfaceHigh,
    onSecondaryContainer = DarkOnSurface,
    tertiary = BrandErrorDark,
    onTertiary = DarkBg,
    tertiaryContainer = BrandErrorContainerDark,
    onTertiaryContainer = BrandErrorDark,
    background = DarkBg,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainerLowest = DarkBg,
    surfaceContainerLow = DarkSurface,
    surfaceContainer = DarkSurfaceVariant,
    surfaceContainerHigh = DarkSurfaceHigh,
    surfaceContainerHighest = DarkSurfaceHigh,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    error = BrandErrorDark,
    onError = DarkBg,
    errorContainer = BrandErrorContainerDark,
    onErrorContainer = BrandErrorDark
)

private val VidPlayLightColorScheme = lightColorScheme(
    primary = BrandCyanLight,
    onPrimary = LightSurface,
    primaryContainer = BrandCyanContainerLight,
    onPrimaryContainer = BrandCyanLight,
    secondary = BrandVioletLight,
    onSecondary = LightSurface,
    secondaryContainer = LightSurfaceHigh,
    onSecondaryContainer = LightOnSurface,
    tertiary = BrandErrorLight,
    onTertiary = LightSurface,
    tertiaryContainer = BrandErrorContainerLight,
    onTertiaryContainer = BrandErrorLight,
    background = LightBg,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    surfaceContainerLowest = LightSurface,
    surfaceContainerLow = LightBg,
    surfaceContainer = LightSurfaceVariant,
    surfaceContainerHigh = LightSurfaceHigh,
    surfaceContainerHighest = LightSurfaceHigh,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    error = BrandErrorLight,
    onError = LightSurface,
    errorContainer = BrandErrorContainerLight,
    onErrorContainer = BrandErrorLight
)

val VidPlayShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun VidPlayTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    useAdaptiveColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }
    val context = LocalContext.current
    val colorScheme = if (useAdaptiveColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        if (isDark) VidPlayDarkColorScheme else VidPlayLightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = VidPlayTypography,
        shapes = VidPlayShapes,
        content = content
    )
}
