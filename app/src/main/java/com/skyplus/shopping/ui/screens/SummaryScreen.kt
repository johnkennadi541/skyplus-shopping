package com.skyplus.shopping.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.skyplus.shopping.R
import com.skyplus.shopping.ui.ShoppingUiState
import com.skyplus.shopping.ui.asRupees
import com.skyplus.shopping.ui.categoryLabelRes

@Composable
fun SummaryScreen(state: ShoppingUiState) {
    val categoryTotals = state.spentByCategory()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = stringResource(R.string.summary_title),
            style = MaterialTheme.typography.headlineSmall
        )

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MetricLine(stringResource(R.string.budget_title), state.budget.asRupees())
                MetricLine(stringResource(R.string.budget_spent), state.spent.asRupees())
                MetricLine(stringResource(R.string.budget_remaining), state.remaining.asRupees())
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                MetricLine(stringResource(R.string.summary_items), state.items.size.toString())
                MetricLine(stringResource(R.string.summary_purchased), state.purchasedItems.size.toString())
                MetricLine(stringResource(R.string.summary_pending), state.pendingItems.size.toString())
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
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(categoryLabelRes(category)),
                            modifier = Modifier.weight(1f)
                        )
                        Text(text = total.asRupees(), style = MaterialTheme.typography.labelLarge)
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
