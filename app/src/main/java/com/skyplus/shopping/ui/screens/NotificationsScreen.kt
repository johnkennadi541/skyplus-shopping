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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.skyplus.shopping.R
import com.skyplus.shopping.ui.FeedEntry
import com.skyplus.shopping.ui.NotificationKind
import com.skyplus.shopping.ui.components.EmptyState
import com.skyplus.shopping.ui.components.PremiumCard
import com.skyplus.shopping.ui.components.SectionHeader
import com.skyplus.shopping.ui.components.bubble.MemberAvatar
import com.skyplus.shopping.ui.components.bubble.StatusDot
import com.skyplus.shopping.ui.dayLabel
import com.skyplus.shopping.ui.newestAt
import com.skyplus.shopping.ui.theme.SkyBubble
import com.skyplus.shopping.ui.theme.SkySpacing
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * What happened while you were not looking.
 *
 * Every line here is read from a record the app already keeps — a chat message, an item, an expense,
 * a plan. Nothing on this screen is stored for it, and the only state the feature adds is the single
 * "seen" timestamp in the settings store.
 *
 * Opening the screen marks it seen, up to the newest entry and no further. A "mark all read" button
 * would therefore do nothing, which is why there is not one.
 */
@Composable
fun NotificationsScreen(
    entries: List<FeedEntry>,
    onBack: () -> Unit,
    onSeen: (Long) -> Unit,
) {
    // Once per visit, and only up to the newest entry: stamping "now" would also mark read anything
    // that arrived while the screen was open.
    LaunchedEffect(entries) {
        val newest = newestAt(entries)
        if (newest > 0L) onSeen(newest)
    }

    BackHandler { onBack() }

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
                text = stringResource(R.string.notifications_title),
                style = MaterialTheme.typography.headlineSmall
            )
        }

        if (entries.isEmpty()) {
            EmptyState(
                title = stringResource(R.string.notifications_empty),
                icon = Icons.Filled.NotificationsNone
            )
            return@Column
        }

        // The feed arrives newest first, and groupBy keeps the order it meets the keys in, so the
        // day headings come out in the same order as the entries under them.
        entries.groupBy { dayLabel(it.at) }.forEach { (day, dayEntries) ->
            SectionHeader(title = day)
            dayEntries.forEach { entry ->
                NotificationRow(entry)
            }
        }
    }
}

@Composable
private fun NotificationRow(entry: FeedEntry) {
    PremiumCard(
        contentPadding = PaddingValues(
            horizontal = SkySpacing.md,
            vertical = SkySpacing.sm
        )
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(SkySpacing.md)
        ) {
            // A plan has no stored author, so its avatar is the generic one rather than a guess.
            MemberAvatar(
                name = entry.actorName.ifBlank { entry.subject },
                seed = (entry.actorKey.ifBlank { entry.actorName }).hashCode(),
                size = SkyBubble.AvatarSmall
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = sentence(entry),
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = timeOf(entry.at),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (entry.isUnread) {
                StatusDot(
                    color = MaterialTheme.colorScheme.tertiary,
                    label = stringResource(R.string.notifications_unread)
                )
            }
        }
    }
}

/** One sentence per kind. A photo or a voice note has no text, and saying so beats an empty colon. */
@Composable
private fun sentence(entry: FeedEntry): String = when (entry.kind) {
    NotificationKind.Chat ->
        if (entry.subject.isBlank()) {
            stringResource(R.string.notifications_media, entry.actorName)
        } else {
            stringResource(R.string.notifications_chat, entry.actorName, entry.subject)
        }
    NotificationKind.ItemAdded ->
        stringResource(R.string.notifications_item_added, entry.actorName, entry.subject)
    NotificationKind.Expense ->
        stringResource(R.string.notifications_expense, entry.actorName, entry.subject)
    NotificationKind.Plan ->
        stringResource(R.string.notifications_plan, entry.subject)
}

private fun timeOf(at: Long): String =
    SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(at))
