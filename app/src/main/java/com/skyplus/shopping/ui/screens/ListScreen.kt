package com.skyplus.shopping.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.skyplus.shopping.R
import com.skyplus.shopping.data.ShoppingItem
import com.skyplus.shopping.data.ShoppingPriority
import com.skyplus.shopping.data.StapleItem
import com.skyplus.shopping.ui.ItemFilter
import com.skyplus.shopping.ui.Motion
import com.skyplus.shopping.ui.ShoppingUiState
import com.skyplus.shopping.ui.SortOrder
import com.skyplus.shopping.ui.asRupees
import com.skyplus.shopping.ui.categoryLabel
import com.skyplus.shopping.ui.formatQuantity
import com.skyplus.shopping.ui.greetingRes
import com.skyplus.shopping.ui.partOfDayRes
import com.skyplus.shopping.ui.motionDuration
import com.skyplus.shopping.ui.unitLabelRes
import com.skyplus.shopping.ui.components.EmptyState
import com.skyplus.shopping.ui.components.HeroCard
import com.skyplus.shopping.ui.components.HeroStat
import com.skyplus.shopping.ui.components.PillChip
import com.skyplus.shopping.ui.components.PremiumCard
import com.skyplus.shopping.ui.components.QuantityStepper
import com.skyplus.shopping.ui.components.SectionHeader
import com.skyplus.shopping.ui.components.SyncBadge
import com.skyplus.shopping.ui.components.SyncVisualState
import com.skyplus.shopping.ui.theme.BrandChampagne
import com.skyplus.shopping.ui.theme.SkyGlass
import com.skyplus.shopping.ui.theme.SkySpacing

