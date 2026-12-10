package com.skyplus.shopping.ui.theme

import androidx.compose.ui.graphics.*
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Locks the WCAG AA contrast floor into the theme, so a future colour tweak cannot quietly undo it.
 *
 * This is a pure JVM test: it computes relative luminance from the token values and needs no device,
 * no emulator and no Compose runtime. It is the only kind of accessibility check this environment
 * can actually execute, which is exactly why it is worth having.
 *
 * The ratios asserted here are the same ones quoted in the KDoc of `SkyNegativeDark` and in the
 * surface-ladder note in `Color.kt`. If someone changes a colour, this test fails and the numbers in
 * those comments become wrong at the same moment, which is the point.
 */
class ThemeContrastTest {

    /** WCAG 2.1 body text. Anything a user must read has to clear this. */
    private val bodyTextFloor = 4.5

    /** Relative luminance, per WCAG 2.1 section 1.4.3. */
    private fun channel(component: Float): Double {
        val value = component.toDouble()
        return if (value <= 0.03928) value / 12.92 else Math.pow((value + 0.055) / 1.055, 2.4)
    }

    private fun luminance(color: Color): Double =
        0.2126 * channel(color.red) +
            0.7152 * channel(color.green) +
            0.0722 * channel(color.blue)

    private fun contrast(foreground: Color, background: Color): Double {
        val a = luminance(foreground)
        val b = luminance(background)
        val lighter = maxOf(a, b)
        val darker = minOf(a, b)
        return (lighter + 0.05) / (darker + 0.05)
    }

    private fun assertReadable(
        label: String,
        foreground: Color,
        background: Color,
    ) {
        val ratio = contrast(foreground, background)
        assertTrue(
            "$label measured %.2f:1, below the %.1f:1 body-text floor".format(ratio, bodyTextFloor),
            ratio >= bodyTextFloor
        )
    }

    @Test
    fun `dark error text clears the body-text floor on every dark surface`() {
        assertReadable("error on background", SkyNegativeDark, SkyBackgroundDark)
        assertReadable("error on surface", SkyNegativeDark, SkySurfaceDark)
        assertReadable("error on raised", SkyNegativeDark, SkySurfaceRaisedDark)
    }

    @Test
    fun `light error text still clears the body-text floor on every light surface`() {
        // Unchanged by the dark-theme fix, and asserted so it stays that way.
        assertReadable("error on surface", SkyNegative, SkySurfaceLight)
        assertReadable("error on background", SkyNegative, SkyBackgroundLight)
        assertReadable("error on raised", SkyNegative, SkySurfaceRaisedLight)
    }

    @Test
    fun `the old dark red would not have cleared the floor`() {
        // The reason the split exists. If a future change points the dark scheme back at
        // SkyNegative, the first test fails; this one records why that would be wrong rather than
        // leaving it as a comment somebody can delete.
        val ratio = contrast(SkyNegative, SkySurfaceDark)
        assertTrue(
            "SkyNegative on the dark surface now measures %.2f:1, so the separate dark token may no longer be needed - re-check before removing it".format(ratio),
            ratio < bodyTextFloor
        )
    }

    @Test
    fun `the two error tokens are actually different`() {
        assertTrue(
            "the dark scheme must not fall back to the light error colour",
            SkyNegative.value != SkyNegativeDark.value
        )
    }

    @Test
    fun `body ink clears the floor on every surface in both themes`() {
        assertReadable("light ink on surface", SkyInkLight, SkySurfaceLight)
        assertReadable("light ink on background", SkyInkLight, SkyBackgroundLight)
        assertReadable("light ink on raised", SkyInkLight, SkySurfaceRaisedLight)
        assertReadable("dark ink on surface", SkyInkDark, SkySurfaceDark)
        assertReadable("dark ink on background", SkyInkDark, SkyBackgroundDark)
        assertReadable("dark ink on raised", SkyInkDark, SkySurfaceRaisedDark)
    }

    @Test
    fun `muted text clears the floor on every surface in both themes`() {
        assertReadable("muted light on surface", SkyMutedLight, SkySurfaceLight)
        assertReadable("muted light on background", SkyMutedLight, SkyBackgroundLight)
        assertReadable("muted light on raised", SkyMutedLight, SkySurfaceRaisedLight)
        assertReadable("muted dark on surface", SkyMutedDark, SkySurfaceDark)
        assertReadable("muted dark on background", SkyMutedDark, SkyBackgroundDark)
        assertReadable("muted dark on raised", SkyMutedDark, SkySurfaceRaisedDark)
    }

