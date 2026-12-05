package com.skyplus.shopping.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.skyplus.shopping.R
import com.skyplus.shopping.ui.ShoppingUiState
import com.skyplus.shopping.ui.asRupees
import com.skyplus.shopping.ui.categoryLabelRes
import com.skyplus.shopping.ui.theme.SkySpacing

@Composable
fun SummaryScreen(state: ShoppingUiState) {
    val categoryTotals = state.spentByCategory()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(SkySpacing.lg),
        verticalArrangement = Arrangement.spacedBy(SkySpacing.md)
    ) {
        Text(
            text = stringResource(R.string.summary_title),
            style = MaterialTheme.typography.headlineSmall
        )

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(SkySpacing.lg),
                verticalArrangement = Arrangement.spacedBy(SkySpacing.sm)
            ) {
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
                            text = stringResource(categoryLabelRes(category)),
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
