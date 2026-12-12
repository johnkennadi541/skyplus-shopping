package com.skyplus.shopping.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.skyplus.shopping.ui.theme.SkySpacing

/**
 * Minus, value, plus. Extracted from the list row so the touch target is the same everywhere.
 *
 * Both buttons are 48 dp, the minimum a finger can hit reliably, and each step gives a haptic tap —
 * in a supermarket aisle the number is often looked at a second later, so the hand needs the
 * confirmation now.
 */
@Composable
fun QuantityStepper(
    value: String,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
    modifier: Modifier = Modifier,
    decreaseLabel: String = "Decrease quantity",
    increaseLabel: String = "Increase quantity"
) {
    val haptics = LocalHapticFeedback.current
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(SkySpacing.xs)
    ) {
        StepButton(
            label = decreaseLabel,
            onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onDecrease()
            }
        ) { Icon(Icons.Filled.Remove, contentDescription = decreaseLabel) }

        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(min = 28.dp)
        )

        StepButton(
            label = increaseLabel,
            onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onIncrease()
            }
        ) { Icon(Icons.Filled.Add, contentDescription = increaseLabel) }
    }
}

@Composable
private fun StepButton(
    label: String,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceVariant,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
    ) {
        IconButton(onClick = onClick, modifier = Modifier.size(48.dp)) {
            androidx.compose.foundation.layout.Box(
                modifier = Modifier.size(18.dp),
                contentAlignment = Alignment.Center
            ) { content() }
        }
    }
}