/**
 * The screen the app is actually for.
 *
 * The signature is deliberately unchanged from the previous version: every callback the activity
 * passes in is still here, with the same name and the same meaning. Only the drawing changed.
 *
 * Reading order matters. The top answers "how am I doing" — the budget, as one hero card. The
 * middle answers "where is that item" — search, filters, sort. The bottom is the list itself, which
 * stays flat: a shopping list is read forty times in a shop, and a bubble around every line is noise
 * a thumb has to work through.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ListScreen(
    state: ShoppingUiState,
    onToggle: (ShoppingItem) -> Unit,
    onEdit: (ShoppingItem) -> Unit,
    onDelete: (ShoppingItem) -> Unit,
    onClearChecked: () -> Unit,
    onFilter: (ItemFilter) -> Unit,
    onQuery: (String) -> Unit,
    onSort: (SortOrder) -> Unit,
    onEditBudget: () -> Unit,
    onQuickAdd: (String) -> Unit,
    onAddStaple: (StapleItem) -> Unit,
    onAddAllStaples: () -> Unit = {},
    onSyncNow: () -> Unit,
    onQuantityChange: (ShoppingItem, Boolean) -> Unit,
    onImport: (String) -> Unit,
    onOpenDeals: () -> Unit = {},
    lists: List<Pair<String, String>> = emptyList(),
    activeListId: String = "default",
    onSwitchList: (String) -> Unit = {},
    onCreateList: (String) -> Unit = {},
    onShareList: () -> Unit = {}
) {
    var itemToDelete by remember { mutableStateOf<ShoppingItem?>(null) }
    var confirmClear by remember { mutableStateOf(false) }
    var showFinish by remember { mutableStateOf(false) }
    var showImport by remember { mutableStateOf(false) }
    var showNewList by rememberSaveable { mutableStateOf(false) }
    var newListName by rememberSaveable { mutableStateOf("") }
    var showSyncDetails by remember { mutableStateOf(false) }
    val visible = state.visibleItems()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = SkySpacing.lg,
            end = SkySpacing.lg,
            top = SkySpacing.lg,
            bottom = SkySpacing.fabClearance
        ),
        verticalArrangement = Arrangement.spacedBy(SkySpacing.sm)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(SkySpacing.xs)
            ) {
                PillChip(
                    text = stringResource(R.string.list_default),
                    selected = activeListId == "default",
                    onClick = { onSwitchList("default") }
                )
                lists.forEach { (id, name) ->
                    PillChip(
                        text = name,
                        selected = activeListId == id,
                        onClick = { onSwitchList(id) }
                    )
                }
                PillChip(
                    text = stringResource(R.string.list_add),
                    onClick = { showNewList = true }
                )
            }
        }

        item {
            Text(
                // Time-based, and it falls back to a bare greeting rather than "Good morning, ",
                // which reads like a bug.
                text =
                    if (state.memberName.isBlank()) {
                        stringResource(partOfDayRes())
                    } else {
                        stringResource(greetingRes(), state.memberName)
                    },
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.padding(top = SkySpacing.xs)
            )
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(SkySpacing.sm)
            ) {
                PillChip(
                    text = stringResource(R.string.filter_all) + " (" + state.items.size + ")",
                    selected = state.filter == ItemFilter.ALL,
                    onClick = { onFilter(ItemFilter.ALL) }
                )
                PillChip(
                    text = stringResource(R.string.filter_to_buy) + " (" + state.toBuyCount + ")",
                    selected = state.filter == ItemFilter.TO_BUY,
                    onClick = { onFilter(ItemFilter.TO_BUY) }
                )
                PillChip(
                    text = stringResource(R.string.filter_in_cart) + " (" + state.inCartCount + ")",
                    selected = state.filter == ItemFilter.IN_CART,
                    onClick = { onFilter(ItemFilter.IN_CART) }
                )
            }
        }

        item { BudgetHero(state = state, onEditBudget = onEditBudget) }

        // Search sits below the overview: the top of the screen answers "how am I doing", and the
        // search answers "where is that item" - a question asked second.
        item {
            OutlinedTextField(
                value = state.query,
                onValueChange = onQuery,
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                placeholder = { Text(stringResource(R.string.search_hint)) },
                singleLine = true,
                shape = RoundedCornerShape(99.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }

        item {
            StatusRow(
                state = state,
                onSyncNow = {
                    if (state.lastSyncError != null) showSyncDetails = true else onSyncNow()
                }
            )
        }

        item {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(SkySpacing.xs)
            ) {
                PillChip(
                    text = stringResource(R.string.deals_title),
                    onClick = onOpenDeals
                )
                PillChip(
                    text = stringResource(R.string.sort_prefix) + ": " +
                        stringResource(sortLabelRes(state.sort)),
                    onClick = { onSort(nextSort(state.sort)) }
                )
                if (state.inCartCount > 0) {
                    PillChip(
                        text = stringResource(R.string.finish_trip),
                        onClick = { showFinish = true }
                    )
                    PillChip(
                        text = stringResource(R.string.clear_checked),
                        onClick = { confirmClear = true }
                    )
                }
                PillChip(
                    text = stringResource(R.string.import_action),
                    onClick = { showImport = true }
                )
                PillChip(
                    text = stringResource(R.string.share_list),
                    onClick = onShareList
                )
            }
        }

        if (state.staples.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(SkySpacing.xs)) {
                    SectionHeader(
                        title = stringResource(R.string.staples_title),
                        action = stringResource(R.string.staples_add_all),
                        onAction = onAddAllStaples
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(SkySpacing.sm),
                        verticalArrangement = Arrangement.spacedBy(SkySpacing.xs)
                    ) {
                        state.staples.forEach { staple ->
                            PillChip(text = staple.name, onClick = { onAddStaple(staple) })
                        }
                    }
                }
            }
        }

        if (state.quickAddNames.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(SkySpacing.xs)) {
                    SectionHeader(title = stringResource(R.string.quick_add))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(SkySpacing.sm),
                        verticalArrangement = Arrangement.spacedBy(SkySpacing.xs)
                    ) {
                        state.quickAddNames.forEach { frequent ->
                            PillChip(text = frequent, onClick = { onQuickAdd(frequent) })
                        }
                    }
                }
            }
        }

        if (visible.isEmpty()) {
            item {
                val emptyText = when (state.filter) {
                    ItemFilter.ALL -> stringResource(R.string.list_empty)
                    ItemFilter.TO_BUY -> stringResource(R.string.list_empty_to_buy)
                    ItemFilter.IN_CART -> stringResource(R.string.list_empty_in_cart)
                }
                EmptyState(title = emptyText, icon = Icons.Filled.ShoppingCart)
            }
        } else {
            items(visible, key = { it.id }) { item ->
                ShoppingItemRow(
                    item = item,
                    modifier = Modifier.animateItem(),
                    onToggle = { onToggle(item) },
                    onEdit = { onEdit(item) },
                    onDelete = { itemToDelete = item },
                    onQuantityChange = { increase -> onQuantityChange(item, increase) }
                )
            }
        }
    }

    itemToDelete?.let { item ->
        AlertDialog(
            onDismissRequest = { itemToDelete = null },
            title = { Text(stringResource(R.string.delete_item)) },
            text = { Text(stringResource(R.string.delete_item_message, item.name)) },
            confirmButton = {
                TextButton(onClick = {
                    onDelete(item)
                    itemToDelete = null
                }) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = {
                TextButton(onClick = { itemToDelete = null }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    if (showSyncDetails) {
        val error = state.lastSyncError
        AlertDialog(
            onDismissRequest = { showSyncDetails = false },
            title = { Text(stringResource(R.string.sync_details_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(SkySpacing.sm)) {
                    // A sentence first, then the raw text. "HTTP 401" tells the person nothing;
                    // "your sign-in expired" tells them what to do about it.
                    Text(
                        text =
                            if (error == null) stringResource(R.string.sync_no_error)
                            else stringResource(syncReasonRes(error)),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    if (error != null) {
                        Text(
                            text = error.take(200),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (state.lastSyncedAt > 0L) {
                        Text(
                            text = stringResource(R.string.sync_last_attempt),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showSyncDetails = false
                    onSyncNow()
                }) { Text(stringResource(R.string.sync_retry)) }
            },
            dismissButton = {
                TextButton(onClick = { showSyncDetails = false }) {
                    Text(stringResource(R.string.close))
                }
            }
        )
    }

    if (showFinish) {
        FinishTripDialog(
            state = state,
            onDismiss = { showFinish = false },
            onClearChecked = {
                onClearChecked()
                showFinish = false
            }
        )
    }

    if (showNewList) {
        AlertDialog(
            onDismissRequest = { showNewList = false },
            title = { Text(stringResource(R.string.list_add)) },
            text = {
                OutlinedTextField(
                    value = newListName,
                    onValueChange = { newListName = it.take(30) },
                    label = { Text(stringResource(R.string.list_name)) },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(
                    enabled = newListName.isNotBlank(),
                    onClick = {
                        onCreateList(newListName)
                        newListName = ""
                        showNewList = false
                    }
                ) { Text(stringResource(R.string.save)) }
            },
            dismissButton = {
                TextButton(onClick = { showNewList = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    if (showImport) {
        ImportDialog(
            onDismiss = { showImport = false },
            onConfirm = { text ->
                onImport(text)
                showImport = false
            }
        )
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text(stringResource(R.string.clear_checked_title)) },
            text = {
                Text(
                    stringResource(R.string.clear_checked_message, state.inCartCount)
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onClearChecked()
                    confirmClear = false
                }) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

/**
 * The budget, as one hero card: the number, how far through it is, and three supporting figures.
 *
 * The bar's colour is the state, and the state is also written down. A person who cannot separate
 * Champagne from red still reads "over budget" in words further down the card.
 */
