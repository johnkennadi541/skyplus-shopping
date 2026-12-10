package com.skyplus.shopping.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.skyplus.shopping.R
import com.skyplus.shopping.ui.ShoppingUiState
import com.skyplus.shopping.ui.asRupees
import com.skyplus.shopping.ui.categoryLabel
import com.skyplus.shopping.ui.categoryLabelRes
import com.skyplus.shopping.ui.components.SkyRow
import com.skyplus.shopping.ui.theme.SkySpacing

@Composable
fun SummaryScreen(
    state: ShoppingUiState,
    onEditBudget: () -> Unit = {},
    onOpenBalances: () -> Unit = {}
) {
    val categoryTotals = state.spentByCategory()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("screen_summary")
            .verticalScroll(rememberScrollState())
            .padding(SkySpacing.lg),
        verticalArrangement = Arrangement.spacedBy(SkySpacing.md)
    ) {
        Text(
            text = stringResource(R.string.summary_title),
            style = MaterialTheme.typography.headlineSmall
        )

        // The ledger lives one tap from the spend figures, because "who owes whom" is the question
        // people ask straight after looking at what the month cost. A row, not an outlined button:
        // a border around the most ordinary move on the screen makes navigation look like a decision.
        SkyRow(
            title = stringResource(R.string.summary_balances_title),
            supporting = stringResource(R.string.balances_title),
            trailing = {
                // Decorative: the row's own label already says where it goes, so the chevron must
                // not add a second announcement to TalkBack.
                Icon(
                    imageVector = Icons.Filled.KeyboardArrowRight,
                    contentDescription = null,
                )
            },
            onClick = onOpenBalances,
            testTag = "summary_balances_row",
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            onClick = onEditBudget
        ) {
            Column(
                modifier = Modifier.padding(SkySpacing.lg),
                verticalArrangement = Arrangement.spacedBy(SkySpacing.sm)
            ) {
                BudgetProgress(state)
                MetricLine(stringResource(R.string.budget_title), state.budget.asRupees())
                MetricLine(stringResource(R.string.budget_spent), state.spent.asRupees())
                MetricLine(stringResource(R.string.budget_remaining), state.remaining.asRupees())
                MetricLine(stringResource(R.string.budget_planned), state.planned.asRupees())
                HorizontalDivider(modifier = Modifier.padding(vertical = SkySpacing.xs))
                MetricLine(stringResource(R.string.summary_items), state.items.size.toString())
                MetricLine(stringResource(R.string.summary_purchased), state.inCartCount.toString())
                MetricLine(stringResource(R.string.summary_pending), state.toBuyCount.toString())
            }
        }

        if (state.isOverBudget) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer
                )
            ) {
                Text(
                    text = stringResource(R.string.budget_over),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(SkySpacing.lg)
                )
            }
        }

        if (categoryTotals.isNotEmpty()) {
            Text(
                text = stringResource(R.string.summary_by_category),
                style = MaterialTheme.typography.titleMedium
            )
            categoryTotals.forEach { (category, total) ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = SkySpacing.lg, vertical = SkySpacing.md),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = categoryLabel(category),
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = total.asRupees(),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricLine(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
        Text(text = value, style = MaterialTheme.typography.bodyLarge)
    }
}

/**
 * How much of the budget is used, as a bar rather than a number to subtract in your head.
 *
 * Three states, and each is said twice — in the colour and in words — because colour alone fails
 * anyone who cannot tell the two apart:
 *   normal      under 80% of the budget
 *   nearing     80% or more, still inside it
 *   over        past the budget, with the excess amount named
 */
@Composable
private fun BudgetProgress(state: ShoppingUiState) {
    if (state.budget <= 0.0) {
        Text(
            text = stringResource(R.string.budget_not_set),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        return
    }

    val over = state.spent > state.budget
    val nearing = !over && state.progress >= 0.8f
    val barColor =
        when {
            over -> MaterialTheme.colorScheme.error
            nearing -> MaterialTheme.colorScheme.tertiary
            else -> MaterialTheme.colorScheme.primary
        }

    Column(verticalArrangement = Arrangement.spacedBy(SkySpacing.xs)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.budget_progress_label),
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = (state.progress * 100).toInt().coerceAtMost(999).toString() + "%",
                style = MaterialTheme.typography.labelLarge,
                color = barColor
            )
        }
        LinearProgressIndicator(
            progress = { state.progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp),
            color = barColor,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
            strokeCap = androidx.compose.ui.graphics.StrokeCap.Round
        )
        when {
            over ->
                Text(
                    text = stringResource(
                        R.string.budget_over_by,
                        (state.spent - state.budget).asRupees()
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            nearing ->
                Text(
                    text = stringResource(R.string.budget_nearing),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.tertiary
                )
            else -> Unit
        }
        Text(
            text = stringResource(R.string.budget_tap_to_edit),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
