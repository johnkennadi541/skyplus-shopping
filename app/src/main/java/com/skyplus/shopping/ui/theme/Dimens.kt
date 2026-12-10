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

    /**
     * Inner padding of a chat bubble. Smaller than [md] because a bubble already sits in a
     * conversation with its own outer rhythm; 12 dp inside made a two-line bubble look padded.
     */
    val bubble = 10.dp

    /**
     * Screen edge on a phone.
     *
     * This exists to end the current mix of [lg] and hand-written 16/18/20 dp values: a screen
     * edge uses this, a gap between two bubbles in one group uses [xs], and a gap between groups
     * uses [md].
     */
    val gutter = 20.dp
}
