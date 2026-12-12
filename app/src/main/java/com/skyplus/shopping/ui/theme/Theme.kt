package com.skyplus.shopping.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * The approved colour schemes — Deep Navy, Soft Ivory, Sage Green and Champagne (Decision 1,
 * 11 December 2026).
 *
 * Two rules govern this file:
 *
 * 1. Light surfaces carry dark ink; dark surfaces carry light ink. The previous dark scheme used the
 *    same indigo for `primary` in both themes, which measured 1.82:1 as text on the dark background
 *    and is why dark mode looked washed out.
 * 2. An accent never carries text of its own lightness. Champagne takes Deep Navy on top (8.02:1)
 *    and never white (1.81:1); Sage takes Deep Navy (9.45:1).
 *
 * Ratios for every pair below are computed, not estimated. See the audit document, section 7.
 */
private val LightScheme = lightColorScheme(
    // Deep Navy is the ink and the primary surface. White on it is 14.55:1.
    primary = BrandDeepNavy,
    onPrimary = BrandWhite,
    // Sage is the calm container. Navy on it is 9.45:1.
    primaryContainer = BrandSage,
    onPrimaryContainer = BrandDeepNavy,
    // Approved (option A): Champagne is the accent role, with Deep Navy on top at 8.02:1.
    // The screens that used `secondary` as ink now read onSurfaceVariant, because Champagne
    // cannot carry text on a light surface at 1.81:1.
    secondary = BrandChampagne,
    onSecondary = BrandDeepNavy,
    secondaryContainer = BrandSage,
    onSecondaryContainer = BrandDeepNavy,
    // tertiary mirrors the accent so the existing call sites keep the same gold. Re-point this at
    // Sage once Phases 3 to 5 have moved those call sites onto the new components.
    tertiary = BrandChampagne,
    onTertiary = BrandDeepNavy,
    tertiaryContainer = BrandChampagneTint,
    onTertiaryContainer = BrandDeepNavy,
    background = BrandSoftIvory,
    onBackground = BrandDeepNavy,
    surface = BrandWhite,
    onSurface = BrandDeepNavy,
    surfaceVariant = BrandSurfaceVariant,
    onSurfaceVariant = BrandInkSecondary,
    outline = BrandOutline,
    outlineVariant = BrandHairline,
    error = BrandError,
    onError = BrandWhite,
    errorContainer = BrandErrorContainer,
    onErrorContainer = BrandOnErrorContainer,
    scrim = Color.Black,
    inverseSurface = BrandDeepNavy,
    inverseOnSurface = BrandWhite,
    inversePrimary = BrandSage,
    surfaceTint = BrandSage
)

private val DarkScheme = darkColorScheme(
    // In dark mode the roles invert: Sage becomes the primary and Navy becomes its content.
    primary = BrandSage,
    onPrimary = BrandDeepNavy,
    primaryContainer = DarkSurfaceContainer,
    onPrimaryContainer = DarkOnBackground,
    secondary = BrandChampagne,
    onSecondary = BrandDeepNavy,
    secondaryContainer = DarkSurfaceContainer,
    onSecondaryContainer = DarkOnBackground,
    tertiary = BrandChampagne,
    onTertiary = BrandDeepNavy,
    tertiaryContainer = DarkSurfaceElevated,
    onTertiaryContainer = DarkOnBackground,
    background = DarkBackground,
    onBackground = DarkOnBackground,
    surface = DarkSurface,
    onSurface = DarkOnBackground,
    surfaceVariant = DarkSurfaceElevated,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkOutline,
    outlineVariant = DarkHairline,
    error = DarkError,
    onError = BrandDeepNavy,
    errorContainer = DarkErrorContainer,
    onErrorContainer = DarkOnErrorContainer,
    scrim = Color.Black,
    inverseSurface = DarkOnBackground,
    inverseOnSurface = DarkSurface,
    inversePrimary = BrandDeepNavy,
    surfaceTint = BrandSage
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
