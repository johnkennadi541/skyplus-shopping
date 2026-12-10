package com.skyplus.shopping.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

// Internal rather than private: the surface-role regression tests in ThemeContrastTest assert the
// five container roles directly, and a file-private scheme cannot be reached from another file.
internal val LightScheme = lightColorScheme(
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
    // The five surface-container roles are otherwise left at the Material 3 baseline - a purple-tinted
    // set (#F3EDF7, #ECE6F0, #E6E0E9, ...) that belongs to no SKYPLUS token. Every dialog, the
    // item-editor sheet, the navigation bar and the six default-filled cards are painted from these
    // roles, so leaving them unset kept those surfaces off-palette and put the dialog body text at
    // 3.88:1 against its own container, below the floor this theme is meant to hold.
    //
    // Three roles collapse to the page tone on purpose. Giving `surfaceContainer` its own step would
    // put the navigation-bar label at 3.86:1; the flat ladder is what keeps it at 4.55:1.
    surfaceContainerLowest = SkySurfaceLight,
    surfaceContainerLow = SkyBackgroundLight,
    surfaceContainer = SkyBackgroundLight,
    surfaceContainerHigh = SkyBackgroundLight,
    surfaceContainerHighest = SkySurfaceVariantLight,
    error = SkyNegative,
    onError = Color.White
)

internal val DarkScheme = darkColorScheme(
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
    // Same reasoning as the light scheme. `surfaceContainerHighest` is deliberately the same pair
    // `skyCardSurface()` returns, so all nine filled cards share one colour instead of two.
    surfaceContainerLowest = SkyBackgroundDark,
    surfaceContainerLow = SkySurfaceDark,
    surfaceContainer = SkySurfaceDark,
    surfaceContainerHigh = SkySurfaceDark,
    surfaceContainerHighest = SkySurfaceRaisedDark,
    // Light red, because this scheme's surfaces are dark: SkyNegative measures 3.03:1 here, below
    // the 4.5:1 floor. See the note on SkyNegativeDark.
    error = SkyNegativeDark,
    // The pair follows the colour. Error is never used as a container in this app, but if it ever
    // is, white on this red would be 2.77:1 while dark ink is 6.45:1.
    onError = SkyInkLight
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
 * Which branch [skyCardSurface] takes. Split out as a pure function so a JVM test can assert both
 * themes without a Compose runtime, the same way [com.skyplus.shopping.ui.motionDurationOrZero]
 * carries the motion decision.
 */
internal fun skyCardSurfaceFor(isDark: Boolean): Color =
    if (isDark) SkySurfaceRaisedDark else SkySurfaceVariantLight

/**
 * The surface a card sits on, for whichever theme is active.
 *
 * [skyRaisedSurface] is the wrong value for a card in light: it is `#FFFFFF`, the same as the page
 * surface, so a card painted with it loses its edge against the `#F8FAFC` background - 1.05:1, which
 * is invisible. A card needs the grey step (`#E2E8F0`) in light and the raised step (`#243043`) in
 * dark, and no single existing accessor returns that pair. Hence this one.
 *
 * `skyRaisedSurface()` is deliberately left alone: it is used for sheets and fields, where a white
 * fill on a white page is the intended look.
 */
@Composable
fun skyCardSurface(): Color =
    skyCardSurfaceFor(MaterialTheme.colorScheme.surface.luminance() < 0.5f)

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

/**
 * The positive / "money saved, under budget" colour for the current theme.
 *
 * A `ColorScheme` has no slot for a success colour - Material only gives error a place - so this is
 * exposed as an accessor for the same reason as [skyRaisedSurface]. Without it, a screen has no way
 * to pick the accessible value and would reach for the light one on a dark background, which is
 * exactly the failure this exists to prevent.
 */
@Composable
fun skyPositive(): Color =
    if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) {
        SkyPositiveDark
    } else {
        SkyPositive
    }
