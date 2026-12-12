package com.skyplus.shopping.ui

import com.skyplus.shopping.data.ChatMessage
import com.skyplus.shopping.data.Expense
import com.skyplus.shopping.data.HouseholdMember
import com.skyplus.shopping.data.Plan
import com.skyplus.shopping.data.ShoppingItem

/**
 * What the notifications screen shows.
 *
 * This file is deliberately plain Kotlin: no Compose, no Android, no database. It takes the lists
 * the view model already holds and returns one merged, sorted feed. That is what makes it testable
 * on the JVM, and the tests next to it are the first in this project to cover anything above the
 * data layer.
 *
 * The design decision behind it: nothing is stored twice. A notification is not a record the app
 * writes; it is a way of reading the four records it already has. The only new state in the whole
 * feature is one timestamp — when the screen was last opened — which lives in the settings store.
 */

/** The four things worth telling someone about. */
enum class NotificationKind { Chat, ItemAdded, Expense, Plan }

/**
 * One line of the feed.
 *
 * [actorName] is empty when the app genuinely does not know who did it: a plan stores its title and
 * its time but not its author, and inventing an author would be worse than leaving the line blank.
 */
data class FeedEntry(
    val id: String,
    val kind: NotificationKind,
    val actorName: String,
    val actorKey: String,
    val subject: String,
    val amountMinor: Long? = null,
    val at: Long,
    val isUnread: Boolean
)

/**
 * Builds the feed, newest first.
 *
 * Rules, all of which have a test:
 * - your own actions are left out; nobody needs to be told what they did themselves
 * - deleted items are left out; a line about something that no longer exists is noise
 * - chat status messages are left out; they are system lines, not messages
 * - an entry is unread only when it is strictly newer than [lastSeenAt], so opening the screen
 *   marks everything read rather than leaving the newest line lit forever
 * - the list is capped at [limit], because a feed nobody can reach the end of is a feed nobody reads
 */
fun buildNotificationFeed(
    messages: List<ChatMessage> = emptyList(),
    items: List<ShoppingItem> = emptyList(),
    expenses: List<Expense> = emptyList(),
    plans: List<Plan> = emptyList(),
    members: List<HouseholdMember> = emptyList(),
    myMemberKey: String = "",
    myDisplayName: String = "",
    lastSeenAt: Long = 0L,
    limit: Int = 60
): List<FeedEntry> {
    val nameByKey = members.associate { it.memberKey to it.displayName }
    val keyByName = members.associate { it.displayName to it.memberKey }

    fun unread(at: Long) = at > lastSeenAt

    val chatEntries = messages
        .asSequence()
        .filter { !it.isStatus }
        .filter { it.senderName.isNotBlank() && it.senderName != myDisplayName }
        .map { message ->
            FeedEntry(
                id = "chat:" + message.id,
                kind = NotificationKind.Chat,
                actorName = message.senderName,
                actorKey = keyByName[message.senderName].orEmpty(),
                // A photo or a voice note has no text; saying "sent a message" is more honest than
                // an empty line, and the screen decides how to word that.
                subject = message.text,
                at = message.createdAt,
                isUnread = unread(message.createdAt)
            )
        }

    val itemEntries = items
        .asSequence()
        .filter { !it.isDeleted }
        .filter { it.addedBy.isNotBlank() && it.addedBy != myDisplayName }
        .map { item ->
            FeedEntry(
                id = "item:" + item.id,
                kind = NotificationKind.ItemAdded,
                actorName = item.addedBy,
                actorKey = keyByName[item.addedBy].orEmpty(),
                subject = item.name,
                at = item.createdAt,
                isUnread = unread(item.createdAt)
            )
        }

    val expenseEntries = expenses
        .asSequence()
        .filter { it.paidBy.isNotBlank() && it.paidBy != myMemberKey }
        .map { expense ->
            FeedEntry(
                id = "expense:" + expense.id,
                kind = NotificationKind.Expense,
                actorName = nameByKey[expense.paidBy] ?: expense.paidBy,
                actorKey = expense.paidBy,
                subject = expense.description,
                amountMinor = expense.amountMinor,
                at = expense.spentAt,
                isUnread = unread(expense.spentAt)
            )
        }

    // A plan carries no author, so this line names the plan and not the person.
    val planEntries = plans
        .asSequence()
        .map { plan ->
            FeedEntry(
                id = "plan:" + plan.id,
                kind = NotificationKind.Plan,
                actorName = "",
                actorKey = "",
                subject = plan.title,
                at = plan.createdAt,
                isUnread = unread(plan.createdAt)
            )
        }

    return (chatEntries + itemEntries + expenseEntries + planEntries)
        .sortedWith(compareByDescending<FeedEntry> { it.at }.thenByDescending { it.id })
        .take(limit.coerceAtLeast(0))
        .toList()
}

/**
 * The newest moment in the feed, or zero.
 *
 * The screen uses it to mark everything seen: stamping "now" would also mark read anything that
 * arrived while the screen was open, which is a small lie the user cannot undo.
 */
fun newestAt(entries: List<FeedEntry>): Long = entries.maxOfOrNull { it.at } ?: 0L
