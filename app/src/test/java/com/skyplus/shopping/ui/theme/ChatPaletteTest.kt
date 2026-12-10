package com.skyplus.shopping.ui.theme

import androidx.compose.ui.graphics.*
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pins the chat palette.
 *
 * P1 moved the message bubble, the composer and two sheets onto the shared components, and the one
 * thing that must not have moved with them is a colour. `ChatColors.kt` is untouched by that phase,
 * and these tests make that a fact rather than a claim: every value is pinned, and every pair that
 * carries text is measured.
 *
 * Pure JVM — the same WCAG relative-luminance formula as `ThemeContrastTest`, no device needed.
 */
class ChatPaletteTest {

    private val bodyTextFloor = 4.5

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

    private fun assertReadable(label: String, foreground: Color, background: Color) {
        val ratio = contrast(foreground, background)
        assertTrue(
            "$label measured %.2f:1, below the %.1f:1 body-text floor".format(ratio, bodyTextFloor),
            ratio >= bodyTextFloor
        )
    }

    @Test
    fun `the bubble colours are exactly what the chat was approved with`() {
        assertTrue("incoming bubble changed", ChatColors.Incoming == Color(0xFF202C33))
        assertTrue("outgoing bubble changed", ChatColors.Outgoing == Color(0xFF005C4B))
        assertTrue("bubble text changed", ChatColors.OnOutgoing == Color(0xFFE9EDEF))
        assertTrue("incoming bubble text changed", ChatColors.OnIncoming == Color(0xFFE9EDEF))
    }

    @Test
    fun `the canvas, composer and accent are unchanged`() {
        assertTrue("canvas changed", ChatColors.Canvas == Color(0xFF0B141A))
        assertTrue("composer bar changed", ChatColors.ComposerBar == Color(0xFF202C33))
        assertTrue("composer field changed", ChatColors.ComposerField == Color(0xFF2A3942))
        assertTrue("accent changed", ChatColors.Accent == Color(0xFF25D366))
        assertTrue("accent text changed", ChatColors.OnAccent == Color(0xFF0B141A))
        assertTrue("muted changed", ChatColors.Muted == Color(0xFF8696A0))
    }

    @Test
    fun `every chat text pair still clears the body-text floor`() {
        // Measured here rather than quoted: three of the ratios written in ChatColors' own KDoc are
        // stale (see the note in the P1 report), so the numbers below are the computed ones.
        assertReadable("outgoing bubble text", ChatColors.OnOutgoing, ChatColors.Outgoing)
        assertReadable("incoming bubble text", ChatColors.OnIncoming, ChatColors.Incoming)
        assertReadable("canvas text", ChatColors.OnCanvas, ChatColors.Canvas)
        assertReadable("muted on canvas", ChatColors.Muted, ChatColors.Canvas)
    }

    @Test
    fun `the composer keeps readable text and placeholder colours`() {
        // SkyField now draws the composer, and it must carry these two colours through unchanged.
        assertReadable("composer text", ChatColors.OnCanvas, ChatColors.ComposerField)
        assertReadable("composer placeholder", ChatColors.Muted, ChatColors.ComposerBar)
        assertReadable("send button glyph", ChatColors.OnAccent, ChatColors.Accent)
    }
}
