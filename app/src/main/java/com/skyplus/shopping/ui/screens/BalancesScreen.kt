package com.skyplus.shopping.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import com.skyplus.shopping.R
import com.skyplus.shopping.data.Expense
import com.skyplus.shopping.data.HouseholdMember
import com.skyplus.shopping.data.SplitCalculator
import com.skyplus.shopping.ui.theme.SkySpacing

/**
 * Who owes whom.
 *
 * Deliberately a plain ledger, not a chart. The question this screen answers is asked in an
 * argument, and an argument is settled by a sentence: "Bala owes you ₹250."
 */
@Composable
fun BalancesScreen(
    expenses: List<Expense>,
    sharesByExpense: Map<String, List<com.skyplus.shopping.data.ExpenseShare>>,
    members: List<HouseholdMember>,
    onAddExpense: () -> Unit = {},
) {
    val nameOf = { key: String ->
        members.firstOrNull { it.memberKey == key }?.displayName ?: key
    }
    val balances = SplitCalculator.balances(expenses, sharesByExpense)
    val settlements = SplitCalculator.settlements(balances)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("screen_balances")
            .verticalScroll(rememberScrollState())
            .padding(SkySpacing.lg),
        verticalArrangement = Arrangement.spacedBy(SkySpacing.md),
    ) {
        Text(
            text = stringResource(R.string.balances_title),
            style = MaterialTheme.typography.headlineSmall,
        )

        Button(onClick = onAddExpense, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.expense_add_action))
        }

        if (expenses.isEmpty()) {
            Text(
                text = stringResource(R.string.balances_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@Column
        }

        if (settlements.isEmpty()) {
            // No card. "Everyone is settled up." is one sentence, and a panel for a sentence makes
            // the success state shout. Plain centred text, on the page.
            Text(
                text = stringResource(R.string.balances_all_settled),
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(SkySpacing.lg),
            )
        } else {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(SkySpacing.lg),
                    verticalArrangement = Arrangement.spacedBy(SkySpacing.sm),
                ) {
                    Text(
                        text = stringResource(R.string.balances_who_owes_whom),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    settlements.forEach { settlement ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text =
                                    stringResource(
                                        R.string.balances_line,
                                        nameOf(settlement.from),
                                        nameOf(settlement.to),
                                    ),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Text(
                                text = formatMinor(settlement.amountMinor),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        }

        HorizontalDivider()

        Text(
            text = stringResource(R.string.balances_expenses),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        expenses.forEach { expense ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(SkySpacing.md),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.fillMaxWidth(0.7f)) {
                        Text(expense.description, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            text =
                                stringResource(
                                    R.string.balances_paid_by,
                                    nameOf(expense.paidBy),
                                ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = formatMinor(expense.amountMinor),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }
    }
}

/** Minor units to rupees, with the paise only when they exist: ₹250, not ₹250.00. */
internal fun formatMinor(minor: Long): String {
    val negative = minor < 0
    val absolute = if (negative) -minor else minor
    val rupees = absolute / 100
    val paise = absolute % 100
    val body = if (paise == 0L) "₹$rupees" else "₹$rupees.${paise.toString().padStart(2, '0')}"
    return if (negative) "-$body" else body
}
