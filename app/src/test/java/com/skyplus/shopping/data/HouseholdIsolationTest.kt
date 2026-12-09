package com.skyplus.shopping.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Household isolation, against the real Room SQL.
 *
 * Both households use the list called "default", because that is the case the app actually has:
 * every household's first list has the same id, so only the household id separates them.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class HouseholdIsolationTest {

    private lateinit var database: ShoppingDatabase
    private lateinit var dao: ShoppingItemDao
    private lateinit var repository: ShoppingRepository

    /** The household the repository believes it is writing for. Mutable so a switch can be tested. */
    private var activeHousehold: String = HOUSEHOLD_A

    @Before
    fun openDatabase() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            ShoppingDatabase::class.java
        ).allowMainThreadQueries().build()
        dao = database.shoppingItemDao()
        repository = ShoppingRepository(dao) { activeHousehold }
    }

    @After
    fun closeDatabase() {
        database.close()
    }

    private fun item(
        id: String,
        name: String,
        householdId: String,
        listId: String = "default",
        purchased: Boolean = false,
        deleted: Boolean = false,
    ) = ShoppingItem(
        id = id,
        name = name,
        householdId = householdId,
        listId = listId,
        isPurchased = purchased,
        isDeleted = deleted,
        isSynced = false,
    )

    private suspend fun seed() {
        dao.upsertAll(
            listOf(
                item("a1", "Milk", HOUSEHOLD_A),
                item("a2", "Bread", HOUSEHOLD_A, purchased = true),
                item("a3", "Soap", HOUSEHOLD_A, listId = "list-1"),
                item("b1", "Rice", HOUSEHOLD_B),
                item("b2", "Sugar", HOUSEHOLD_B, purchased = true),
                item("b3", "Tea", HOUSEHOLD_B, deleted = true),
            )
        )
    }

    // ---- 1. the DAO query ------------------------------------------------

    @Test
    fun `the same listId in two households shows each its own rows`() = runTest {
        seed()

        val a = dao.observeActive(HOUSEHOLD_A, "default").first().map { it.id }
        val b = dao.observeActive(HOUSEHOLD_B, "default").first().map { it.id }

        assertEquals(setOf("a1", "a2"), a.toSet())
        assertEquals(setOf("b1", "b2"), b.toSet())
        assertTrue("No row may appear in both", a.toSet().intersect(b.toSet()).isEmpty())
    }

    @Test
    fun `the active query excludes tombstones and other lists`() = runTest {
        seed()

        val a = dao.observeActive(HOUSEHOLD_A, "default").first().map { it.id }.toSet()
        val b = dao.observeActive(HOUSEHOLD_B, "default").first().map { it.id }.toSet()

        assertTrue("Soap is in another list", "a3" !in a)
        assertTrue("Tea is a tombstone", "b3" !in b)
    }

    @Test
    fun `a blank household returns nothing`() = runTest {
        seed()

        assertTrue(dao.observeActive("", "default").first().isEmpty())
        assertTrue(repository.observeItems("", "default").first().isEmpty())
    }

    @Test
    fun `an unknown household returns nothing`() = runTest {
        seed()

        assertTrue(repository.observeItems("household-c", "default").first().isEmpty())
    }

    // ---- 2. switching household -------------------------------------------

    @Test
    fun `switching household changes the rows and keeps no stale ones`() = runTest {
        seed()

        val forA = repository.observeItems(HOUSEHOLD_A, "default").first().map { it.id }.toSet()
        activeHousehold = HOUSEHOLD_B
        val forB = repository.observeItems(HOUSEHOLD_B, "default").first().map { it.id }.toSet()

        assertEquals(setOf("a1", "a2"), forA)
        assertEquals(setOf("b1", "b2"), forB)
        assertTrue("Nothing from A survives the switch", forA.intersect(forB).isEmpty())
    }

    // ---- 3. writes are refused across households --------------------------

    @Test
    fun `updating another household's item is refused`() = runTest {
        seed()

        val theirs = dao.getAll(HOUSEHOLD_B).first { it.id == "b1" }
        val accepted = repository.update(theirs.copy(name = "Rice 5kg"))

        assertFalse(accepted)
        assertEquals("Rice", dao.getAll(HOUSEHOLD_B).first { it.id == "b1" }.name)
    }

    @Test
    fun `deleting another household's item is refused`() = runTest {
        seed()

        val theirs = dao.getAll(HOUSEHOLD_B).first { it.id == "b1" }
        val accepted = repository.delete(theirs)

        assertFalse(accepted)
        assertFalse(dao.getAll(HOUSEHOLD_B).first { it.id == "b1" }.isDeleted)
    }

    @Test
    fun `toggling another household's item is refused`() = runTest {
        seed()

        val theirs = dao.getAll(HOUSEHOLD_B).first { it.id == "b1" }
        val accepted = repository.update(theirs.copy(isPurchased = true, checkedBy = "John"))

        assertFalse(accepted)
        assertFalse(dao.getAll(HOUSEHOLD_B).first { it.id == "b1" }.isPurchased)
    }

    @Test
    fun `adding a row for another household is refused`() = runTest {
        val accepted = repository.add(item("x1", "Ghee", HOUSEHOLD_B))

        assertFalse(accepted)
        assertTrue(dao.getAll(HOUSEHOLD_B).isEmpty())
    }

    @Test
    fun `a row with no household is refused`() = runTest {
        assertFalse(repository.add(item("x1", "Ghee", "")))
        assertFalse(repository.update(item("x2", "Ghee", "")))
        assertFalse(repository.delete(item("x3", "Ghee", "")))
    }

    @Test
    fun `writes to the active household still work`() = runTest {
        seed()

        val mine = dao.getAll(HOUSEHOLD_A).first { it.id == "a1" }
        assertTrue(repository.update(mine.copy(isPurchased = true)))
        assertTrue(dao.getAll(HOUSEHOLD_A).first { it.id == "a1" }.isPurchased)

        assertTrue(repository.add(item("a9", "Curd", HOUSEHOLD_A)))
        assertTrue(dao.getAll(HOUSEHOLD_A).any { it.id == "a9" })
    }

    @Test
    fun `a refused write leaves the row unsynced and untouched`() = runTest {
        seed()

        val theirs = dao.getAll(HOUSEHOLD_B).first { it.id == "b1" }
        val before = theirs.updatedAt
        repository.update(theirs.copy(name = "changed"))

        val after = dao.getAll(HOUSEHOLD_B).first { it.id == "b1" }
        assertEquals("Rice", after.name)
        assertEquals("The timestamp must not move on a refused write", before, after.updatedAt)
    }

    // ---- 4. clear and undo stay inside one household ----------------------

    @Test
    fun `clear checked only affects the selected household`() = runTest {
        seed()

        repository.clearChecked(HOUSEHOLD_A, "default")

        val a = dao.getAll(HOUSEHOLD_A)
        val b = dao.getAll(HOUSEHOLD_B)

        assertTrue("Bread was ticked in A", a.first { it.id == "a2" }.isDeleted)
        assertFalse("Milk was never ticked", a.first { it.id == "a1" }.isDeleted)
        assertFalse("Sugar is ticked but belongs to B", b.first { it.id == "b2" }.isDeleted)
    }

    @Test
    fun `clearing with a blank household changes nothing`() = runTest {
        seed()

        assertEquals(0, repository.clearChecked("", "default"))
        assertTrue(dao.getAll(HOUSEHOLD_A).none { it.isDeleted })
    }

    @Test
    fun `undo restores only the active household's rows`() = runTest {
        seed()
        repository.clearChecked(HOUSEHOLD_A, "default")

        val cleared = dao.getAll(HOUSEHOLD_A).filter { it.isDeleted }
        val theirs = dao.getAll(HOUSEHOLD_B).first { it.id == "b2" }.copy(isDeleted = true)
        dao.upsert(theirs)

        // What the ViewModel does: filter the undo list by the active household, then update.
        cleared.filter { it.householdId == HOUSEHOLD_A }.forEach {
            repository.update(it.copy(isDeleted = false))
        }

        assertFalse(dao.getAll(HOUSEHOLD_A).first { it.id == "a2" }.isDeleted)
        assertTrue("B's row is not ours to restore", dao.getAll(HOUSEHOLD_B).first { it.id == "b2" }.isDeleted)
    }

    // ---- 5. pending sync ------------------------------------------------

    @Test
    fun `pending sync contains only this household's rows`() = runTest {
        seed()

        val a = dao.getPendingSync(HOUSEHOLD_A).map { it.id }.toSet()
        val b = dao.getPendingSync(HOUSEHOLD_B).map { it.id }.toSet()

        assertEquals(setOf("a1", "a2", "a3"), a)
        assertEquals(setOf("b1", "b2", "b3"), b)
        assertTrue(a.intersect(b).isEmpty())
    }

    @Test
    fun `a blank household has nothing pending`() = runTest {
        seed()

        assertTrue(dao.getPendingSync("").isEmpty())
        assertEquals(0, repository.pendingSyncCount(""))
    }

    @Test
    fun `pending count is per household`() = runTest {
        seed()

        assertEquals(3, repository.pendingSyncCount(HOUSEHOLD_A))
        assertEquals(3, repository.pendingSyncCount(HOUSEHOLD_B))

        repository.clearChecked(HOUSEHOLD_A, "default")

        assertEquals("The tombstone is still pending for A", 3, repository.pendingSyncCount(HOUSEHOLD_A))
        assertEquals("B is untouched", 3, repository.pendingSyncCount(HOUSEHOLD_B))
    }

    @Test
    fun `marking A's rows synced leaves B pending`() = runTest {
        seed()

        dao.getPendingSync(HOUSEHOLD_A).forEach { dao.markSynced(it.id) }

        assertTrue("A is done", dao.getPendingSync(HOUSEHOLD_A).isEmpty())
        assertEquals("B was never pushed", 3, dao.getPendingSync(HOUSEHOLD_B).size)
    }

    private companion object {
        const val HOUSEHOLD_A = "V3TMZD"
        const val HOUSEHOLD_B = "HHH222"
    }
}
