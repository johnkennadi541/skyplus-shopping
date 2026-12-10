package com.skyplus.shopping.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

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

/**
 * The `raised` step of the surface ladder, for whichever theme is active.
 *
 * A `ColorScheme` has no slot for a fourth surface, and adding one would mean changing the scheme
 * itself, so the step is exposed here instead. The decision is made from the surface colour's own
 * luminance rather than from [isSystemInDarkTheme], so it stays correct when a caller passes an
 * explicit `darkTheme` to [SkyPlusShoppingTheme] - which is exactly what a preview or a test does.
 */
@Composable
fun skyRaisedSurface(): Color =
    if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) {
        SkySurfaceRaisedDark
    } else {
        SkySurfaceRaisedLight
    }

/**
 * The focus ring for a field that is being edited. Never used at rest: a border that is always
 * drawn is decoration, and this app draws none.
 */
@Composable
fun skyFocusOutline(): Color =
    if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) {
        SkyOutlineFocusDark
    } else {
        SkyOutlineFocusLight
    }
