package com.skyplus.shopping.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

val SkyShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

/**
 * Bubble corner radius.
 *
 * 20 dp sits between [SkyShapes.medium] (16 dp) and [SkyShapes.large] (24 dp): round enough to read
 * as a bubble, square enough that a two-line message does not look like a pill. A chat bubble uses
 * this shape with [SkyBubble.TailCorner] on the sender's side.
 */
val SkyBubbleShape = RoundedCornerShape(20.dp)

/**
 * A fully rounded pill, for navigation capsules and chips.
 *
 * 999 dp rather than a percentage, because the radius is clamped to half the height by Compose and
 * this keeps the intent obvious at the call site.
 */
val SkyPillShape = RoundedCornerShape(999.dp)
