package com.skyplus.shopping.ui.screens

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import com.skyplus.shopping.R
import com.skyplus.shopping.ui.asRupees
import com.skyplus.shopping.ui.components.BubbleSheet
import com.skyplus.shopping.ui.components.MoneyLine
import com.skyplus.shopping.ui.components.PremiumCard
import com.skyplus.shopping.ui.theme.SkySpacing

/**
 * The budget sheet, opened from the Change action on the list screen's hero card.
 *
 * Same three parameters as before, so the activity's call site is unchanged, and the same rule for
 * an empty field: it means "no budget", which clears it rather than being refused. That is why Save
 * is never disabled here — an empty box is a valid answer to "what is your budget".
 *
 * The typed amount is echoed underneath as a rupee figure, because "2500" and "₹2,500.00" are the
 * same number but only one of them is what the card above is about to say.
 */
@Composable
fun BudgetDialog(
    currentBudget: Double,
    onDismiss: () -> Unit,
    onConfirm: (Double) -> Unit
) {
    var text by rememberSaveable {
        mutableStateOf(if (currentBudget > 0.0) currentBudget.toInt().toString() else "")
    }
    val typed = text.toDoubleOrNull()

    BubbleSheet(
        title = stringResource(R.string.budget_title),
        onDismiss = onDismiss,
        actionLabel = stringResource(R.string.save),
        onAction = { onConfirm(typed ?: 0.0) }
    ) {
        OutlinedTextField(
            value = text,
            onValueChange = { input ->
                text = input.filter { it.isDigit() || it == '.' }.take(9)
            },
            label = { Text(stringResource(R.string.budget_amount)) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        if (typed != null && typed > 0.0) {
            PremiumCard(
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    horizontal = SkySpacing.md,
                    vertical = SkySpacing.xs
                )
            ) {
                MoneyLine(
                    label = stringResource(R.string.budget_amount),
                    amount = typed.asRupees(),
                    emphasis = true
                )
            }
        } else {
            // An empty field is a real answer: it removes the budget. Saying so here is cheaper
            // than a validation message that would only appear after the sheet had closed.
            Text(
                text = stringResource(R.string.budget_not_set),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
