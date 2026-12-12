package com.skyplus.shopping.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.HowToVote
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.skyplus.shopping.R
import com.skyplus.shopping.ui.ShoppingUiState
import com.skyplus.shopping.ui.asRupees
import com.skyplus.shopping.ui.components.PremiumCard
import com.skyplus.shopping.ui.components.SectionHeader
import com.skyplus.shopping.ui.components.bubble.BubbleAction
import com.skyplus.shopping.ui.components.bubble.MemberAvatar
import com.skyplus.shopping.ui.greetingRes
import com.skyplus.shopping.ui.partOfDayRes
import com.skyplus.shopping.ui.theme.SkyBubble
import com.skyplus.shopping.ui.theme.SkySpacing

/**
 * The first screen: who you are shopping with, and what is waiting.
 *
 * Everything on it comes from data the view model already holds. There is no new query, no new
 * table and no placeholder pretending to be content: the household, the lists, the money and the
 * polls are the same objects the other tabs read.
 *
 * It is deliberately short. A dashboard that repeats every number from every tab is a tab you
 * scroll past; this one answers "what needs me now" and hands off.
 */
@Composable
fun HomeScreen(
    state: ShoppingUiState,
    lists: List<Pair<String, String>>,
    activeListId: String,
    onAddItem: () -> Unit,
    onOpenChat: () -> Unit,
    onOpenSummary: () -> Unit,
    onOpenHousehold: () -> Unit,
    onOpenPlans: () -> Unit,
    onOpenList: () -> Unit,
    onOpenNotifications: () -> Unit = {},
    unreadCount: Int = 0,
    soonDeals: List<com.skyplus.shopping.data.Deal> = emptyList(),
    onOpenDeals: () -> Unit = {},
) {
    val myMemberKey = state.members.firstOrNull { it.displayName == state.memberName }?.memberKey
        ?: state.memberName
    val openPlans = state.plans.count { it.isOpen }
    // The list name comes from the same pairs the list screen switches on, so the two cannot
    // disagree about which list is active.
    val activeListName = lists.firstOrNull { it.first == activeListId }?.second
        ?: stringResource(R.string.list_default)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(SkySpacing.lg),
        verticalArrangement = Arrangement.spacedBy(SkySpacing.md)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(SkySpacing.xs)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text =
                            if (state.memberName.isBlank()) {
                                stringResource(partOfDayRes())
                            } else {
                                stringResource(greetingRes(), state.memberName)
                            },
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = stringResource(R.string.summary_items) + ": " + state.items.size +
                            " · " + stringResource(R.string.summary_pending) + ": " +
                            state.toBuyCount,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                // A bell with a dot rather than a count: the number changes while you read it, and
                // what matters is only whether there is anything new at all.
                Box {
                    IconButton(onClick = onOpenNotifications) {
                        Icon(
                            imageVector = Icons.Filled.NotificationsNone,
                            contentDescription = stringResource(R.string.notifications_title)
                        )
                    }
                    if (unreadCount > 0) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 8.dp, end = 8.dp)
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.tertiary)
                        )
                    }
                }
            }
        }

        // One line, only when a price is about to stop being true. Not a list of deals: a home
        // screen that repeats the deals screen is a home screen people scroll past.
        soonDeals.firstOrNull()?.let { deal ->
            PremiumCard(
                onClick = onOpenDeals,
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.onSurface
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(SkySpacing.sm)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.deals_ending_soon),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = deal.itemName + " \u00b7 " + deal.store.ifBlank {
                                stringResource(R.string.deals_store)
                            },
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    Text(
                        text = formatMinor(deal.priceMinor),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Add is the one Champagne bubble: the action a shopping app exists for should be the
            // brightest thing on its first screen.
            BubbleAction(
                icon = Icons.Filled.Add,
                label = stringResource(R.string.add_item),
                onClick = onAddItem,
                containerColor = MaterialTheme.colorScheme.tertiary,
                contentColor = MaterialTheme.colorScheme.onTertiary
            )
            BubbleAction(
                icon = Icons.AutoMirrored.Filled.Chat,
                label = stringResource(R.string.tab_chat),
                onClick = onOpenChat
            )
            BubbleAction(
                icon = Icons.Filled.BarChart,
                label = stringResource(R.string.tab_summary),
                onClick = onOpenSummary
            )
            BubbleAction(
                icon = Icons.Filled.Person,
                label = stringResource(R.string.members_title, state.members.size),
                onClick = onOpenHousehold
            )
        }

        SectionHeader(title = stringResource(R.string.members_title, state.members.size))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpenHousehold),
            horizontalArrangement = Arrangement.spacedBy(SkySpacing.md)
        ) {
            state.members.take(4).forEach { member ->
                MemberAvatar(
                    name = member.displayName,
                    seed = member.memberKey.hashCode(),
                    size = SkyBubble.Avatar,
                    isMe = member.memberKey == myMemberKey,
                    label = member.displayName
                )
            }
        }

        SectionHeader(title = stringResource(R.string.tab_list))
        PremiumCard(onClick = onOpenList) {
            Text(
                text = activeListName,
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = stringResource(R.string.summary_items) + ": " + state.items.size +
                    " · " + stringResource(R.string.budget_remaining) + " " +
                    state.remaining.asRupees(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (lists.size > 1) {
            Text(
                text = lists.size.toString() + " " + stringResource(R.string.tab_list).lowercase(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (openPlans > 0) {
            SectionHeader(title = stringResource(R.string.plans_title))
            PremiumCard(onClick = onOpenPlans) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(SkySpacing.md)
                ) {
                    androidx.compose.material3.Icon(
                        imageVector = Icons.Filled.HowToVote,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = stringResource(R.string.plans_vote_count, openPlans),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}
