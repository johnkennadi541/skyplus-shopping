package com.skyplus.shopping.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.skyplus.shopping.ui.animationsEnabled
import com.skyplus.shopping.ui.theme.SkySpacing

/**
 * Shimmer blocks, drawn with an animated alpha — no library, no bitmap.
 *
 * A skeleton that moves reads as work in progress. A spinner in the middle of a screen reads as a
 * stalled app, which is why the app no longer shows one for content that has a known shape.
 *
 * When the system animation setting is off the shimmer becomes a static block rather than
 * disappearing, so the layout does not jump.
 */
@Composable
fun LoadingSkeleton(
    modifier: Modifier = Modifier,
    lines: Int = 3
) {
    val animated = animationsEnabled()
    // The transition is only created when motion is allowed: an infinite animation that is merely
    // ignored still costs a frame callback on every frame.
    val blockColor = if (animated) {
        val transition = rememberInfiniteTransition(label = "skeleton")
        val alpha by transition.animateFloat(
            initialValue = 0.35f,
            targetValue = 0.65f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1200),
                repeatMode = RepeatMode.Reverse
            ),
            label = "skeletonAlpha"
        )
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = alpha)
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
    }
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(SkySpacing.sm)
    ) {
        repeat(lines.coerceAtLeast(1)) { index ->
            val fraction = if (index % 3 == 1) 0.92f else if (index % 3 == 2) 0.55f else 0.7f
            androidx.compose.foundation.layout.Box(
                modifier = Modifier
                    .fillMaxWidth(fraction)
                    .height(if (index == 0) 22.dp else 14.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(blockColor)
            )
        }
    }
}
