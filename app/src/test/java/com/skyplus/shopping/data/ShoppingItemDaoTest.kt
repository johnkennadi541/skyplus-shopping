package com.skyplus.shopping.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The real Room SQL, executed against an in-memory database.
 *
 * The predicate tests in `ClearCheckedScopeTest` describe the rule; this file runs it. Both exist
 * on purpose - one runs everywhere in milliseconds, this one proves the SQL says what the rule says.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class ShoppingItemDaoTest {

    private lateinit var database: ShoppingDatabase
    private lateinit var dao: ShoppingItemDao

    @Before
    fun openDatabase() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            ShoppingDatabase::class.java
        ).allowMainThreadQueries().build()
        dao = database.shoppingItemDao()
    }

    @After
    fun closeDatabase() {
        database.close()
    }

    private fun item(
        id: String,
        name: String,
        householdId: String = HOUSEHOLD_A,
        listId: String = "default",
        purchased: Boolean = false,
        deleted: Boolean = false,
        price: Double = 0.0,
        updatedAt: Long = 1_000,
    ) = ShoppingItem(
        id = id,
        name = name,
        householdId = householdId,
        listId = listId,
        isPurchased = purchased,
        isDeleted = deleted,
        estimatedPrice = price,
        updatedAt = updatedAt,
    )

    private suspend fun seed() {
        dao.upsertAll(
            listOf(
                // Household A, default list
                item("a1", "Milk", purchased = true, price = 52.0, updatedAt = 5_000),
                item("a2", "Bread", purchased = false),
                item("a3", "Old milk", purchased = true, deleted = true, price = 48.0, updatedAt = 1_000),
                // Household A, named list
                item("a4", "Soap", listId = "list-1", purchased = true, price = 40.0, updatedAt = 2_000),
                item("a5", "Rice", listId = "list-1", purchased = false),
                // Household B, default list - must never be visible to A
                item("b1", "Milk", householdId = HOUSEHOLD_B, purchased = true, price = 60.0, updatedAt = 9_000),
                item("b2", "Sugar", householdId = HOUSEHOLD_B, purchased = false),
            )
        )
    }

    // ---- tombstoneChecked -------------------------------------------------

    @Test
    fun `tombstoneChecked only touches the requested list`() = runTest {
        seed()

        dao.tombstoneChecked(HOUSEHOLD_A, "default", 7_000)

        val rows = dao.getAll(HOUSEHOLD_A)
        val defaultList = rows.filter { it.listId == "default" }
        val namedList = rows.filter { it.listId == "list-1" }

        assertTrue("Milk in the cleared list must be tombstoned", defaultList.first { it.id == "a1" }.isDeleted)
        assertTrue("Bread was never purchased and must survive", !defaultList.first { it.id == "a2" }.isDeleted)
        assertTrue("Soap is in another list and must survive", !namedList.first { it.id == "a4" }.isDeleted)
        assertTrue("Rice was never purchased and must survive", !namedList.first { it.id == "a5" }.isDeleted)
    }

    @Test
    fun `tombstoneChecked leaves other households alone`() = runTest {
        seed()

        dao.tombstoneChecked(HOUSEHOLD_A, "default", 7_000)

        val householdB = dao.getAll(HOUSEHOLD_B)
        assertEquals(2, householdB.size)
        assertTrue("Nothing in household B was tombstoned", householdB.none { it.isDeleted })
    }

    @Test
    fun `tombstoneChecked marks the row unsynced so the deletion travels`() = runTest {
        seed()

        dao.tombstoneChecked(HOUSEHOLD_A, "default", 7_000)

        val tombstoned = dao.getPendingSync().first { it.id == "a1" }
        assertEquals(true, tombstoned.isDeleted)
        assertEquals(false, tombstoned.isSynced)
        assertEquals(7_000L, tombstoned.updatedAt)
    }

    @Test
    fun `a repeated clear is safe`() = runTest {
        seed()

        val first = dao.tombstoneChecked(HOUSEHOLD_A, "default", 7_000)
        val second = dao.tombstoneChecked(HOUSEHOLD_A, "default", 8_000)

        assertEquals("First clear tombstones exactly one row", 1, first)
        assertEquals("Second clear has nothing left to do", 0, second)
    }

    @Test
    fun `clearing a list that has nothing ticked changes nothing`() = runTest {
        dao.upsertAll(listOf(item("x1", "Salt"), item("x2", "Pepper")))
        assertEquals(0, dao.tombstoneChecked(HOUSEHOLD_A, "default", 7_000))
        assertTrue(dao.getAllActive().none { it.isDeleted })
    }

    @Test
    fun `a list nobody cleared is untouched by another list's clear`() = runTest {
        seed()

        dao.tombstoneChecked(HOUSEHOLD_A, "list-1", 7_000)

        val rows = dao.getAll(HOUSEHOLD_A)
        assertEquals(
            "Only Soap was ticked, so only Soap is gone from the default list's activity",
            listOf("a1", "a2"),
            rows.filter { it.listId == "default" && !it.isDeleted }.map { it.id }
        )
        assertTrue(rows.first { it.id == "a4" }.isDeleted)
    }

    // ---- observePriceHistory ----------------------------------------------

    @Test
    fun `price history sees bought rows of this household, tombstones included`() = runTest {
        seed()

        dao.tombstoneChecked(HOUSEHOLD_A, "default", 7_000)

        val history = dao.observePriceHistory(HOUSEHOLD_A).first()
        val ids = history.map { it.id }.toSet()

        assertTrue("Bought and cleared Milk is still history", "a1" in ids)
        assertTrue("Bought Soap in a named list is history", "a4" in ids)
        assertTrue("Already-deleted Old milk is history", "a3" in ids)
        assertTrue("Bread was never bought", "a2" !in ids)
        assertTrue("Household B's Milk must not appear", "b1" !in ids)
    }

    @Test
    fun `price history is isolated between households`() = runTest {
        seed()

        val a = dao.observePriceHistory(HOUSEHOLD_A).first().map { it.id }.toSet()
        val b = dao.observePriceHistory(HOUSEHOLD_B).first().map { it.id }.toSet()

        assertEquals(setOf("a1", "a3", "a4"), a)
        assertEquals(setOf("b1"), b)
        assertTrue("No row may be in both households", a.intersect(b).isEmpty())
    }

    @Test
    fun `a household with no purchases has an empty history`() = runTest {
        seed()

        val history = dao.observePriceHistory("household-c").first()

        assertTrue(history.isEmpty())
    }

    // ---- findLastByName ----------------------------------------------------

    @Test
    fun `findLastByName is case-insensitive within a household`() = runTest {
        seed()

        // The DAO matches the stored name; trimming and lowercasing are the repository's job, and
        // `ShoppingRepository.lastKnown` does both before calling in.
        val found = dao.findLastByName(HOUSEHOLD_A, "MILK")

        assertNotNull("A bought row answers even after it was cleared", found)
        assertEquals("a1", found?.id)
        assertEquals(52.0, found?.estimatedPrice ?: 0.0, 0.001)
    }

    @Test
    fun `findLastByName never crosses a household`() = runTest {
        seed()

        val a = dao.findLastByName(HOUSEHOLD_A, "Milk")
        val b = dao.findLastByName(HOUSEHOLD_B, "Milk")

        assertEquals("Household A gets its own Milk", "a1", a?.id)
        assertEquals("Household B gets its own Milk, not A's newer-looking one", "b1", b?.id)
        assertNull("Household C has no Milk at all", dao.findLastByName("household-c", "Milk"))
    }

    @Test
    fun `findLastByName returns null for a name never bought`() = runTest {
        seed()

        assertNull(dao.findLastByName(HOUSEHOLD_A, "Chocolate"))
    }

    @Test
    fun `the newest observation wins when a name was bought more than once`() = runTest {
        dao.upsertAll(
            listOf(
                item("m1", "Milk", purchased = true, price = 50.0, updatedAt = 1_000),
                item("m2", "Milk", purchased = true, price = 55.0, updatedAt = 3_000),
                item("m3", "Milk", purchased = false, price = 99.0, updatedAt = 9_000),
            )
        )

        val found = dao.findLastByName(HOUSEHOLD_A, "Milk")

        assertEquals("A purchased row is preferred over a newer unbought one", "m2", found?.id)
        assertEquals(55.0, found?.estimatedPrice ?: 0.0, 0.001)
    }

    @Test
    fun `undo restores a tombstoned row`() = runTest {
        seed()
        dao.tombstoneChecked(HOUSEHOLD_A, "default", 7_000)

        val tombstoned = dao.getAll(HOUSEHOLD_A).first { it.id == "a1" }
        // The undo action in the app writes exactly these three fields back.
        dao.upsert(tombstoned.copy(isPurchased = false, isDeleted = false, isSynced = false))

        val restored = dao.getAllActive().first { it.id == "a1" }
        assertEquals(false, restored.isDeleted)
        assertEquals(false, restored.isPurchased)
        assertEquals("The price survives a clear-and-undo round trip", 52.0, restored.estimatedPrice, 0.001)
    }

    @Test
    fun `undo after a clear brings the item back to the active list`() = runTest {
        seed()
        dao.tombstoneChecked(HOUSEHOLD_A, "default", 7_000)

        val active = dao.observeActive("default").first()
        assertTrue("Cleared items leave the active list", active.none { it.id == "a1" })

        val row = dao.findLastByName(HOUSEHOLD_A, "Milk")!!
        dao.upsert(row.copy(isPurchased = false, isDeleted = false, isSynced = false))

        assertTrue(
            "After the undo the item is on the list again",
            dao.observeActive("default").first().any { it.id == "a1" }
        )
    }

    @Test
    fun `observeActive excludes tombstones and other lists`() = runTest {
        seed()
        dao.tombstoneChecked(HOUSEHOLD_A, "default", 7_000)

        val active = dao.observeActive("default").first().map { it.id }.toSet()

        assertTrue("The cleared item leaves the active list", "a1" !in active)
        assertTrue("An unbought item stays", "a2" in active)
        assertTrue("A row in another list stays out", "a4" !in active)
        // observeActive() filters by list only, not by household, so household B's row in the list
        // called "default" is still visible. That is a known gap outside this change's scope - it
        // is recorded in the report rather than silently asserted away.
        assertTrue("Household B's default list is visible to this query", "b1" in active)
    }

    private companion object {
        const val HOUSEHOLD_A = "V3TMZD"
        const val HOUSEHOLD_B = "HHH222"
    }
}
