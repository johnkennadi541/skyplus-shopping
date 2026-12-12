package com.skyplus.shopping.ui

import com.skyplus.shopping.data.Deal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The rule that decides what the home screen is allowed to interrupt someone with.
 *
 * Nine lines of logic and six tests, because a nudge that fires on the wrong deal is the kind of
 * thing people switch off permanently.
 */
class DealHighlightsTest {

    private fun deal(
        id: String,
        expiresAt: Long,
        deleted: Boolean = false,
        price: Long = 2800
    ) = Deal(
        id = id,
        householdId = "h1",
        itemName = "Onions",
        priceMinor = price,
        store = "Big Basket",
        addedBy = "John",
        expiresAt = expiresAt,
        isDeleted = deleted
    )

    private val now = 1_000_000L
    private val hour = 60L * 60L * 1000L

    @Test
    fun `a deal expiring inside the window is surfaced`() {
        val result = DealHighlights.soonExpiring(
            listOf(deal("a", expiresAt = now + 2 * hour)),
            now
        )

        assertEquals(listOf("a"), result.map { it.id })
    }

    @Test
    fun `a deal expiring beyond the window is not`() {
        val result = DealHighlights.soonExpiring(
            listOf(deal("a", expiresAt = now + DealHighlights.DEFAULT_WINDOW_MILLIS + hour)),
            now
        )

        assertTrue(result.isEmpty())
    }

    @Test
    fun `a deal with no expiry is never a highlight`() {
        // Nothing is about to change, so there is nothing to warn about.
        val result = DealHighlights.soonExpiring(listOf(deal("a", expiresAt = 0L)), now)

        assertTrue(result.isEmpty())
    }

    @Test
    fun `an already expired deal is not a highlight`() {
        val result = DealHighlights.soonExpiring(listOf(deal("a", expiresAt = now - hour)), now)

        assertTrue(result.isEmpty())
    }

    @Test
    fun `a deleted deal is not a highlight`() {
        val result = DealHighlights.soonExpiring(
            listOf(deal("a", expiresAt = now + hour, deleted = true)),
            now
        )

        assertTrue(result.isEmpty())
    }

    @Test
    fun `the soonest expiry wins and the limit is respected`() {
        val result = DealHighlights.soonExpiring(
            listOf(
                deal("later", expiresAt = now + 20 * hour),
                deal("soonest", expiresAt = now + hour),
                deal("middle", expiresAt = now + 5 * hour)
            ),
            now,
            limit = 1
        )

        assertEquals(listOf("soonest"), result.map { it.id })
    }
}
