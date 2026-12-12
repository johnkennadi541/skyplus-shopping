package com.skyplus.shopping.ui.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import com.skyplus.shopping.ui.theme.SkyPositive
import com.skyplus.shopping.ui.theme.SkySpacing

/** How an amount should read: neutral, money coming in, or money going out. */
enum class MoneyTone { Neutral, Positive, Negative }

/**
 * A label on the left and an amount on the right.
 *
 * The amount is right-aligned in a fixed column so that a column of amounts lines up on the rupee
 * symbol, which is the only way a list of money is readable at a glance.
 */
@Composable
fun MoneyLine(
    label: String,
    amount: String,
    modifier: Modifier = Modifier,
    tone: MoneyTone = MoneyTone.Neutral,
    emphasis: Boolean = false
) {
    val amountColor: Color = when (tone) {
        MoneyTone.Neutral -> MaterialTheme.colorScheme.onSurface
        MoneyTone.Positive -> SkyPositive
        MoneyTone.Negative -> MaterialTheme.colorScheme.error
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = SkySpacing.xs),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = if (emphasis) MaterialTheme.typography.bodyLarge
            else MaterialTheme.typography.bodyMedium,
            color = if (emphasis) MaterialTheme.colorScheme.onSurface
            else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = amount,
            style = if (emphasis) MaterialTheme.typography.titleMedium
            else MaterialTheme.typography.bodyLarge,
            fontWeight = if (emphasis) FontWeight.SemiBold else FontWeight.Normal,
            color = amountColor,
            textAlign = TextAlign.End
        )
    }
}
