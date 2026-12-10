package com.skyplus.shopping.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

val SkyShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

/**
 * Bubble and pill shapes that the Material shape scale has no slot for.
 *
 * The asymmetric corner is the whole gesture: a stack of bubbles whose small corner points at the
 * sender reads as a conversation, while four equal corners read as a list of boxes. The radius
 * values are the existing [SkyShapes.medium] and [SkyShapes.extraSmall], reused rather than
 * invented, so a bubble cannot drift away from the rest of the app.
 */
object SkyBubbleShapes {

    /** This phone's bubbles, right-aligned: the small corner is bottom-end. */
    val mine: Shape = RoundedCornerShape(
        topStart = 16.dp,
        topEnd = 16.dp,
        bottomEnd = 6.dp,
        bottomStart = 16.dp
    )

    /** Other people's bubbles, left-aligned: the small corner is bottom-start. */
    val theirs: Shape = RoundedCornerShape(
        topStart = 16.dp,
        topEnd = 16.dp,
        bottomEnd = 16.dp,
        bottomStart = 6.dp
    )

    /** A fully rounded chip or status pill. Replaces the literal `RoundedCornerShape(50)` calls. */
    val pill: Shape = RoundedCornerShape(50)
}
