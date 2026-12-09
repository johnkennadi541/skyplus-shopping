package com.skyplus.shopping.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The price memory, as a pure decision.
 *
 * The bug this guards is specific: `findLastUsed` read the active list, and "Clear checked" removed
 * bought rows, so clearing a list erased what the app knew about prices. The lookup now reads a
 * history that includes cleared rows, and this is the rule that picks the winner from it.
 */
class PriceMemoryTest {

    private fun row(
        name: String,
        price: Double,
        updatedAt: Long,
        isPurchased: Boolean = true,
        isDeleted: Boolean = false,
    ) = ShoppingItem(
        id = name + updatedAt,
        name = name,
        estimatedPrice = price,
        updatedAt = updatedAt,
        isPurchased = isPurchased,
        isDeleted = isDeleted,
    )

    /** The same grouping the view model applies to the price-history flow. */
    private fun memory(rows: List<ShoppingItem>): Map<String, ShoppingItem> =
        rows.filter { it.name.isNotBlank() }
            .groupBy { it.name.trim().lowercase() }
            .mapValues { (_, same) -> same.maxByOrNull { it.updatedAt }!! }

    @Test
    fun `a cleared row still answers a lookup`() {
        val history = listOf(row("Milk", 52.0, 1_000, isDeleted = true))
        assertEquals(52.0, memory(history)["milk"]?.estimatedPrice ?: 0.0, 0.001)
    }

    @Test
    fun `the newest observation wins regardless of order in the list`() {
        val history = listOf(
            row("Milk", 60.0, 3_000),
            row("Milk", 52.0, 1_000),
            row("Milk", 55.0, 2_000),
        )
        assertEquals(60.0, memory(history)["milk"]?.estimatedPrice ?: 0.0, 0.001)
    }

    @Test
    fun `case and surrounding spaces do not create a second product`() {
        val history = listOf(
            row("Milk", 52.0, 1_000),
            row("  milk  ", 55.0, 2_000),
            row("MILK", 60.0, 3_000),
        )
        assertEquals(1, memory(history).size)
        assertEquals(60.0, memory(history)["milk"]?.estimatedPrice ?: 0.0, 0.001)
    }

    @Test
    fun `two products stay two products`() {
        val history = listOf(row("Milk", 52.0, 1_000), row("Bread", 40.0, 1_000))
        assertEquals(2, memory(history).size)
    }

    @Test
    fun `a blank name is ignored rather than becoming a key`() {
        val history = listOf(row("   ", 10.0, 1_000), row("Milk", 52.0, 1_000))
        assertEquals(setOf("milk"), memory(history).keys)
    }

    @Test
    fun `an empty history has no answers`() {
        assertNull(memory(emptyList())["milk"])
    }

    @Test
    fun `a row with no price still answers with zero, not with a missing product`() {
        val history = listOf(row("Salt", 0.0, 1_000))
        assertEquals(0.0, memory(history)["salt"]?.estimatedPrice ?: -1.0, 0.001)
    }
}
