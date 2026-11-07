package com.kai.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.kai.app.data.prefs.ThemeMode

// Kai's default look is dark; the Material color scheme is derived from the
// Tailwind palette so every Material 3 component inherits the brand look.
private val KaiDarkColorScheme = darkColorScheme(
    primary = KaiBlue,
    onPrimary = Color.White,
    primaryContainer = KaiBlue,
    onPrimaryContainer = Color.White,
    secondary = KaiOrange,
    onSecondary = Color.White,
    secondaryContainer = KaiOrange,
    onSecondaryContainer = Color.White,
    tertiary = KaiPurple,
    onTertiary = Color.White,
    background = KaiBackground,
    onBackground = KaiOnSurface,
    surface = KaiSurface,
    onSurface = KaiOnSurface,
    surfaceVariant = KaiSurfaceVariant,
    onSurfaceVariant = KaiTextSecondary,
    surfaceContainer = KaiSurface,
    surfaceContainerHigh = KaiSurfaceVariant,
    surfaceContainerHighest = KaiSurfaceVariantHigh,
    outline = KaiOutline,
    outlineVariant = KaiDivider,
    error = KaiError,
    onError = Color.White,
)

private val KaiLightColorScheme = lightColorScheme(
    primary = KaiBlue,
    onPrimary = Color.White,
    primaryContainer = KaiBlue,
    onPrimaryContainer = Color.White,
    secondary = KaiOrange,
    onSecondary = Color.White,
    secondaryContainer = KaiOrange,
    onSecondaryContainer = Color.White,
    tertiary = KaiPurple,
    onTertiary = Color.White,
    background = Color(0xFFF7F7FA),
    onBackground = Color(0xFF111114),
    surface = Color.White,
    onSurface = Color(0xFF111114),
    surfaceVariant = Color(0xFFE9E9EE),
    onSurfaceVariant = Color(0xFF44444C),
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color(0xFFF0F0F4),
    surfaceContainerHighest = Color(0xFFE9E9EE),
    outline = Color(0x22000000),
    outlineVariant = Color(0x14000000),
    error = KaiError,
    onError = Color.White,
)

@Composable
fun KaiTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit,
) {
    val dark = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    MaterialTheme(
        colorScheme = if (dark) KaiDarkColorScheme else KaiLightColorScheme,
        typography = KaiTypography,
        content = content,
    )
}
