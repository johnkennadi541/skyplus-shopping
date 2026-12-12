package com.skyplus.shopping.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.skyplus.shopping.ui.theme.SkyGlass
import com.skyplus.shopping.ui.theme.SkyPillShape
import com.skyplus.shopping.ui.theme.SkySpacing

/**
 * One chip for every chip in the app: filters, sorts, staples, quick adds, poll options.
 *
 * Three states and no more. Selected is Sage. [accent] is the single Champagne chip on a screen that
 * marks the one choice that matters. Everything else is a quiet outline.
 */
@Composable
fun PillChip(
    text: String,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    accent: Boolean = false,
    enabled: Boolean = true,
    leading: (@Composable () -> Unit)? = null,
    onClick: () -> Unit
) {
    val container: Color = when {
        accent -> MaterialTheme.colorScheme.tertiary
        selected -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surface
    }
    val content: Color = when {
        accent -> MaterialTheme.colorScheme.onTertiary
        selected -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = SkyPillShape,
        color = container,
        contentColor = content,
        border = if (accent || selected) null else
            androidx.compose.foundation.BorderStroke(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant
            )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = SkySpacing.md, vertical = SkySpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(SkySpacing.xs)
        ) {
            if (leading != null) leading()
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected || accent) FontWeight.SemiBold else FontWeight.Medium,
                color = if (enabled) content else content.copy(alpha = SkyGlass.DisabledAlpha)
            )
        }
    }
}
