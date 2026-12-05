package com.skyplus.shopping.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.skyplus.shopping.R
import com.skyplus.shopping.data.ShoppingItem
import com.skyplus.shopping.data.ShoppingPriority
import com.skyplus.shopping.data.StapleItem
import com.skyplus.shopping.ui.ItemFilter
import com.skyplus.shopping.ui.ShoppingUiState
import com.skyplus.shopping.ui.SortOrder
import com.skyplus.shopping.ui.asRupees
import com.skyplus.shopping.ui.Motion
import com.skyplus.shopping.ui.categoryLabelRes
import com.skyplus.shopping.ui.motionDuration
import com.skyplus.shopping.ui.formatQuantity
import com.skyplus.shopping.ui.priorityLabelRes
import com.skyplus.shopping.ui.unitLabelRes
import com.skyplus.shopping.ui.theme.SkySpacing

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
    onSyncNow: () -> Unit
) {
    var itemToDelete by remember { mutableStateOf<ShoppingItem?>(null) }
    var confirmClear by remember { mutableStateOf(false) }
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
            OutlinedTextField(
                value = state.query,
                onValueChange = onQuery,
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                placeholder = { Text(stringResource(R.string.search_hint)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(SkySpacing.sm)
            ) {
                FilterChip(
                    selected = state.filter == ItemFilter.ALL,
                    onClick = { onFilter(ItemFilter.ALL) },
                    label = {
                        Text(
                            stringResource(R.string.filter_all) + " (" + state.items.size + ")"
                        )
                    }
                )
                FilterChip(
                    selected = state.filter == ItemFilter.TO_BUY,
                    onClick = { onFilter(ItemFilter.TO_BUY) },
                    label = {
                        Text(
                            stringResource(R.string.filter_to_buy) +
                                " (" + state.toBuyCount + ")"
                        )
                    }
                )
                FilterChip(
                    selected = state.filter == ItemFilter.IN_CART,
                    onClick = { onFilter(ItemFilter.IN_CART) },
                    label = {
                        Text(
                            stringResource(R.string.filter_in_cart) +
                                " (" + state.inCartCount + ")"
                        )
                    }
                )
            }
        }

        item { BudgetCard(state = state, onEditBudget = onEditBudget) }

        item { StatusRow(state = state, onSyncNow = onSyncNow) }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = { onSort(nextSort(state.sort)) }) {
                    Text(
                        stringResource(R.string.sort_prefix) + ": " +
                            stringResource(sortLabelRes(state.sort))
                    )
                }
                Spacer(Modifier.weight(1f))
                if (state.inCartCount > 0) {
                    TextButton(onClick = { confirmClear = true }) {
                        Text(stringResource(R.string.clear_checked))
                    }
                }
            }
        }

        if (state.staples.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(SkySpacing.xs)) {
                    Text(
                        text = stringResource(R.string.staples_title),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(SkySpacing.sm)) {
                        state.staples.forEach { staple ->
                            AssistChip(
                                onClick = { onAddStaple(staple) },
                                label = { Text(staple.name) }
                            )
                        }
                    }
                }
            }
        }

        if (state.quickAddNames.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(SkySpacing.xs)) {
                    Text(
                        text = stringResource(R.string.quick_add),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(SkySpacing.sm)) {
                        state.quickAddNames.forEach { frequent ->
                            AssistChip(
                                onClick = { onQuickAdd(frequent) },
                                label = { Text(frequent) }
                            )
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
                EmptyHint(emptyText)
            }
        } else {
            items(visible, key = { it.id }) { item ->
                ShoppingItemRow(
                    item = item,
                    modifier = Modifier.animateItem(),
                    onToggle = { onToggle(item) },
                    onEdit = { onEdit(item) },
                    onDelete = { itemToDelete = item }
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
private fun BudgetCard(state: ShoppingUiState, onEditBudget: () -> Unit) {
    val motion = motionDuration(Motion.NORMAL)
    val animatedProgress by animateFloatAsState(
        targetValue = state.progress,
        animationSpec = tween(motion),
        label = "budgetProgress"
    )
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        )
    ) {
        Column(
            modifier = Modifier.padding(SkySpacing.lg),
            verticalArrangement = Arrangement.spacedBy(SkySpacing.sm)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.budget_title),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = onEditBudget,
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.tertiary
                    )
                ) {
                    Text(
                        stringResource(
                            if (state.budget <= 0.0) R.string.budget_set
                            else R.string.budget_change
                        )
                    )
                }
            }

            Text(text = state.spent.asRupees(), style = MaterialTheme.typography.headlineMedium)

            LinearProgressIndicator(
                progress = { animatedProgress },
                color = MaterialTheme.colorScheme.tertiary,
                trackColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.24f),
                modifier = Modifier.fillMaxWidth()
            )

            Row(modifier = Modifier.fillMaxWidth()) {
                StatColumn(
                    label = stringResource(R.string.budget_spent),
                    value = state.spent.asRupees(),
                    modifier = Modifier.weight(1f)
                )
                StatColumn(
                    label = stringResource(R.string.budget_remaining),
                    value = state.remaining.asRupees(),
                    modifier = Modifier.weight(1f)
                )
                StatColumn(
                    label = stringResource(R.string.budget_planned),
                    value = state.planned.asRupees(),
                    modifier = Modifier.weight(1f)
                )
            }

            if (state.isOverBudget) {
                Text(
                    text = stringResource(R.string.budget_over),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.tertiary
                )
            }
        }
    }
}

