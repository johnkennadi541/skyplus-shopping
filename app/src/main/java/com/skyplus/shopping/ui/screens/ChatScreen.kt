package com.skyplus.shopping.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.skyplus.shopping.R
import com.skyplus.shopping.data.ChatMessage
import com.skyplus.shopping.data.ShoppingItem
import com.skyplus.shopping.ui.Motion
import com.skyplus.shopping.ui.formatQuantity
import com.skyplus.shopping.ui.unitLabelRes
import com.skyplus.shopping.ui.ShoppingUiState
import com.skyplus.shopping.ui.motionDuration
import com.skyplus.shopping.ui.theme.SkySpacing
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val timeFormat = SimpleDateFormat("hh:mm a", Locale.forLanguageTag("en-IN"))

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChatScreen(
    state: ShoppingUiState,
    onSend: (String, ShoppingItem?, Boolean) -> Unit,
    onDelete: (ChatMessage) -> Unit,
    onConvert: (ChatMessage) -> Unit
) {
    var input by rememberSaveable { mutableStateOf("") }
    var attached by remember { mutableStateOf<ShoppingItem?>(null) }
    var showAttachDialog by remember { mutableStateOf(false) }
    var actionTarget by remember { mutableStateOf<ChatMessage?>(null) }
    var convertedNotice by remember { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()
    val motion = motionDuration(Motion.NORMAL)

    LaunchedEffect(convertedNotice) {
        if (convertedNotice != null) {
            delay(1800)
            convertedNotice = null
        }
    }

    LaunchedEffect(state.chatMessages.size) {
        if (state.chatMessages.isNotEmpty()) {
            listState.animateScrollToItem(state.chatMessages.size - 1)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.padding(horizontal = SkySpacing.lg, vertical = SkySpacing.sm),
            verticalArrangement = Arrangement.spacedBy(SkySpacing.xs)
        ) {
            Text(
                text = stringResource(R.string.chat_title),
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = stringResource(R.string.chat_status_heading),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            val statusToStore = stringResource(R.string.status_to_store)
            val statusCheckout = stringResource(R.string.status_at_checkout)
            val statusOutOfStock = stringResource(R.string.status_out_of_stock)

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(SkySpacing.sm),
                verticalArrangement = Arrangement.spacedBy(SkySpacing.xs)
            ) {
                AssistChip(
                    onClick = { onSend(statusToStore, attached, true) },
                    label = { Text(statusToStore) }
                )
                AssistChip(
                    onClick = { onSend(statusCheckout, attached, true) },
                    label = { Text(statusCheckout) }
                )
                AssistChip(
                    onClick = { onSend(statusOutOfStock, attached, true) },
                    label = { Text(statusOutOfStock) }
                )
            }

            Text(
                text = stringResource(R.string.reply_heading),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            val replyOkay = stringResource(R.string.reply_okay)
            val replySkip = stringResource(R.string.reply_skip)
            val replySwap = stringResource(R.string.reply_swap)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(SkySpacing.sm),
                verticalArrangement = Arrangement.spacedBy(SkySpacing.xs)
            ) {
                SuggestionChip(
                    onClick = { onSend(replyOkay, attached, false) },
                    label = { Text(replyOkay) }
                )
                SuggestionChip(
                    onClick = { onSend(replySkip, attached, false) },
                    label = { Text(replySkip) }
                )
                SuggestionChip(
                    onClick = { onSend(replySwap, attached, false) },
                    label = { Text(replySwap) }
                )
            }
        }

        HorizontalDivider()

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(SkySpacing.lg),
            verticalArrangement = Arrangement.spacedBy(SkySpacing.sm)
        ) {
            if (state.chatMessages.isEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.chat_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(SkySpacing.xl)
                    )
                }
            } else {
                items(state.chatMessages, key = { it.id }) { message ->
                    MessageBubble(
                        message = message,
                        isMine = message.senderName == state.memberName,
                        modifier = Modifier.animateItem(),
                        onLongPress = { actionTarget = message }
                    )
                }
            }
        }

        HorizontalDivider()

        Column(modifier = Modifier.padding(SkySpacing.sm)) {
            AnimatedVisibility(
                visible = convertedNotice != null,
                enter = fadeIn(tween(motion)),
                exit = fadeOut(tween(motion))
            ) {
                Text(
                    text = stringResource(R.string.chat_converted, convertedNotice.orEmpty()),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.padding(horizontal = SkySpacing.sm, vertical = SkySpacing.xs)
                )
            }

            attached?.let { item ->
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = SkySpacing.sm, vertical = SkySpacing.xs)
                ) {
                    Row(
                        modifier = Modifier.padding(start = SkySpacing.md),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.chat_attached_to, item.name),
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { attached = null }) {
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = stringResource(R.string.cancel)
                            )
                        }
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { showAttachDialog = true }) {
                    Icon(
                        Icons.Filled.AttachFile,
                        contentDescription = stringResource(R.string.chat_attach_item)
                    )
                }
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it.take(300) },
                    placeholder = { Text(stringResource(R.string.chat_hint)) },
                    maxLines = 4,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    enabled = input.isNotBlank(),
                    onClick = {
                        onSend(input, attached, false)
                        input = ""
                        attached = null
                    }
                ) {
                    Icon(Icons.Filled.Send, contentDescription = stringResource(R.string.chat_send))
                }
            }
        }
    }

    if (showAttachDialog) {
        val candidates = state.items.filter { !it.isPurchased }
        AlertDialog(
            onDismissRequest = { showAttachDialog = false },
            title = { Text(stringResource(R.string.chat_attach_title)) },
            text = {
                if (candidates.isEmpty()) {
                    Text(stringResource(R.string.list_empty_to_buy))
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                        items(candidates, key = { it.id }) { item ->
                            val quantityText = formatQuantity(item.quantity)
                            val unitText = stringResource(unitLabelRes(item.unit))
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        attached = item
                                        showAttachDialog = false
                                    }
                                    .padding(vertical = SkySpacing.sm)
                            ) {
                                Text(
                                    text = item.name,
                                    style = MaterialTheme.typography.bodyLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "$quantityText $unitText",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            HorizontalDivider()
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAttachDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    actionTarget?.let { message ->
        AlertDialog(
            onDismissRequest = { actionTarget = null },
            title = { Text(message.text) },
            text = null,
            confirmButton = {
                TextButton(onClick = {
                    onConvert(message)
                    convertedNotice = message.text
                    actionTarget = null
                }) { Text(stringResource(R.string.chat_convert_item)) }
            },
            dismissButton = {
                TextButton(onClick = {
                    onDelete(message)
                    actionTarget = null
                }) { Text(stringResource(R.string.chat_delete)) }
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageBubble(
    message: ChatMessage,
    isMine: Boolean,
    modifier: Modifier = Modifier,
    onLongPress: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start
    ) {
        Card(
            modifier = modifier
                .widthIn(max = 300.dp)
                .combinedClickable(onClick = {}, onLongClick = onLongPress),
            colors = CardDefaults.cardColors(
                containerColor = if (isMine) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.surfaceVariant,
                contentColor = if (isMine) MaterialTheme.colorScheme.onPrimary
                else MaterialTheme.colorScheme.onSurface
            )
        ) {
            Column(modifier = Modifier.padding(SkySpacing.md)) {
                if (message.isStatus) {
                    Text(
                        text = stringResource(R.string.chat_status_heading),
                        style = MaterialTheme.typography.labelSmall
                    )
                }
                Text(text = message.text, style = MaterialTheme.typography.bodyMedium)
                if (message.hasLinkedItem) {
                    Text(
                        text = stringResource(R.string.chat_attached_to, message.linkedItemName),
                        style = MaterialTheme.typography.labelSmall
                    )
                }
                Text(
                    text = (if (isMine) "" else message.senderName + " · ") +
                        timeFormat.format(Date(message.createdAt)),
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }
    }
}