    @Test
    fun `dark positive text clears the body-text floor on every dark surface`() {
        assertReadable("positive on background", SkyPositiveDark, SkyBackgroundDark)
        assertReadable("positive on surface", SkyPositiveDark, SkySurfaceDark)
        assertReadable("positive on raised", SkyPositiveDark, SkySurfaceRaisedDark)
    }

    @Test
    fun `dark positive used as a container takes dark ink, not white`() {
        // The pair must stay consistent: a light green needs dark text on it.
        assertReadable("dark ink on positive", SkyInkLight, SkyPositiveDark)
        val white = Color(0xFFFFFFFF)
        assertTrue(
            "white on the dark positive colour now measures %.2f:1 - if that is intended, re-check the pairing"
                .format(contrast(white, SkyPositiveDark)),
            contrast(white, SkyPositiveDark) < bodyTextFloor
        )
    }

    @Test
    fun `the two positive tokens are different`() {
        assertTrue(
            "the dark scheme must not fall back to the light positive colour",
            SkyPositive.value != SkyPositiveDark.value
        )
    }

    @Test
    fun `light positive text clears the body-text floor on every light surface`() {
        assertReadable("positive on surface", SkyPositive, SkySurfaceLight)
        assertReadable("positive on background", SkyPositive, SkyBackgroundLight)
        assertReadable("positive on raised", SkyPositive, SkySurfaceRaisedLight)
    }

    @Test
    fun `light positive also works as a container with white text`() {
        // #15803D is dark enough to carry white, which the old #16A34A was not. Asserted so a future
        // lightening of this token cannot silently break a positive chip.
        assertReadable("white on positive", Color(0xFFFFFFFF), SkyPositive)
    }

    @Test
    fun `the dark positive token is unchanged by the light-theme fix`() {
        assertTrue(
            "the dark positive colour changed without approval",
            SkyPositiveDark == Color(0xFF4ADE80)
        )
    }

    @Test
    fun `error colours and chat bubble colours are unchanged`() {
        // The two fixes on this branch must not have disturbed anything they were not meant to touch.
        assertTrue("light error changed", SkyNegative == Color(0xFFDC2626))
        assertTrue("dark error changed", SkyNegativeDark == Color(0xFFF87171))
        assertTrue("outgoing bubble changed", ChatColors.Outgoing == Color(0xFF005C4B))
        assertTrue("incoming bubble changed", ChatColors.Incoming == Color(0xFF202C33))
    }

    // ---- The five surface-container roles --------------------------------------------------
    //
    // Material 3 paints dialogs, the item-editor sheet, the navigation bar, the six default-filled
    // cards and the settings switch from these five roles. The theme never set them, so every one of
    // those surfaces was drawn with the Material baseline - a purple-tinted set belonging to no
    // SKYPLUS token. These tests pin the mapping and the contrast it buys.

    @Test
    fun `light surface container roles come from the palette`() {
        assertTrue("light Lowest changed", LightScheme.surfaceContainerLowest == SkySurfaceLight)
        assertTrue("light Low changed", LightScheme.surfaceContainerLow == SkyBackgroundLight)
        assertTrue("light Container changed", LightScheme.surfaceContainer == SkyBackgroundLight)
        assertTrue("light High changed", LightScheme.surfaceContainerHigh == SkyBackgroundLight)
        assertTrue(
            "light Highest changed",
            LightScheme.surfaceContainerHighest == SkySurfaceVariantLight
        )
    }

    @Test
    fun `dark surface container roles come from the palette`() {
        assertTrue("dark Lowest changed", DarkScheme.surfaceContainerLowest == SkyBackgroundDark)
        assertTrue("dark Low changed", DarkScheme.surfaceContainerLow == SkySurfaceDark)
        assertTrue("dark Container changed", DarkScheme.surfaceContainer == SkySurfaceDark)
        assertTrue("dark High changed", DarkScheme.surfaceContainerHigh == SkySurfaceDark)
        assertTrue(
            "dark Highest changed",
            DarkScheme.surfaceContainerHighest == SkySurfaceRaisedDark
        )
    }

