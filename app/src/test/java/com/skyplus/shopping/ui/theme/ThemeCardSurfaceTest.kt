package com.skyplus.shopping.ui.theme

import androidx.compose.ui.graphics.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pins the card surface in both themes.
 *
 * `skyCardSurface()` exists because `skyRaisedSurface()` is `#FFFFFF` in light — the same colour as
 * the page surface — so a card painted with it has no edge against the `#F8FAFC` background. Batch 1
 * shipped exactly that mistake and this test is what stops it coming back.
 *
 * Pure JVM: it exercises the branch function, which is the whole decision, so no Compose runtime is
 * needed. The composable above it only reads the active surface's luminance and forwards a boolean.
 */
class ThemeCardSurfaceTest {

    private fun channel(component: Float): Double {
        val value = component.toDouble()
        return if (value <= 0.03928) value / 12.92 else Math.pow((value + 0.055) / 1.055, 2.4)
    }

    private fun luminance(color: Color): Double =
        0.2126 * channel(color.red) +
            0.7152 * channel(color.green) +
            0.0722 * channel(color.blue)

    private fun contrast(a: Color, b: Color): Double {
        val la = luminance(a)
        val lb = luminance(b)
        return (maxOf(la, lb) + 0.05) / (minOf(la, lb) + 0.05)
    }

    @Test
    fun `light card keeps the original grey panel`() {
        assertEquals(
            "the light card must stay #E2E8F0, the colour the Profile card was approved with",
            Color(0xFFE2E8F0),
            skyCardSurfaceFor(isDark = false),
        )
    }

    @Test
    fun `dark card stays the raised step`() {
        assertEquals(
            "the dark card must be #243043, a real step above the #1E293B surface",
            Color(0xFF243043),
            skyCardSurfaceFor(isDark = true),
        )
    }

    @Test
    fun `the light card is distinct from both the page and the surface`() {
        val card = skyCardSurfaceFor(isDark = false)
        assertNotEquals("a card the same colour as the page is not a card", SkyBackgroundLight, card)
        assertNotEquals("a card the same colour as the surface is not a card", SkySurfaceLight, card)
    }

    @Test
    fun `the dark card is distinct from the dark surface`() {
        assertNotEquals(
            "in dark the card must not collapse into the surface, which is what surfaceVariant did",
            SkySurfaceDark,
            skyCardSurfaceFor(isDark = true),
        )
    }

    @Test
    fun `the card step is not the raised step in light`() {
        // This is the regression guard. Batch 1 used skyRaisedSurface() here, and because that value
        // is #FFFFFF in light the card lost its edge. If this assertion ever fails, the helper has
        // been quietly turned back into the thing it replaced.
        assertNotEquals(
            "skyCardSurface() must not equal the raised step in light",
            SkySurfaceRaisedLight,
            skyCardSurfaceFor(isDark = false),
        )
    }

    @Test
    fun `the grey panel separates the card better than a white one would`() {
        val greyBoundary = contrast(Color(0xFFE2E8F0), SkyBackgroundLight)
        val whiteBoundary = contrast(Color(0xFFFFFFFF), SkyBackgroundLight)
        assertTrue(
            "the grey panel measures %.2f:1 against the page and white measures %.2f:1; the grey one "
                .format(greyBoundary, whiteBoundary) +
                "must be the stronger boundary or the card has no edge",
            greyBoundary > whiteBoundary,
        )
    }
}
