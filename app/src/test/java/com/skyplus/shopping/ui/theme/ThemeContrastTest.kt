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
    fun `the light positive token is unchanged by the dark-theme fix`() {
        // Pinned on purpose. SkyPositive measures 3.30:1 on white and 3.15:1 on the page, which is
        // below the floor; that is a known, reported issue awaiting its own approval. This test does
        // not bless the value, it only proves this change did not quietly alter the light theme.
        assertTrue(
            "the light positive colour changed without approval",
            SkyPositive == Color(0xFF16A34A)
        )
    }
}