    @Test
    fun `the highest container is the card surface in both themes`() {
        // Six filled Cards take their colour from this role; three pass an explicit colour and two of
        // those use skyCardSurface(). Pointing the role at the same pair is what makes all nine cards
        // one colour instead of two, so the two must not drift apart.
        assertTrue(
            "the light card role and skyCardSurface() have diverged",
            LightScheme.surfaceContainerHighest == skyCardSurfaceFor(isDark = false)
        )
        assertTrue(
            "the dark card role and skyCardSurface() have diverged",
            DarkScheme.surfaceContainerHighest == skyCardSurfaceFor(isDark = true)
        )
    }

    @Test
    fun `light container hierarchy darkens as the role rises`() {
        val lowest = luminance(LightScheme.surfaceContainerLowest)
        val low = luminance(LightScheme.surfaceContainerLow)
        val container = luminance(LightScheme.surfaceContainer)
        val high = luminance(LightScheme.surfaceContainerHigh)
        val highest = luminance(LightScheme.surfaceContainerHighest)
        assertTrue("Lowest must be the lightest of the five", lowest >= low)
        assertTrue("Low must not be lighter than Lowest", low >= container)
        assertTrue("Container must not be lighter than Low", container >= high)
        assertTrue("High must not be lighter than Container", high >= highest)
    }

    @Test
    fun `dark container hierarchy lightens as the role rises`() {
        val lowest = luminance(DarkScheme.surfaceContainerLowest)
        val low = luminance(DarkScheme.surfaceContainerLow)
        val container = luminance(DarkScheme.surfaceContainer)
        val high = luminance(DarkScheme.surfaceContainerHigh)
        val highest = luminance(DarkScheme.surfaceContainerHighest)
        assertTrue("Lowest must be the darkest of the five", lowest <= low)
        assertTrue("Low must not be darker than Lowest", low <= container)
        assertTrue("Container must not be darker than Low", container <= high)
        assertTrue("High must not be darker than Container", high <= highest)
    }

    @Test
    fun `dialog and sheet text clear the floor on the new containers`() {
        // Before this mapping the light dialog body measured 3.88:1, the light dialog error 3.94:1,
        // the item-sheet body 4.31:1 and the navigation label 4.14:1 against the Material baseline
        // containers. These assertions are what record the fix, at the narrowest margin 4.55:1.
        assertReadable(
            "light dialog body",
            LightScheme.onSurfaceVariant,
            LightScheme.surfaceContainerHigh
        )
        assertReadable("light dialog error", LightScheme.error, LightScheme.surfaceContainerHigh)
        assertReadable(
            "light sheet body",
            LightScheme.onSurfaceVariant,
            LightScheme.surfaceContainerLow
        )
        assertReadable(
            "light navigation label",
            LightScheme.onSurfaceVariant,
            LightScheme.surfaceContainer
        )
        assertReadable(
            "dark dialog body",
            DarkScheme.onSurfaceVariant,
            DarkScheme.surfaceContainerHigh
        )
        assertReadable("dark dialog error", DarkScheme.error, DarkScheme.surfaceContainerHigh)
        assertReadable(
            "dark sheet body",
            DarkScheme.onSurfaceVariant,
            DarkScheme.surfaceContainerLow
        )
        assertReadable(
            "dark navigation label",
            DarkScheme.onSurfaceVariant,
            DarkScheme.surfaceContainer
        )
    }

    @Test
    fun `card ink clears the floor on the new highest container`() {
        assertReadable("light card ink", LightScheme.onSurface, LightScheme.surfaceContainerHighest)
        assertReadable("dark card ink", DarkScheme.onSurface, DarkScheme.surfaceContainerHighest)
    }

    @Test
    fun `light card muted text is still below the floor and that is known`() {
        // Deliberately not fixed by the container mapping, and deliberately not asserted as passing.
        // A card surface needs a fill at luminance >= 0.943 for SkyMutedLight to clear 4.5:1, and
        // #E2E8F0 sits at 0.802 - a fill that light would have no edge against the page at all.
        // Recorded so nobody reads this mapping as having solved card text contrast, and so that
        // fixing it later forces this note to be rewritten rather than quietly outgrown.
        val ratio = contrast(LightScheme.onSurfaceVariant, LightScheme.surfaceContainerHighest)
        assertTrue(
            "light card muted text now measures %.2f:1 - if that is intended, the known limitation in Theme.kt's surface-container comment needs updating".format(ratio),
            ratio < bodyTextFloor
        )
    }
}