@Composable
private fun BudgetHero(state: ShoppingUiState, onEditBudget: () -> Unit) {
    val motion = motionDuration(Motion.NORMAL)
    val animatedProgress by animateFloatAsState(
        targetValue = state.progress,
        animationSpec = tween(motion),
        label = "budgetProgress"
    )
    HeroCard(
        label = stringResource(R.string.budget_title),
        value = state.budget.asRupees(),
        caption = if (state.budget <= 0.0) stringResource(R.string.budget_not_set) else null,
        progress = if (state.budget > 0.0) animatedProgress else null,
        progressColor =
            if (state.isOverBudget) MaterialTheme.colorScheme.error else BrandChampagne,
        stats = listOf(
            HeroStat(stringResource(R.string.budget_spent), state.spent.asRupees()),
            HeroStat(stringResource(R.string.budget_remaining), state.remaining.asRupees()),
            HeroStat(stringResource(R.string.budget_planned), state.planned.asRupees())
        ),
        actionLabel =
            if (state.budget <= 0.0) stringResource(R.string.budget_set)
            else stringResource(R.string.budget_change),
        onAction = onEditBudget
    )
}

/**
 * One line of the list.
 *
 * The card is flat on purpose: the tap target is the name block, the checkbox is a real checkbox,
 * and the stepper lives under the row so a thumb reaching for "add one more" cannot hit "delete"
 * by mistake. A completed row fades to 55% rather than disappearing, so an accidental tap is easy
 * to undo.
 */
