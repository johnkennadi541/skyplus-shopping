package com.skyplus.shopping.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.skyplus.shopping.ui.theme.BrandChampagne
import com.skyplus.shopping.ui.theme.BrandWhite
import com.skyplus.shopping.ui.theme.DarkOnSurfaceVariant
import com.skyplus.shopping.ui.theme.SkyGradient
import com.skyplus.shopping.ui.theme.SkySpacing

/** One figure inside a [HeroCard]. */
data class HeroStat(val label: String, val value: String)

/**
 * The card a screen is about: one big number, one bar, up to three supporting figures.
 *
 * It is deliberately dark in both themes. The number is the point, and a dark field makes a rupee
 * amount the brightest thing on the screen without shouting.
 */
@Composable
fun HeroCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    caption: String? = null,
    progress: Float? = null,
    progressColor: Color = BrandChampagne,
    stats: List<HeroStat> = emptyList(),
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.verticalGradient(SkyGradient.Hero))
            .padding(SkySpacing.lg)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = label.uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    color = DarkOnSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                if (actionLabel != null && onAction != null) {
                    TextButton(onClick = onAction) {
                        Text(
                            text = actionLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = BrandChampagne
                        )
                    }
                }
            }
            Text(
                text = value,
                style = MaterialTheme.typography.displayMedium,
                color = BrandWhite
            )
            if (caption != null) {
                Text(
                    text = caption,
                    style = MaterialTheme.typography.bodySmall,
                    color = DarkOnSurfaceVariant
                )
            }
            if (progress != null) {
                ProgressBar(progress = progress, color = progressColor)
            }
            if (stats.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = SkySpacing.md),
                    horizontalArrangement = Arrangement.spacedBy(SkySpacing.sm)
                ) {
                    stats.forEach { stat ->
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(BrandWhite.copy(alpha = 0.07f))
                                .padding(horizontal = SkySpacing.sm, vertical = SkySpacing.xs)
                        ) {
                            Text(
                                text = stat.label.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = DarkOnSurfaceVariant
                            )
                            Text(
                                text = stat.value,
                                style = MaterialTheme.typography.titleSmall,
                                color = BrandWhite
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProgressBar(progress: Float, color: Color) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = SkySpacing.md)
            .height(8.dp)
            .clip(RoundedCornerShape(99.dp))
            .background(BrandWhite.copy(alpha = 0.16f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(progress.coerceIn(0f, 1f))
                .height(8.dp)
                .clip(RoundedCornerShape(99.dp))
                .background(color)
        )
    }
}
