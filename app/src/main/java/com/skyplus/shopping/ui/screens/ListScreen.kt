package com.skyplus.shopping.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.skyplus.shopping.R
import com.skyplus.shopping.ui.components.SkyField
import com.skyplus.shopping.ui.components.SkySheet
import com.skyplus.shopping.data.ShoppingItem
import com.skyplus.shopping.data.ShoppingPriority
import com.skyplus.shopping.data.StapleItem
import com.skyplus.shopping.ui.ItemFilter
import com.skyplus.shopping.ui.ShoppingUiState
import com.skyplus.shopping.ui.SortOrder
import com.skyplus.shopping.ui.asRupees
import com.skyplus.shopping.ui.Motion
import com.skyplus.shopping.ui.categoryLabel
import com.skyplus.shopping.ui.categoryLabelRes
import com.skyplus.shopping.ui.motionDuration
import com.skyplus.shopping.ui.skyContentSizeSpec
import com.skyplus.shopping.ui.skyFadeSpec
import com.skyplus.shopping.ui.skyPlacementSpec
import com.skyplus.shopping.ui.formatQuantity
import com.skyplus.shopping.ui.priorityLabelRes
import com.skyplus.shopping.ui.unitLabelRes
import com.skyplus.shopping.ui.theme.SkyBubbleShapes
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
    onAddAllStaples: () -> Unit = {},
    onSyncNow: () -> Unit,
    onQuantityChange: (ShoppingItem, Boolean) -> Unit,
    onImport: (String) -> Unit,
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
        modifier = Modifier.fillMaxSize().testTag("screen_list"),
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
                AssistChip(
                    onClick = { onSwitchList("default") },
                    label = { Text(stringResource(R.string.list_default)) },
                    colors = if (activeListId == "default") {
                        androidx.compose.material3.AssistChipDefaults.assistChipColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            labelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    } else {
                        androidx.compose.material3.AssistChipDefaults.assistChipColors()
                    }
                )
                lists.forEach { (id, name) ->
                    AssistChip(
                        onClick = { onSwitchList(id) },
                        label = { Text(name) },
                        colors = if (activeListId == id) {
                            androidx.compose.material3.AssistChipDefaults.assistChipColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                labelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        } else {
                            androidx.compose.material3.AssistChipDefaults.assistChipColors()
                        }
                    )
                }
                AssistChip(
                    onClick = { showNewList = true },
                    label = { Text(stringResource(R.string.list_add)) }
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
                style = MaterialTheme.typography.headlineSmall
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

        // Search sits below the overview: the top of the screen answers "how am I doing", and the
        // search answers "where is that item" - a question asked second.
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
                TextButton(onClick = { onSort(nextSort(state.sort)) }) {
                    Text(
                        stringResource(R.string.sort_prefix) + ": " +
                            stringResource(sortLabelRes(state.sort))
                    )
                }
                if (state.inCartCount > 0) {
                    TextButton(onClick = { showFinish = true }) {
                        Text(stringResource(R.string.finish_trip))
                    }
                }
                if (state.inCartCount > 0) {
                    TextButton(onClick = { confirmClear = true }) {
                        Text(stringResource(R.string.clear_checked))
                    }
                }
                TextButton(onClick = { showImport = true }) {
                    Text(stringResource(R.string.import_action))
                }
                TextButton(onClick = onShareList) {
                    Text(stringResource(R.string.share_list))
                }
            }
        }

        if (state.staples.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(SkySpacing.xs)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.staples_title),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TextButton(onClick = onAddAllStaples) {
                            Text(stringResource(R.string.staples_add_all))
                        }
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(SkySpacing.sm),
                        verticalArrangement = Arrangement.spacedBy(SkySpacing.xs)
                    ) {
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
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(SkySpacing.sm),
                        verticalArrangement = Arrangement.spacedBy(SkySpacing.xs)
                    ) {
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
                // Token-driven list motion: the bare `animateItem()` used Material's default spring,
                // which ignored the system "remove animations" setting.
                val itemFade = skyFadeSpec()
                val itemPlacement = skyPlacementSpec()
                ShoppingItemRow(
                    item = item,
                    modifier = Modifier.animateItem(
                        fadeInSpec = itemFade,
                        placementSpec = itemPlacement,
                        fadeOutSpec = itemFade,
                    ),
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

            // The card is titled Budget, so its big number is the budget. It used to be the amount
            // spent, unlabelled - which meant a card reading "Budget ... Rs 0.00" sat above a line
            // reading "Remaining Rs 1,000.00". Both were right and together they read as a bug.
            Text(text = state.budget.asRupees(), style = MaterialTheme.typography.headlineMedium)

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
    onDelete: () -> Unit,
    onQuantityChange: (Boolean) -> Unit
) {
    val motion = motionDuration(Motion.FAST)
    val contentAlpha by animateFloatAsState(
        targetValue = if (item.isPurchased) 0.55f else 1f,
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

    Card(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = SkySpacing.xs),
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
                            color = MaterialTheme.colorScheme.secondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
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
                    Icon(
                        Icons.Filled.Delete,
                        contentDescription = stringResource(R.string.delete)
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 48.dp, end = SkySpacing.sm, bottom = SkySpacing.xs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(SkySpacing.xs)
            ) {
                StepperButton(
                    icon = Icons.Filled.Remove,
                    descriptionRes = R.string.qty_decrease,
                    onClick = { onQuantityChange(false) }
                )
                Text(
                    text = formatQuantity(item.quantity),
                    style = MaterialTheme.typography.titleSmall,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    modifier = Modifier.widthIn(min = 28.dp)
                )
                StepperButton(
                    icon = Icons.Filled.Add,
                    descriptionRes = R.string.qty_increase,
                    onClick = { onQuantityChange(true) }
                )
                Spacer(Modifier.weight(1f))
                if (item.priority == ShoppingPriority.TODAY.key) {
                    CompactPill(
                        text = stringResource(R.string.priority_today),
                        container = MaterialTheme.colorScheme.tertiary,
                        content = MaterialTheme.colorScheme.onTertiary
                    )
                }
            }
        }
    }
}

