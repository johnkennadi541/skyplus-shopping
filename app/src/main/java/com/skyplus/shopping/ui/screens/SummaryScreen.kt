package com.skyplus.shopping.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.skyplus.shopping.R
import com.skyplus.shopping.ui.Motion
import com.skyplus.shopping.ui.ShoppingUiState
import com.skyplus.shopping.ui.asRupees
import com.skyplus.shopping.ui.categoryLabel
import com.skyplus.shopping.ui.motionDuration
import com.skyplus.shopping.ui.components.HeroCard
import com.skyplus.shopping.ui.components.HeroStat
import com.skyplus.shopping.ui.components.MoneyLine
import com.skyplus.shopping.ui.components.MoneyTone
import com.skyplus.shopping.ui.components.PremiumCard
import com.skyplus.shopping.ui.components.SectionHeader
import com.skyplus.shopping.ui.theme.SkySpacing

/**
 * What this month cost, and where it went.
 *
 * Same two callbacks as before, so the activity is unchanged. The screen opens with one hero card
 * instead of a card of eight rows: the figure people came for is the spend, and the rest are
 * supporting numbers rather than a ledger to be read line by line.
 *
 * The words that used to sit under the bar are kept — "nearing", "over by" — because a bar is a
 * colour and a length, and neither of those is a sentence.
 */
@Composable
fun SummaryScreen(
    state: ShoppingUiState,
    onEditBudget: () -> Unit = {},
    onOpenBalances: () -> Unit = {}
) {
    val categoryTotals = state.spentByCategory()
    val motion = motionDuration(Motion.NORMAL)
    val animatedProgress by animateFloatAsState(
        targetValue = state.progress,
        animationSpec = tween(motion),
        label = "summaryProgress"
    )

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

        HeroCard(
            label = stringResource(R.string.budget_spent),
            value = state.spent.asRupees(),
            caption = if (state.budget <= 0.0) stringResource(R.string.budget_not_set) else null,
            progress = if (state.budget > 0.0) animatedProgress else null,
            progressColor =
                if (state.isOverBudget) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.tertiary,
            stats = listOf(
                HeroStat(stringResource(R.string.budget_remaining), state.remaining.asRupees()),
                HeroStat(stringResource(R.string.budget_planned), state.planned.asRupees()),
                HeroStat(stringResource(R.string.summary_items), state.items.size.toString())
            ),
            actionLabel =
                if (state.budget <= 0.0) stringResource(R.string.budget_set)
                else stringResource(R.string.budget_change),
            onAction = onEditBudget
        )

        // The state of the budget, in words, and only when there is something to say. A line that
        // reads "you are inside your budget" every day is a line nobody reads on the day it matters.
        if (state.isOverBudget) {
            PremiumCard(
                containerColor = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                accent = MaterialTheme.colorScheme.error
            ) {
                Text(
                    text = stringResource(R.string.budget_over),
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    text = stringResource(
                        R.string.budget_over_by,
                        (state.spent - state.budget).asRupees()
                    ),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        } else if (state.budget > 0.0 && state.progress >= 0.8f) {
            PremiumCard(
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.onSurface
            ) {
                Text(
                    text = stringResource(R.string.budget_nearing),
                    style = MaterialTheme.typography.titleSmall
                )
            }
        }

        PremiumCard {
            MoneyLine(
                label = stringResource(R.string.budget_title),
                amount = state.budget.asRupees()
            )
            MoneyLine(
                label = stringResource(R.string.budget_spent),
                amount = state.spent.asRupees()
            )
            MoneyLine(
                label = stringResource(R.string.budget_remaining),
                amount = state.remaining.asRupees(),
                tone = if (state.isOverBudget) MoneyTone.Negative else MoneyTone.Positive,
                emphasis = true
            )
            MoneyLine(
                label = stringResource(R.string.budget_planned),
                amount = state.planned.asRupees()
            )
            HorizontalDivider(modifier = Modifier.padding(vertical = SkySpacing.xs))
            MoneyLine(
                label = stringResource(R.string.summary_purchased),
                amount = state.inCartCount.toString()
            )
            MoneyLine(
                label = stringResource(R.string.summary_pending),
                amount = state.toBuyCount.toString()
            )
        }

        // The ledger lives one tap from the spend figures, because "who owes whom" is the question
        // people ask straight after looking at what the month cost.
        SectionHeader(
            title = stringResource(R.string.summary_by_category),
            action = stringResource(R.string.balances_title),
            onAction = onOpenBalances
        )

        if (categoryTotals.isNotEmpty()) {
            PremiumCard(contentPadding = PaddingValues(horizontal = SkySpacing.lg)) {
                categoryTotals.forEach { (category, total) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = SkySpacing.sm),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = categoryLabel(category),
                            style = MaterialTheme.typography.bodyMedium,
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
