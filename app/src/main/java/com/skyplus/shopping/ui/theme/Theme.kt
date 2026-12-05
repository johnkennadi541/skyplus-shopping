package com.skyplus.shopping.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightScheme = lightColorScheme(
    primary = SkyIndigo,
    onPrimary = Color.White,
    primaryContainer = SkyIndigo,
    onPrimaryContainer = Color.White,
    secondary = SkyTeal,
    onSecondary = Color.White,
    secondaryContainer = SkyTeal,
    onSecondaryContainer = Color.White,
    tertiary = SkyYellow,
    onTertiary = SkyIndigo,
    background = SkyBackgroundLight,
    onBackground = SkyInkLight,
    surface = SkySurfaceLight,
    onSurface = SkyInkLight,
    surfaceVariant = SkySurfaceVariantLight,
    onSurfaceVariant = SkyMutedLight,
    outline = SkyOutlineLight,
    error = SkyNegative,
    onError = Color.White
)

private val DarkScheme = darkColorScheme(
    primary = SkyIndigo,
    onPrimary = Color.White,
    primaryContainer = SkyIndigo,
    onPrimaryContainer = Color.White,
    secondary = SkyTeal,
    onSecondary = Color.White,
    secondaryContainer = SkyTeal,
    onSecondaryContainer = Color.White,
    tertiary = SkyYellow,
    onTertiary = SkyIndigo,
    background = SkyBackgroundDark,
    onBackground = SkyInkDark,
    surface = SkySurfaceDark,
    onSurface = SkyInkDark,
    surfaceVariant = SkySurfaceDark,
    onSurfaceVariant = SkyMutedDark,
    outline = SkyOutlineDark,
    error = SkyNegative,
    onError = Color.White
)

@Composable
fun SkyPlusShoppingTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkScheme else LightScheme,
        typography = SkyTypography,
        shapes = SkyShapes,
        content = content
    )
}