@Composable
private fun StatColumn(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(text = label, style = MaterialTheme.typography.labelSmall)
        Text(text = value, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun ShoppingItemRow(
    item: ShoppingItem,
    modifier: Modifier = Modifier,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val motion = motionDuration(Motion.FAST)
    val contentAlpha by animateFloatAsState(
        targetValue = if (item.isPurchased) 0.55f else 1f,
        animationSpec = tween(motion),
        label = "rowAlpha"
    )
    val quantityText = formatQuantity(item.quantity)
    val unitText = stringResource(unitLabelRes(item.unit))
    val categoryText = stringResource(categoryLabelRes(item.category))
    val activityText = when {
        item.isPurchased && item.checkedBy.isNotBlank() ->
            stringResource(R.string.checked_by, item.checkedBy)

        item.addedBy.isNotBlank() -> stringResource(R.string.added_by, item.addedBy)
        else -> ""
    }

    Card(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = SkySpacing.xs, end = SkySpacing.xs),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(checked = item.isPurchased, onCheckedChange = { onToggle() })

            Column(
                modifier = Modifier
                    .weight(1f)
                    .alpha(contentAlpha)
                    .clickable { onEdit() }
                    .padding(vertical = SkySpacing.md)
            ) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.bodyLarge,
                    textDecoration = if (item.isPurchased) TextDecoration.LineThrough else null
                )
                Text(
                    text = "$quantityText $unitText · $categoryText",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (item.note.isNotBlank()) {
                    Text(
                        text = item.note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (activityText.isNotBlank()) {
                    Text(
                        text = activityText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                if (item.priority == ShoppingPriority.TODAY.key) {
                    CompactPill(
                        text = stringResource(R.string.priority_today),
                        container = MaterialTheme.colorScheme.tertiary,
                        content = MaterialTheme.colorScheme.onTertiary
                    )
                }
            }

            if (item.lineEstimate > 0.0) {
                Text(
                    text = item.lineEstimate.asRupees(),
                    style = MaterialTheme.typography.labelLarge
                )
            }

            IconButton(onClick = onDelete) {
                Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.delete))
            }
        }
    }
}

@Composable
private fun EmptyHint(text: String) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(SkySpacing.xl)
        )
    }
}

@Composable
private fun StatusRow(state: ShoppingUiState, onSyncNow: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(SkySpacing.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (state.estimateMinutes > 0) {
            CompactPill(
                text = stringResource(R.string.estimate_value, state.estimateMinutes),
                container = MaterialTheme.colorScheme.secondaryContainer,
                content = MaterialTheme.colorScheme.onSecondaryContainer
            )
        }

        CompactPill(
            text = when {
                !state.cloudEnabled -> stringResource(R.string.sync_local_only)
                state.isSyncing -> stringResource(R.string.sync_running)
                state.lastSyncError != null -> stringResource(R.string.sync_failed)
                state.lastSyncedAt > 0L -> stringResource(R.string.sync_done)
                else -> stringResource(R.string.sync_tap)
            },
            container = MaterialTheme.colorScheme.surfaceVariant,
            content = MaterialTheme.colorScheme.onSurfaceVariant,
            onClick = onSyncNow
        )

        if (state.pendingSyncCount > 0) {
            CompactPill(
                text = stringResource(R.string.sync_pending, state.pendingSyncCount),
                container = MaterialTheme.colorScheme.tertiary,
                content = MaterialTheme.colorScheme.onTertiary
            )
        }
    }
}

@Composable
private fun CompactPill(
    text: String,
    container: Color,
    content: Color,
    onClick: (() -> Unit)? = null
) {
    val baseModifier = Modifier.animateContentSize()
    Surface(
        color = container,
        contentColor = content,
        shape = RoundedCornerShape(50),
        modifier = if (onClick == null) baseModifier else baseModifier.clickable { onClick() }
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = SkySpacing.md, vertical = SkySpacing.xs)
        )
    }
}
