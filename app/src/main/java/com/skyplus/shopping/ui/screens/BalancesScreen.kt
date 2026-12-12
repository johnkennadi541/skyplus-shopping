package com.skyplus.shopping.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.skyplus.shopping.R
import com.skyplus.shopping.data.Expense
import com.skyplus.shopping.data.HouseholdMember
import com.skyplus.shopping.data.SplitCalculator
import com.skyplus.shopping.ui.components.EmptyState
import com.skyplus.shopping.ui.components.PremiumCard
import com.skyplus.shopping.ui.components.SectionHeader
import com.skyplus.shopping.ui.components.bubble.MemberAvatar
import com.skyplus.shopping.ui.theme.SkyBubble
import com.skyplus.shopping.ui.theme.SkySpacing

/**
 * Who owes whom.
 *
 * Still a plain ledger and not a chart: the question this screen answers is asked in an argument,
 * and an argument is settled by a sentence — "Bala owes you ₹250."
 *
 * What changed is who is speaking. Each line now starts with the person's avatar, because a ledger
 * of six names is read by finding a face, not by reading every row. The signature is unchanged.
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
            EmptyState(
                title = stringResource(R.string.balances_empty),
                icon = Icons.Filled.Receipt
            )
            return@Column
        }

        if (settlements.isEmpty()) {
            PremiumCard {
                Text(
                    text = stringResource(R.string.balances_all_settled),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            SectionHeader(title = stringResource(R.string.balances_who_owes_whom))
            settlements.forEach { settlement ->
                PremiumCard(contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    horizontal = SkySpacing.md,
                    vertical = SkySpacing.sm
                )) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(SkySpacing.md)
                    ) {
                        // The payer's face leads the line: a name in a sentence is slower to find
                        // than a face, and this screen is read by scanning for one person.
                        MemberAvatar(
                            name = nameOf(settlement.from),
                            size = SkyBubble.AvatarSmall,
                            seed = settlement.from.hashCode()
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(
                                    R.string.balances_line,
                                    nameOf(settlement.from),
                                    nameOf(settlement.to),
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                        Text(
                            text = formatMinor(settlement.amountMinor),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }

        SectionHeader(title = stringResource(R.string.balances_expenses))
        expenses.forEach { expense ->
            PremiumCard(contentPadding = androidx.compose.foundation.layout.PaddingValues(
                horizontal = SkySpacing.md,
                vertical = SkySpacing.sm
            )) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(SkySpacing.md)
                ) {
                    MemberAvatar(
                        name = nameOf(expense.paidBy),
                        size = SkyBubble.AvatarSmall,
                        seed = expense.paidBy.hashCode()
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = expense.description,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 2
                        )
                        Text(
                            text = stringResource(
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
