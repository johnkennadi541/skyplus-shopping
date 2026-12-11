package com.skyplus.shopping.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import com.skyplus.shopping.R
import com.skyplus.shopping.data.HouseholdMember
import com.skyplus.shopping.data.SplitCalculator
import com.skyplus.shopping.ui.components.SkySheet
import com.skyplus.shopping.ui.theme.SkySpacing

/**
 * Records a shared expense.
 *
 * Two questions, in the order people answer them: what did it cost and who paid, then who shared it.
 * Equal split is the default because that is what a household actually does; custom amounts appear
 * only when asked for, and are checked against the total before they are accepted — a split that
 * does not add up is worse than no split at all.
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

    // Only the people still selected can hold a custom amount.
    //
    // Without this filter a member who is deselected keeps the amount they were given in the map.
    // Their field is no longer drawn - the fields follow the selection - but their number still
    // counts towards the total, so the shares stop adding up and Save stays disabled with nothing
    // on screen to correct. That is a dead end the user cannot see, let alone escape.
    val customShares =
        remember(participants, customAmounts) {
            customAmounts
                .filterKeys { it in participants }
                .mapValues { (_, text) -> parseRupeesToMinor(text) }
        }
    val sharePreview =
        remember(amountMinor, participants, custom, customShares) {
            if (!custom) {
                SplitCalculator.splitEqually(amountMinor, participants.toList())
            } else {
                customShares
            }
        }
    val sharesAddUp = !custom || sharePreview.values.sum() == amountMinor
    val canSave =
        description.isNotBlank() && amountMinor > 0 && paidBy.isNotBlank() &&
            participants.isNotEmpty() && sharesAddUp

    SkySheet(
        title = stringResource(R.string.expense_add_title),
        onDismissRequest = onDismiss,
        scrollable = true,
        testTag = "expense_sheet",
    ) {
        OutlinedTextField(
            value = description,
            onValueChange = { description = it.take(60) },
            label = { Text(stringResource(R.string.expense_description)) },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("expense_description"),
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
            modifier = Modifier
                .fillMaxWidth()
                .testTag("expense_amount"),
        )

        Text(
            text = stringResource(R.string.expense_paid_by),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(SkySpacing.sm)) {
            members.forEach { member ->
                FilterChip(
                    selected = paidBy == member.memberKey,
                    onClick = { paidBy = member.memberKey },
                    label = { Text(member.displayName) },
                    modifier = Modifier.testTag("expense_payer_${member.memberKey}"),
                )
            }
        }

        Text(
            text = stringResource(R.string.expense_split_among),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(SkySpacing.sm)) {
            members.forEach { member ->
                val selected = member.memberKey in participants
                FilterChip(
                    selected = selected,
                    onClick = {
                        participants =
                            if (selected) participants - member.memberKey
                            else participants + member.memberKey
                    },
                    label = { Text(member.displayName) },
                    modifier = Modifier.testTag("expense_participant_${member.memberKey}"),
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(SkySpacing.sm)) {
            FilterChip(
                selected = !custom,
                onClick = { custom = false },
                label = { Text(stringResource(R.string.expense_equal)) },
                modifier = Modifier.testTag("expense_equal"),
            )
            FilterChip(
                selected = custom,
                onClick = { custom = true },
                label = { Text(stringResource(R.string.expense_custom)) },
                modifier = Modifier.testTag("expense_custom"),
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
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("expense_custom_amount_${member.memberKey}"),
                )
            }
            Text(
                text =
                    if (sharesAddUp) stringResource(R.string.expense_shares_match)
                    else stringResource(R.string.expense_shares_mismatch),
                style = MaterialTheme.typography.bodySmall,
                color =
                    if (sharesAddUp) MaterialTheme.colorScheme.onSurfaceVariant
                    else MaterialTheme.colorScheme.error,
                modifier = Modifier.testTag("expense_shares_message"),
            )
        } else {
            // Showing the split before saving is what stops the argument later.
            sharePreview.forEach { (member, share) ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = members.firstOrNull { it.memberKey == member }?.displayName
                            ?: member,
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        text = formatMinor(share),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // The dialog's button bar, now the last row of the sheet. A sheet has no confirmButton
        // slot, and a save control that scrolls with the form is honest about where the form ends.
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("expense_cancel"),
            ) { Text(stringResource(R.string.cancel)) }
            Button(
                enabled = canSave,
                onClick = {
                    onConfirm(
                        description.trim(),
                        amountMinor,
                        paidBy,
                        participants.toList(),
                        if (custom) customShares else emptyMap(),
                    )
                },
                modifier = Modifier.testTag("expense_save"),
            ) { Text(stringResource(R.string.save)) }
        }
    }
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
