package com.skyplus.shopping.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import com.skyplus.shopping.R
import com.skyplus.shopping.data.Deal
import com.skyplus.shopping.ui.components.BubbleSheet
import com.skyplus.shopping.ui.components.EmptyState
import com.skyplus.shopping.ui.components.PillChip
import com.skyplus.shopping.ui.components.PremiumCard
import com.skyplus.shopping.ui.components.bubble.MemberAvatar
import com.skyplus.shopping.ui.dayLabel
import com.skyplus.shopping.ui.theme.SkyBubble
import com.skyplus.shopping.ui.theme.SkySpacing
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Prices the household has actually seen.
 *
 * Not a shop's catalogue and not an offer feed: every line here is something a person wrote down
 * after looking at a shelf. That is the whole promise of the screen, and it is why the rows say who
 * added them.
 *
 * Expiry is filtered here against the current time rather than in SQL, because a query filtered on a
 * moving clock only refreshes when something else writes.
 */
@Composable
fun DealsScreen(
    deals: List<Deal>,
    myMemberName: String,
    onAddDeal: (itemName: String, priceMinor: Long, store: String, note: String, expiresAt: Long) -> Unit,
    onDeleteDeal: (String) -> Unit,
    onBack: () -> Unit,
) {
    var adding by rememberSaveable { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<Deal?>(null) }

    BackHandler { onBack() }

    val now = System.currentTimeMillis()
    val live = remember(deals, now) {
        deals.filter { it.expiresAt == 0L || it.expiresAt > now }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(SkySpacing.lg),
        verticalArrangement = Arrangement.spacedBy(SkySpacing.sm)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(SkySpacing.xs)
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.back)
                )
            }
            Text(
                text = stringResource(R.string.deals_title),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.weight(1f)
            )
            PillChip(
                text = stringResource(R.string.deals_add),
                accent = true,
                onClick = { adding = true }
            )
        }

        if (live.isEmpty()) {
            EmptyState(
                title = stringResource(R.string.deals_empty),
                icon = Icons.Filled.LocalOffer
            )
        } else {
            live.groupBy { dayLabel(it.createdAt) }.forEach { (day, dayDeals) ->
                Text(
                    text = day,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                dayDeals.forEach { deal ->
                    DealRow(
                        deal = deal,
                        onDelete = { pendingDelete = deal }
                    )
                }
            }
        }
    }

    if (adding) {
        DealDialog(
            onDismiss = { adding = false },
            onConfirm = { itemName, priceMinor, store, note, expiresAt ->
                onAddDeal(itemName, priceMinor, store, note, expiresAt)
                adding = false
            }
        )
    }

    pendingDelete?.let { deal ->
        BubbleSheet(
            title = stringResource(R.string.delete),
            onDismiss = { pendingDelete = null },
            actionLabel = stringResource(R.string.delete),
            onAction = {
                onDeleteDeal(deal.id)
                pendingDelete = null
            }
        ) {
            Text(
                text = deal.itemName + " · " + formatMinor(deal.priceMinor),
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

@Composable
private fun DealRow(deal: Deal, onDelete: () -> Unit) {
    PremiumCard(
        contentPadding = PaddingValues(horizontal = SkySpacing.md, vertical = SkySpacing.sm)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(SkySpacing.md)
        ) {
            MemberAvatar(
                name = deal.addedBy,
                seed = deal.addedBy.hashCode(),
                size = SkyBubble.AvatarSmall
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = deal.itemName,
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    text = deal.store.ifBlank { stringResource(R.string.deals_store) },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (deal.note.isNotBlank()) {
                    Text(
                        text = deal.note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = stringResource(R.string.deals_added_by, deal.addedBy) + " · " +
                        timeOf(deal.createdAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = formatMinor(deal.priceMinor),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Filled.Delete,
                    contentDescription = stringResource(R.string.delete)
                )
            }
        }
    }
}

/** Records one price: what, how much, where, and how long it is worth remembering. */
@Composable
private fun DealDialog(
    onDismiss: () -> Unit,
    onConfirm: (itemName: String, priceMinor: Long, store: String, note: String, expiresAt: Long) -> Unit,
) {
    var itemName by rememberSaveable { mutableStateOf("") }
    var priceText by rememberSaveable { mutableStateOf("") }
    var store by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    var expiry by rememberSaveable { mutableStateOf(EXPIRY_WEEK) }

    val priceMinor = remember(priceText) { parseRupeesToMinor(priceText) }
    val canSave = itemName.isNotBlank() && priceMinor > 0L

    BubbleSheet(
        title = stringResource(R.string.deals_add),
        onDismiss = onDismiss,
        actionLabel = stringResource(R.string.save),
        actionEnabled = canSave,
        onAction = {
            onConfirm(
                itemName,
                priceMinor,
                store,
                note,
                expiryMillis(expiry)
            )
        }
    ) {
        OutlinedTextField(
            value = itemName,
            onValueChange = { itemName = it.take(40) },
            label = { Text(stringResource(R.string.deals_item)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = priceText,
            onValueChange = { input ->
                // Digits and one dot only: the field is money, not free text.
                priceText = input.filter { it.isDigit() || it == '.' }.take(10)
            },
            label = { Text(stringResource(R.string.expense_amount)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = store,
            onValueChange = { store = it.take(40) },
            label = { Text(stringResource(R.string.deals_store)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = note,
            onValueChange = { note = it.take(120) },
            label = { Text(stringResource(R.string.deals_note)) },
            minLines = 2,
            modifier = Modifier.fillMaxWidth()
        )

        Text(
            text = stringResource(R.string.deals_expiry),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(horizontalArrangement = Arrangement.spacedBy(SkySpacing.sm)) {
            listOf(
                EXPIRY_TODAY to R.string.deals_expiry_today,
                EXPIRY_WEEK to R.string.deals_expiry_week,
                EXPIRY_NONE to R.string.deals_expiry_none
            ).forEach { (key, label) ->
                PillChip(
                    text = stringResource(label),
                    selected = expiry == key,
                    onClick = { expiry = key }
                )
            }
        }
    }
}

private const val EXPIRY_TODAY = "today"
private const val EXPIRY_WEEK = "week"
private const val EXPIRY_NONE = "none"

/**
 * When a deal stops being worth showing.
 *
 * "Today" means midnight tonight, not twenty-four hours: a price seen at nine in the morning is
 * stale by the evening of the same day, and the household's day is the calendar's.
 */
private fun expiryMillis(key: String): Long {
    val calendar = java.util.Calendar.getInstance()
    return when (key) {
        EXPIRY_TODAY -> {
            calendar.set(java.util.Calendar.HOUR_OF_DAY, 23)
            calendar.set(java.util.Calendar.MINUTE, 59)
            calendar.set(java.util.Calendar.SECOND, 59)
            calendar.timeInMillis
        }
        EXPIRY_WEEK -> calendar.timeInMillis + 7L * 86_400_000L
        else -> 0L
    }
}

private fun timeOf(at: Long): String =
    SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(at))
