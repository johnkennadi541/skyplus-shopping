package com.skyplus.shopping.ui

import com.skyplus.shopping.data.ChatMessage
import com.skyplus.shopping.data.Expense
import com.skyplus.shopping.data.HouseholdMember
import com.skyplus.shopping.data.Plan
import com.skyplus.shopping.data.ShoppingItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The first tests in this project that cover anything above the data layer.
 *
 * They are plain JVM tests on purpose: the feed is a pure function, so what it does can be proven
 * without a device, an emulator or a screenshot.
 */
class NotificationFeedTest {

    private fun member(key: String, name: String) = HouseholdMember(
        householdId = "h1",
        memberKey = key,
        displayName = name
    )

    private fun message(id: String, from: String, text: String, at: Long) = ChatMessage(
        id = id,
        householdId = "h1",
        senderName = from,
        text = text,
        createdAt = at
    )

    private fun item(id: String, name: String, addedBy: String, at: Long, deleted: Boolean = false) =
        ShoppingItem(
            id = id,
            name = name,
            addedBy = addedBy,
            createdAt = at,
            isDeleted = deleted
        )

    private fun expense(id: String, description: String, paidBy: String, at: Long, minor: Long) =
        Expense(
            id = id,
            householdId = "h1",
            description = description,
            amountMinor = minor,
            paidBy = paidBy,
            spentAt = at
        )

    private fun plan(id: String, title: String, at: Long) = Plan(
        id = id,
        householdId = "h1",
        title = title,
        createdAt = at
    )

    private val members = listOf(member("key-john", "John"), member("key-meena", "Meena"))

    @Test
    fun `your own actions are left out`() {
        val feed = buildNotificationFeed(
            messages = listOf(
                message("m1", "Meena", "Got the milk", 1_000),
                message("m2", "John", "Thanks", 1_100)
            ),
            items = listOf(
                item("i1", "Onions", "Meena", 1_200),
                item("i2", "Atta", "John", 1_300)
            ),
            members = members,
            myMemberKey = "key-john",
            myDisplayName = "John"
        )

        assertEquals(listOf("item:i1", "chat:m1"), feed.map { it.id })
    }

    @Test
    fun `expenses are matched by key, not by name`() {
        val feed = buildNotificationFeed(
            expenses = listOf(
                expense("e1", "Gas refill", "key-meena", 2_000, 120_000),
                expense("e2", "Groceries", "key-john", 2_100, 186_000)
            ),
            members = members,
            myMemberKey = "key-john",
            myDisplayName = "John"
        )

        assertEquals(1, feed.size)
        assertEquals("Gas refill", feed[0].subject)
        assertEquals("Meena", feed[0].actorName)
        assertEquals(120_000L, feed[0].amountMinor)
    }

    @Test
    fun `everything is merged newest first`() {
        val feed = buildNotificationFeed(
            messages = listOf(message("m1", "Meena", "hi", 100)),
            items = listOf(item("i1", "Onions", "Meena", 300)),
            expenses = listOf(expense("e1", "Gas", "key-meena", 200, 1000)),
            plans = listOf(plan("p1", "Sunday shopping", 400)),
            members = members,
            myMemberKey = "key-john",
            myDisplayName = "John"
        )

        assertEquals(listOf("plan:p1", "item:i1", "expense:e1", "chat:m1"), feed.map { it.id })
    }

    @Test
    fun `unread is strictly newer than the last visit`() {
        val feed = buildNotificationFeed(
            messages = listOf(
                message("m1", "Meena", "old", 100),
                message("m2", "Meena", "exactly at the visit", 200),
                message("m3", "Meena", "new", 201)
            ),
            members = members,
            myMemberKey = "key-john",
            myDisplayName = "John",
            lastSeenAt = 200
        )

        assertFalse(feed.first { it.id == "chat:m1" }.isUnread)
        assertFalse(feed.first { it.id == "chat:m2" }.isUnread)
        assertTrue(feed.first { it.id == "chat:m3" }.isUnread)
    }

    @Test
    fun `deleted items and status messages are left out`() {
        val feed = buildNotificationFeed(
            messages = listOf(
                ChatMessage(
                    id = "m1",
                    householdId = "h1",
                    senderName = "Meena",
                    text = "In stock",
                    isStatus = true,
                    createdAt = 100
                )
            ),
            items = listOf(item("i1", "Onions", "Meena", 200, deleted = true)),
            members = members,
            myMemberKey = "key-john",
            myDisplayName = "John"
        )

        assertTrue(feed.isEmpty())
    }

    @Test
    fun `a plan has no author, and the feed does not invent one`() {
        val feed = buildNotificationFeed(
            plans = listOf(plan("p1", "Sunday shopping", 500)),
            members = members,
            myMemberKey = "key-john",
            myDisplayName = "John"
        )

        assertEquals(1, feed.size)
        assertEquals("", feed[0].actorName)
        assertEquals("Sunday shopping", feed[0].subject)
    }

    @Test
    fun `the list is capped`() {
        val messages = (1..30).map { message("m$it", "Meena", "msg $it", it.toLong()) }
        val feed = buildNotificationFeed(
            messages = messages,
            members = members,
            myMemberKey = "key-john",
            myDisplayName = "John",
            limit = 10
        )

        assertEquals(10, feed.size)
        // Newest first, so the cap keeps the most recent ten and drops the oldest.
        assertEquals("chat:m30", feed.first().id)
        assertEquals("chat:m21", feed.last().id)
    }

    @Test
    fun `the newest timestamp is what the screen stamps as seen`() {
        val feed = buildNotificationFeed(
            messages = listOf(message("m1", "Meena", "a", 100), message("m2", "Meena", "b", 900)),
            members = members,
            myMemberKey = "key-john",
            myDisplayName = "John"
        )

        assertEquals(900L, newestAt(feed))
        assertEquals(0L, newestAt(emptyList()))
    }

    @Test
    fun `an unknown sender still produces a line`() {
        // A message from someone who has since left the household must not crash the feed or
        // silently vanish: the name is what the row said, and that is what the line shows.
        val feed = buildNotificationFeed(
            messages = listOf(message("m1", "Arjun", "hello", 100)),
            members = members,
            myMemberKey = "key-john",
            myDisplayName = "John"
        )

        assertEquals(1, feed.size)
        assertEquals("Arjun", feed[0].actorName)
        assertEquals("", feed[0].actorKey)
    }
}
