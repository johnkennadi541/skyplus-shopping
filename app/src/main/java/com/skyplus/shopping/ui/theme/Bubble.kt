package com.skyplus.shopping.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * The visual treatment of the Classy Bubble system — approved 11 December 2026.
 *
 * This file owns the *treatment*: glass alphas, elevation, gradients and the highlight that gives a
 * borderless bubble its edge. Bubble and avatar *sizes* live in [SkyBubble] in Dimens.kt, because
 * they are dimensions and belong with the rest of the size scale.
 *
 * The split is deliberate: defining the same token in two files would create the duplicate tokens
 * the review checklist forbids.
 *
 * Depth rule: a bubble carries no shadow inside a list. It reads as a bubble because of tone plus a
 * one-pixel top highlight, which costs nothing to draw. Real blur is allowed only from API 31 and
 * only behind a single overlay, never per row.
 */
object SkyGlass {

    /**
     * A glass panel is the surface colour at this alpha over a gradient.
     *
     * 62% is the point where the panel is clearly a panel on both themes while the gradient behind
     * it still shows through. Above about 75% it stops looking like glass and starts looking like a
     * card; below about 50% text contrast depends on whatever is behind it, which is unsafe.
     */
    const val PanelAlpha = 0.62f

    /** The one-pixel top highlight that makes a borderless bubble readable as a shape. */
    const val HighlightAlpha = 0.12f

    /** A light tint over a dark gradient, for the welcome panel. */
    const val ScrimAlpha = 0.07f

    /** Pressed state of a bubble or pill. */
    const val PressedAlpha = 0.16f

    /** Disabled content. */
    const val DisabledAlpha = 0.38f

    /** Content alpha for a completed shopping row. Unchanged from the pre-redesign value. */
    const val CompletedRowAlpha = 0.55f

    /** Track colour behind a progress bar that sits on the primary surface. */
    const val ProgressTrackAlpha = 0.24f
}

/**
 * Elevation steps, in dp.
 *
 * Four levels only. A screen that needs a fifth is a screen with a layout problem, not an
 * elevation problem.
 */
object SkyElevation {
    /** Flat content inside a card. No shadow. */
    val Flat = 0.dp

    /** A card resting on the page. */
    val Resting = 1.dp

    /** A floating bubble or the action button. */
    val Floating = 3.dp

    /** The approved chat bubble shadow: soft, 2 dp, never a hard drop shadow. */
    val Bubble = 2.dp

    /** A bottom sheet above the page. */
    val Sheet = 6.dp
}

/**
 * Gradients.
 *
 * Only two surfaces in the app are allowed a gradient: the welcome panel and the hero card. Every
 * other surface is a solid tone, because a gradient inside a list is a per-row cost that buys
 * nothing.
 */
object SkyGradient {

    /**
     * The welcome screen's invitation background: brand navy, a lighter navy at the centre, and
     * back. This replaces three hex values that used to be written inline in WelcomeScreen.kt.
     */
    val Welcome = listOf(BrandDeepNavy, DarkSurfaceElevated, BrandDeepNavy)

    /** The hero card, used for the one big number on a screen. */
    val Hero = listOf(BrandDeepNavy, DarkSurface)
}

/** Bubble-specific colours that are not part of the Material colour scheme. */
object SkyBubbleColor {

    /** The top highlight of a bubble. White at [SkyGlass.HighlightAlpha]. */
    val Highlight = Color.White.copy(alpha = SkyGlass.HighlightAlpha)

    /** The soft shadow under a floating bubble. Navy at low alpha, so it never reads as grey. */
    val Shadow = BrandDeepNavy.copy(alpha = 0.35f)

    /** The ring drawn around the signed-in member's own avatar. */
    val OwnAvatarRing = BrandChampagne
}
