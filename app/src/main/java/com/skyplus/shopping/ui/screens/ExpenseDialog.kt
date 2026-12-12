package com.skyplus.shopping.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.skyplus.shopping.R
import com.skyplus.shopping.data.HouseholdMember
import com.skyplus.shopping.data.SplitCalculator
import com.skyplus.shopping.ui.components.BubbleSheet
import com.skyplus.shopping.ui.components.MoneyLine
import com.skyplus.shopping.ui.components.PillChip
import com.skyplus.shopping.ui.components.PremiumCard
import com.skyplus.shopping.ui.components.bubble.MemberAvatar
import com.skyplus.shopping.ui.theme.SkySpacing

/**
 * Records a shared expense.
 *
 * Two questions, in the order people answer them: what did it cost and who paid, then who shared it.
 * Equal split is the default because that is what a household actually does; custom amounts appear
 * only when asked for, and are checked against the total before they are accepted — a split that
 * does not add up is worse than no split at all.
 *
 * The arithmetic is untouched: same parsing, same SplitCalculator calls, same values passed out in
 * the same order. Only the sheet around it changed.
 */
@Composable
fun ExpenseDialog(
    members: List<HouseholdMember>,
    onDismiss: () -> Unit,
    onConfirm: (description: String, amountMinor: Long, paidBy: String, participants: List<String>, customShares: Map<String, Long>) -> Unit,
) {
    var description by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var paidBy by remember { mutableStateOf(members.firstOrNull()?.memberKey.orEmpty()) }
    var participants by remember { mutableStateOf(members.map { it.memberKey }.toSet()) }
    var custom by remember { mutableStateOf(false) }
    var customAmounts by remember { mutableStateOf<Map<String, String>>(emptyMap()) }

    val amountMinor = remember(amountText) { parseRupeesToMinor(amountText) }
    val sharePreview =
        remember(amountMinor, participants, custom, customAmounts) {
            if (!custom) {
                SplitCalculator.splitEqually(amountMinor, participants.toList())
            } else {
                customAmounts.mapValues { (_, text) -> parseRupeesToMinor(text) }
            }
        }
    val sharesAddUp = !custom || sharePreview.values.sum() == amountMinor
    val canSave =
        description.isNotBlank() && amountMinor > 0 && paidBy.isNotBlank() &&
            participants.isNotEmpty() && sharesAddUp

    BubbleSheet(
        title = stringResource(R.string.expense_add_title),
        onDismiss = onDismiss,
        actionLabel = stringResource(R.string.save),
        actionEnabled = canSave,
        onAction = {
            onConfirm(
                description.trim(),
                amountMinor,
                paidBy,
                participants.toList(),
                if (custom) sharePreview else emptyMap(),
            )
        }
    ) {
        OutlinedTextField(
            value = description,
            onValueChange = { description = it.take(60) },
            label = { Text(stringResource(R.string.expense_description)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = amountText,
            onValueChange = { input ->
                // Digits and one dot only: the field is money, not free text.
                amountText = input.filter { it.isDigit() || it == '.' }.take(10)
            },
            label = { Text(stringResource(R.string.expense_amount)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth(),
        )

        Label(stringResource(R.string.expense_paid_by))
        // Each member is a pill with their own face in it, so "who paid" is answered by looking
        // rather than by reading four names that all start with a capital letter.
        Row(horizontalArrangement = Arrangement.spacedBy(SkySpacing.sm)) {
            members.forEach { member ->
                PillChip(
                    text = member.displayName,
                    selected = paidBy == member.memberKey,
                    leading = {
                        MemberAvatar(
                            name = member.displayName,
                            seed = member.memberKey.hashCode(),
                            size = 22.dp
                        )
                    },
                    onClick = { paidBy = member.memberKey }
                )
            }
        }

        Label(stringResource(R.string.expense_split_among))
        Row(horizontalArrangement = Arrangement.spacedBy(SkySpacing.sm)) {
            members.forEach { member ->
                val selected = member.memberKey in participants
                PillChip(
                    text = member.displayName,
                    selected = selected,
                    leading = {
                        MemberAvatar(
                            name = member.displayName,
                            seed = member.memberKey.hashCode(),
                            size = 22.dp
                        )
                    },
                    onClick = {
                        participants =
                            if (selected) participants - member.memberKey
                            else participants + member.memberKey
                    }
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(SkySpacing.sm)) {
            PillChip(
                text = stringResource(R.string.expense_equal),
                selected = !custom,
                onClick = { custom = false },
            )
            PillChip(
                text = stringResource(R.string.expense_custom),
                selected = custom,
                onClick = { custom = true },
            )
        }

        if (custom) {
            members.filter { it.memberKey in participants }.forEach { member ->
                OutlinedTextField(
                    value = customAmounts[member.memberKey].orEmpty(),
                    onValueChange = { input ->
                        customAmounts =
                            customAmounts + (member.memberKey to
                                input.filter { c -> c.isDigit() || c == '.' }.take(10))
                    },
                    label = { Text(member.displayName) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Text(
                text =
                    if (sharesAddUp) stringResource(R.string.expense_shares_match)
                    else stringResource(R.string.expense_shares_mismatch),
                style = MaterialTheme.typography.bodySmall,
                // The mismatch line is the one place on this sheet that must be noticed, so it is
                // the one place the error tone is used.
                color =
                    if (sharesAddUp) MaterialTheme.colorScheme.onSurfaceVariant
                    else MaterialTheme.colorScheme.error,
            )
        } else {
            // Showing the split before saving is what stops the argument later.
            if (sharePreview.isNotEmpty()) {
                PremiumCard(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurface
                ) {
                    sharePreview.forEach { (member, share) ->
                        MoneyLine(
                            label = members.firstOrNull { it.memberKey == member }?.displayName
                                ?: member,
                            amount = formatMinor(share)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Label(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

/**
 * "250" and "250.5" and "250.50" all become paise, exactly.
 *
 * Rounding here rather than in the calculator keeps every downstream sum exact: the calculator only
 * ever sees whole paise.
 */
internal fun parseRupeesToMinor(text: String): Long {
    val clean = text.trim()
    if (clean.isEmpty() || clean == ".") return 0L
    val parts = clean.split('.')
    val rupees = parts.getOrNull(0)?.filter { it.isDigit() }?.toLongOrNull() ?: 0L
    val paiseText = parts.getOrNull(1)?.filter { it.isDigit() }.orEmpty().take(2).padEnd(2, '0')
    val paise = paiseText.toLongOrNull() ?: 0L
    return rupees * 100 + paise
}
