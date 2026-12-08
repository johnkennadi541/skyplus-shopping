package com.skyplus.shopping.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.skyplus.shopping.R
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Error
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.skyplus.shopping.data.MessageTick
import com.skyplus.shopping.data.tick
import com.skyplus.shopping.data.ChatMessage
import com.skyplus.shopping.data.ShoppingItem
import com.skyplus.shopping.ui.Motion
import com.skyplus.shopping.ui.components.SyncStatusPill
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
    onRetryMessage: (ChatMessage) -> Unit = {},
    onSyncNow: () -> Unit = {},
    onOpenPlans: () -> Unit = {},
    onChatOpened: () -> Unit = {},
    onDelete: (ChatMessage) -> Unit,
    onConvert: (ChatMessage) -> Unit
) {
    var input by rememberSaveable { mutableStateOf("") }
    var attached by remember { mutableStateOf<ShoppingItem?>(null) }
    var showAttachDialog by remember { mutableStateOf(false) }
    var actionTarget by remember { mutableStateOf<ChatMessage?>(null) }
    var convertedNotice by remember { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()

    // A receipt is recorded because the conversation is on screen, and only then.
    LaunchedEffect(Unit) { onChatOpened() }
    val context = LocalContext.current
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

    Column(modifier = Modifier.fillMaxSize().imePadding()) {
        Column(
            modifier = Modifier.padding(horizontal = SkySpacing.lg, vertical = SkySpacing.sm)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.chat_title),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                // The same pill the list shows: a message waiting to send is exactly the moment
                // someone needs to know the cloud is not reachable.
                SyncStatusPill(state = state, onSyncNow = onSyncNow)
                TextButton(onClick = onOpenPlans) {
                    Text(stringResource(R.string.plans_open))
                }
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
                        onRetry = { onRetryMessage(message) },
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
            // Quick replies sit here, next to the thumb, instead of at the top of the screen: the
            // top of a chat is the hardest place on a phone to reach one-handed, and every row up
            // there is a row of conversation the user cannot see.
            QuickReplyDock(
                attached = attached,
                onSend = onSend
            )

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
                val haptics = LocalHapticFeedback.current
                IconButton(
                    enabled = input.isNotBlank(),
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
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
                Row {
                    // Copy first: it is the harmless action, and the one people reach for when a
                    // message contains an address or a price they need elsewhere.
                    TextButton(onClick = {
                        val clipboard =
                            context.getSystemService(android.content.Context.CLIPBOARD_SERVICE)
                                as android.content.ClipboardManager
                        clipboard.setPrimaryClip(
                            android.content.ClipData.newPlainText("message", message.text)
                        )
                        actionTarget = null
                    }) { Text(stringResource(R.string.chat_copy)) }

                    TextButton(onClick = {
                        onDelete(message)
                        actionTarget = null
                    }) { Text(stringResource(R.string.chat_delete)) }
                }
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
    onRetry: () -> Unit = {},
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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = (if (isMine) "" else message.senderName + " · ") +
                            timeFormat.format(Date(message.createdAt)),
                        style = MaterialTheme.typography.labelSmall
                    )
                    if (isMine) {
                        Spacer(modifier = Modifier.width(SkySpacing.xs))
                        MessageTickIndicator(
                            tick = message.tick,
                            onRetry = onRetry
                        )
                    }
                }
            }
        }
    }
}

/**
 * The quick replies, in one compact strip above the input bar.
 *
 * They used to sit at the top of the screen under two heading labels. That cost three things: the
 * hardest place on a phone to reach one-handed, two rows of vertical space taken from the
 * conversation, and two labels explaining chips that already say what they are.
 *
 * The two groups stay distinguishable without headings — a divider between them, and two different
 * chip shapes — because a heading here would cost exactly the space this move was meant to save.
 */
@Composable
private fun QuickReplyDock(
    attached: ShoppingItem?,
    onSend: (String, ShoppingItem?, Boolean) -> Unit
) {
    val statusToStore = stringResource(R.string.status_to_store)
    val statusCheckout = stringResource(R.string.status_at_checkout)
    val statusOutOfStock = stringResource(R.string.status_out_of_stock)
    val replyOkay = stringResource(R.string.reply_okay)
    val replySkip = stringResource(R.string.reply_skip)
    val replySwap = stringResource(R.string.reply_swap)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = SkySpacing.sm, vertical = SkySpacing.xs)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(SkySpacing.xs)
        ) {
            CompactChip(statusToStore) { onSend(statusToStore, attached, true) }
            CompactChip(statusCheckout) { onSend(statusCheckout, attached, true) }
            CompactChip(statusOutOfStock) { onSend(statusOutOfStock, attached, true) }

            // A divider instead of a second heading: the group changes, the height does not.
            Box(
                modifier = Modifier
                    .height(20.dp)
                    .width(1.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant)
            )

            CompactChip(replyOkay, filled = true) { onSend(replyOkay, attached, false) }
            CompactChip(replySkip, filled = true) { onSend(replySkip, attached, false) }
            CompactChip(replySwap, filled = true) { onSend(replySwap, attached, false) }
        }
    }
}

/** A chip small enough to sit in a dock without eating the conversation. */
@Composable
private fun CompactChip(
    label: String,
    filled: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.extraLarge,
        color =
            if (filled) MaterialTheme.colorScheme.secondaryContainer
            else MaterialTheme.colorScheme.surfaceVariant,
        contentColor =
            if (filled) MaterialTheme.colorScheme.onSecondaryContainer
            else MaterialTheme.colorScheme.onSurfaceVariant
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = SkySpacing.md, vertical = SkySpacing.xs)
        )
    }
}

/**
 * The tick next to a message you sent.
 *
 * Four states, and each one is also described to a screen reader — a check mark drawn in two
 * slightly different ways is not something everyone can see.
 */
@Composable
private fun MessageTickIndicator(tick: MessageTick, onRetry: () -> Unit) {
    val description =
        when (tick) {
            MessageTick.QUEUED -> stringResource(R.string.tick_queued)
            MessageTick.SENT -> stringResource(R.string.tick_sent)
            MessageTick.READ -> stringResource(R.string.tick_read)
            MessageTick.FAILED -> stringResource(R.string.tick_failed)
        }

    when (tick) {
        MessageTick.FAILED ->
            IconButton(
                onClick = onRetry,
                modifier = Modifier.size(28.dp)
            ) {
                Icon(
                    Icons.Filled.Error,
                    contentDescription = description,
                    tint = MaterialTheme.colorScheme.error
                )
            }
        else -> {
            val color =
                if (tick == MessageTick.READ) MaterialTheme.colorScheme.tertiary
                else MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.7f)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.semantics { contentDescription = description }
            ) {
                Icon(
                    Icons.Filled.Check,
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(14.dp)
                )
                if (tick == MessageTick.SENT || tick == MessageTick.READ) {
                    Icon(
                        Icons.Filled.Check,
                        contentDescription = null,
                        tint = color,
                        modifier = Modifier.size(14.dp).offset(x = (-6).dp)
                    )
                }
            }
        }
    }
}
