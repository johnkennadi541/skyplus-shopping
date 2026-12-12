package com.skyplus.shopping.ui.theme

import androidx.compose.ui.unit.dp

/** Spacing scale — use these instead of arbitrary dp values. */
object SkySpacing {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 24.dp
    val xxl = 32.dp

    /** Bottom inset that keeps content clear of the floating action button. */
    val fabClearance = 96.dp
}

/**
 * Bubble and avatar sizes.
 *
 * Sizes only. The glass alphas, elevations and gradients that go with them are in Bubble.kt.
 *
 * Every tappable size here is at or above the 48 dp minimum touch target: the 56 dp quick action is
 * the smallest bubble a finger is asked to hit, and it is 8 dp above the minimum on purpose, so a
 * thumb in a supermarket aisle does not have to be precise.
 */
object SkyBubble {
    /** A tappable quick action: the smallest bubble the user has to hit. 56 dp. */
    val QuickAction = 56.dp

    /** The floating add button. */
    val Action = 60.dp

    /** A member avatar inside a row. */
    val AvatarTiny = 24.dp

    /** A member avatar in a list. */
    val AvatarSmall = 44.dp

    /** The default member avatar. */
    val Avatar = 56.dp

    /** The member avatar on a profile header. */
    val AvatarLarge = 72.dp

    /** A presence or status dot. */
    val StatusDot = 10.dp

    /** A status dot that also carries an unread count. */
    val StatusDotLarge = 12.dp

    /** The one-pixel highlight along the top edge of a bubble. */
    val HighlightWidth = 1.dp

    /** The corner that gives a chat bubble its tail. */
    val TailCorner = 2.dp

    /** The ring drawn around the signed-in member's own avatar. */
    val AvatarRing = 2.dp
}
