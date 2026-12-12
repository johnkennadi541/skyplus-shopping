package com.skyplus.shopping.ui.components.bubble

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import com.skyplus.shopping.ui.theme.SkyBubbleColor
import com.skyplus.shopping.ui.theme.SkyBubble

/**
 * A circular bubble: the base shape of the Classy Bubble language.
 *
 * Depth comes from tone plus a one-pixel highlight along the top edge, never from a shadow inside a
 * list — a shadow per row costs frames on a cheap phone and buys nothing at this size.
 *
 * [contentDescription] is required when the bubble is the only label of a control; pass null only
 * when a visible text label sits beside it.
 */
@Composable
fun GlassBubble(
    modifier: Modifier = Modifier,
    size: Dp = SkyBubble.QuickAction,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    onClick: (() -> Unit)? = null,
    contentDescription: String? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val base = modifier
        .size(size)
        .clip(CircleShape)
        .background(containerColor)
        .border(SkyBubble.HighlightWidth, SkyBubbleColor.Highlight, CircleShape)
        .then(
            if (contentDescription != null) {
                Modifier.semantics { this.contentDescription = contentDescription }
            } else {
                Modifier
            }
        )
    val target = if (onClick != null) base.clickable(onClick = onClick) else base
    Box(modifier = target, contentAlignment = Alignment.Center, content = content)
}
