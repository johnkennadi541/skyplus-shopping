package com.skyplus.shopping.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What "Clear checked" is allowed to do.
 *
 * The rule is expressed here as data because the DAO needs an instrumented database to test, and
 * this project has no `androidTest` source set yet. The SQL is a direct transcription of these
 * predicates - see `ShoppingItemDao.tombstoneChecked`.
 */
class ClearCheckedScopeTest {

    /** The predicate the tombstone query applies. Kept in one place so the test and SQL agree. */
    private fun isCleared(item: ShoppingItem, listId: String): Boolean =
        item.isPurchased && item.listId == listId && !item.isDeleted

    private fun item(
        name: String,
        listId: String,
        purchased: Boolean,
        deleted: Boolean = false,
    ) = ShoppingItem(
        id = "$listId-$name",
        name = name,
        listId = listId,
        isPurchased = purchased,
        isDeleted = deleted,
    )

    @Test
    fun `only the active list is cleared`() {
        val home = item("Milk", "home", purchased = true)
        val shop = item("Soap", "shop", purchased = true)
        assertTrue(isCleared(home, "home"))
        assertFalse(isCleared(shop, "home"))
    }

    @Test
    fun `unpurchased items are never cleared`() {
        val waiting = item("Bread", "home", purchased = false)
        assertFalse(isCleared(waiting, "home"))
    }

    @Test
    fun `an already tombstoned item is not tombstoned again`() {
        val gone = item("Milk", "home", purchased = true, deleted = true)
        assertFalse(isCleared(gone, "home"))
    }

    @Test
    fun `clearing the main list leaves a named list untouched`() {
        val rows = listOf(
            item("Milk", "default", purchased = true),
            item("Milk", "list-1", purchased = true),
            item("Bread", "list-1", purchased = false),
        )
        val cleared = rows.filter { isCleared(it, "default") }
        assertEquals(1, cleared.size)
        assertEquals("default", cleared.single().listId)
    }

    @Test
    fun `clearing twice clears nothing the second time`() {
        val rows = listOf(item("Milk", "home", purchased = true, deleted = true))
        assertTrue(rows.none { isCleared(it, "home") })
    }

    @Test
    fun `a purchased row in every list is only cleared in its own`() {
        val rows = (1..3).map { item("Milk", "list-$it", purchased = true) }
        val cleared = rows.filter { isCleared(it, "list-2") }
        assertEquals(listOf("list-2"), cleared.map { it.listId })
    }
}