@Composable
private fun ShoppingItemRow(
    item: ShoppingItem,
    modifier: Modifier = Modifier,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onQuantityChange: (Boolean) -> Unit
) {
    val motion = motionDuration(Motion.FAST)
    val contentAlpha by animateFloatAsState(
        targetValue = if (item.isPurchased) SkyGlass.CompletedRowAlpha else 1f,
        animationSpec = tween(motion),
        label = "rowAlpha"
    )

    val unitText = stringResource(unitLabelRes(item.unit))
    val categoryText = categoryLabel(item.category)
    val activityText = when {
        item.isPurchased && item.checkedBy.isNotBlank() ->
            stringResource(R.string.checked_by, item.checkedBy)

        item.addedBy.isNotBlank() -> stringResource(R.string.added_by, item.addedBy)
        else -> ""
    }

    PremiumCard(
        modifier = modifier,
        contentPadding = PaddingValues(SkySpacing.md)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val haptics = LocalHapticFeedback.current
            Checkbox(
                checked = item.isPurchased,
                onCheckedChange = {
                    // LongPress is the standard weight for a toggle; the lighter types are
                    // imperceptible on most phones and read as a broken button.
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onToggle()
                }
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .alpha(contentAlpha)
                    .clickable { onEdit() }
                    .padding(vertical = SkySpacing.xs)
            ) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textDecoration = if (item.isPurchased) TextDecoration.LineThrough else null
                )
                Text(
                    text = "$unitText · $categoryText",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (item.note.isNotBlank()) {
                    Text(
                        text = item.note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (activityText.isNotBlank()) {
                    Text(
                        text = activityText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (item.lineEstimate > 0.0) {
                Text(
                    text = item.lineEstimate.asRupees(),
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(start = SkySpacing.xs)
                )
            }

            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Filled.Delete,
                    contentDescription = stringResource(R.string.delete)
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 48.dp, end = SkySpacing.xs),
            verticalAlignment = Alignment.CenterVertically
        ) {
            QuantityStepper(
                value = formatQuantity(item.quantity),
                onDecrease = { onQuantityChange(false) },
                onIncrease = { onQuantityChange(true) },
                decreaseLabel = stringResource(R.string.qty_decrease),
                increaseLabel = stringResource(R.string.qty_increase)
            )
            Spacer(Modifier.weight(1f))
            if (item.priority == ShoppingPriority.TODAY.key) {
                PillChip(
                    text = stringResource(R.string.priority_today),
                    accent = true,
                    onClick = onEdit
                )
            }
        }
    }
}

/**
 * The one-line sync state: a dot and a word, with the detail one tap away.
 *
 * The estimate and the pending count are chips beside it rather than a row of their own, because
 * three separate rows of small text was the main reason the top of this screen felt busy.
 */
@Composable
private fun StatusRow(state: ShoppingUiState, onSyncNow: () -> Unit) {
    val visual = when {
        !state.cloudEnabled -> SyncVisualState.Offline
        state.isSyncing -> SyncVisualState.Syncing
        state.lastSyncError != null -> SyncVisualState.Problem
        else -> SyncVisualState.Synced
    }
    val label = when {
        !state.cloudEnabled -> stringResource(R.string.sync_local_only)
        state.isSyncing -> stringResource(R.string.sync_running)
        state.lastSyncError != null -> stringResource(R.string.sync_failed)
        state.lastSyncedAt > 0L -> stringResource(R.string.sync_done)
        else -> stringResource(R.string.sync_tap)
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(SkySpacing.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (state.estimateMinutes > 0) {
            PillChip(
                text = stringResource(R.string.estimate_value, state.estimateMinutes),
                onClick = onSyncNow
            )
        }
        SyncBadge(state = visual, label = label, onClick = onSyncNow)
        if (state.pendingSyncCount > 0) {
            PillChip(
                text = stringResource(R.string.sync_pending, state.pendingSyncCount),
                accent = true,
                onClick = onSyncNow
            )
        }
    }
}

private fun nextSort(current: SortOrder): SortOrder = when (current) {
    SortOrder.ADDED -> SortOrder.NAME
    SortOrder.NAME -> SortOrder.CATEGORY
    SortOrder.CATEGORY -> SortOrder.ADDED
}

private fun sortLabelRes(sort: SortOrder): Int = when (sort) {
    SortOrder.ADDED -> R.string.sort_added
    SortOrder.NAME -> R.string.sort_name
    SortOrder.CATEGORY -> R.string.sort_category
}

@Composable
private fun FinishTripDialog(
    state: ShoppingUiState,
    onDismiss: () -> Unit,
    onClearChecked: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.finish_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(SkySpacing.sm)) {
                Row(Modifier.fillMaxWidth()) {
                    Text(
                        text = stringResource(R.string.finish_bought),
                        modifier = Modifier.weight(1f)
                    )
                    Text(text = state.inCartCount.toString())
                }
                Row(Modifier.fillMaxWidth()) {
                    Text(
                        text = stringResource(R.string.finish_spent),
                        modifier = Modifier.weight(1f)
                    )
                    Text(text = state.spent.asRupees())
                }
                if (state.budget > 0.0) {
                    Row(Modifier.fillMaxWidth()) {
                        Text(
                            text = stringResource(R.string.finish_budget),
                            modifier = Modifier.weight(1f)
                        )
                        Text(text = state.budget.asRupees())
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = SkySpacing.xs))
                    Row(Modifier.fillMaxWidth()) {
                        Text(
                            text = stringResource(
                                if (state.isOverBudget) R.string.finish_over
                                else R.string.finish_under
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = if (state.isOverBudget) {
                                (state.spent - state.budget).asRupees()
                            } else {
                                state.remaining.asRupees()
                            },
                            color = if (state.isOverBudget) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onClearChecked) {
                Text(stringResource(R.string.finish_clear))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) }
        }
    )
}

@Composable
private fun ImportDialog(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var text by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.import_title)) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                placeholder = { Text(stringResource(R.string.import_hint)) },
                minLines = 5,
                maxLines = 10,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(
                enabled = text.isNotBlank(),
                onClick = { onConfirm(text) }
            ) { Text(stringResource(R.string.import_confirm)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    )
}

/**
 * Turns whatever the sync layer recorded into a sentence a person can act on.
 *
 * The raw text is still shown underneath, because when this mapping is wrong the raw text is the
 * only way to find out - and a wrong friendly message is worse than a correct technical one.
 */
private fun syncReasonRes(error: String): Int {
    val text = error.lowercase()
    return when {
        "401" in text || "unauthor" in text || "token" in text ->
            R.string.sync_reason_auth
        "timeout" in text || "unable to resolve" in text || "connect" in text ||
            "network" in text || "unknownhost" in text ->
            R.string.sync_reason_network
        "500" in text || "502" in text || "503" in text || "server" in text ->
            R.string.sync_reason_server
        "conflict" in text -> R.string.sync_reason_conflict
        else -> R.string.sync_reason_unknown
    }
}