/** 48 dp touch target, as the Android accessibility guideline asks. */
@Composable
private fun StepperButton(
    icon: ImageVector,
    @androidx.annotation.StringRes descriptionRes: Int,
    onClick: () -> Unit
) {
    IconButton(onClick = onClick, modifier = Modifier.size(48.dp)) {
        Icon(
            imageVector = icon,
            contentDescription = stringResource(descriptionRes),
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun EmptyHint(text: String) {
    // No card: a panel around one sentence gives an empty list the weight of a panel, and nothing
    // is being contained. Centred and quiet, sitting on the page it belongs to.
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .padding(SkySpacing.xl),
    )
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
    val baseModifier = Modifier.animateContentSize(animationSpec = skyContentSizeSpec())
    Surface(
        color = container,
        contentColor = content,
        shape = SkyBubbleShapes.pill,
        modifier = if (onClick == null) baseModifier else baseModifier.clickable { onClick() }
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = SkySpacing.md, vertical = SkySpacing.xs)
        )
    }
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
                            else MaterialTheme.colorScheme.secondary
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

    SkySheet(
        title = stringResource(R.string.import_title),
        onDismissRequest = onDismiss,
        testTag = "import_sheet",
    ) {
        SkyField(
            value = text,
            onValueChange = { text = it },
            placeholder = stringResource(R.string.import_hint),
            singleLine = false,
            minLines = 5,
            maxLines = 10,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
            modifier = Modifier.fillMaxWidth()
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("import_cancel")
            ) { Text(stringResource(R.string.cancel)) }
            TextButton(
                enabled = text.isNotBlank(),
                onClick = { onConfirm(text) },
                modifier = Modifier.testTag("import_confirm")
            ) { Text(stringResource(R.string.import_confirm)) }
        }
    }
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

/** Morning before noon, afternoon until six, evening after. */
@Composable
private fun greetingRes(): Int {
    val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
    return when {
        hour < 12 -> R.string.greeting_morning
        hour < 18 -> R.string.greeting_afternoon
        else -> R.string.greeting_evening
    }
}

@Composable
private fun partOfDayRes(): Int {
    val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
    return when {
        hour < 12 -> R.string.greeting_anonymous_morning
        hour < 18 -> R.string.greeting_anonymous_afternoon
        else -> R.string.greeting_anonymous_evening
    }
}
