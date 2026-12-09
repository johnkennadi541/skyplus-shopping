package com.skyplus.shopping.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Chat and staple pending work, against the real Room SQL.
 *
 * The items path was scoped in the previous change; this proves the other two are too, and that a
 * sync for one household cannot carry - or mark synced - another household's rows.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class ChatStapleIsolationTest {

    private lateinit var database: ShoppingDatabase
    private lateinit var chatDao: ChatMessageDao
    private lateinit var stapleDao: StapleItemDao

    @Before
    fun openDatabase() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            ShoppingDatabase::class.java
        ).allowMainThreadQueries().build()
        chatDao = database.chatMessageDao()
        stapleDao = database.stapleItemDao()
    }

    @After
    fun closeDatabase() {
        database.close()
    }

    private fun message(id: String, householdId: String, text: String, synced: Boolean = false) =
        ChatMessage(
            id = id,
            householdId = householdId,
            senderName = "John",
            text = text,
            isSynced = synced,
        )

    private fun staple(id: String, householdId: String, name: String, synced: Boolean = false) =
        StapleItem(
            id = id,
            householdId = householdId,
            name = name,
            isSynced = synced,
        )

    private suspend fun seed() {
        chatDao.upsertAll(
            listOf(
                message("a1", HOUSEHOLD_A, "A one"),
                message("a2", HOUSEHOLD_A, "A two"),
                message("a3", HOUSEHOLD_A, "A already sent", synced = true),
                message("b1", HOUSEHOLD_B, "B one"),
                message("b2", HOUSEHOLD_B, "B two"),
            )
        )
        stapleDao.upsert(staple("s1", HOUSEHOLD_A, "Rice"))
        stapleDao.upsert(staple("s2", HOUSEHOLD_A, "Dal"))
        stapleDao.upsert(staple("s3", HOUSEHOLD_A, "Already sent", synced = true))
        stapleDao.upsert(staple("s4", HOUSEHOLD_B, "Sugar"))
        stapleDao.upsert(staple("s5", HOUSEHOLD_B, "Tea"))
    }

    // ---- chat ------------------------------------------------------------

    @Test
    fun `pending chat for A is only A's`() = runTest {
        seed()

        val a = chatDao.getPending(HOUSEHOLD_A).map { it.id }.toSet()
        val b = chatDao.getPending(HOUSEHOLD_B).map { it.id }.toSet()

        assertEquals(setOf("a1", "a2"), a)
        assertEquals(setOf("b1", "b2"), b)
        assertTrue(a.intersect(b).isEmpty())
    }

    @Test
    fun `already synced messages are never pending`() = runTest {
        seed()

        assertTrue("a3" !in chatDao.getPending(HOUSEHOLD_A).map { it.id })
        assertTrue("s3" !in stapleDao.getPending(HOUSEHOLD_A).map { it.id })
    }

    @Test
    fun `marking A's messages synced leaves B pending`() = runTest {
        seed()

        chatDao.getPending(HOUSEHOLD_A).forEach { chatDao.markSynced(it.id) }

        assertTrue("A has nothing left", chatDao.getPending(HOUSEHOLD_A).isEmpty())
        assertEquals("B was never pushed", 2, chatDao.getPending(HOUSEHOLD_B).size)
        assertTrue("B's rows must still be unsynced", chatDao.getPending(HOUSEHOLD_B).none { it.isSynced })
    }

    @Test
    fun `a blank household has no pending chat`() = runTest {
        seed()

        assertTrue(chatDao.getPending("").isEmpty())
    }

    @Test
    fun `chat pending count is household scoped`() = runTest {
        seed()

        assertEquals(2, chatDao.observePendingCount(HOUSEHOLD_A).first())
        assertEquals(2, chatDao.observePendingCount(HOUSEHOLD_B).first())
        assertEquals(0, chatDao.observePendingCount("").first())
        assertEquals(0, chatDao.observePendingCount("household-c").first())
    }

    @Test
    fun `marking one message synced moves the count by one`() = runTest {
        seed()

        chatDao.markSynced("a1")

        assertEquals(1, chatDao.observePendingCount(HOUSEHOLD_A).first())
        assertEquals("B is untouched", 2, chatDao.observePendingCount(HOUSEHOLD_B).first())
    }

    // ---- staples ---------------------------------------------------------

    @Test
    fun `pending staples for A is only A's`() = runTest {
        seed()

        val a = stapleDao.getPending(HOUSEHOLD_A).map { it.id }.toSet()
        val b = stapleDao.getPending(HOUSEHOLD_B).map { it.id }.toSet()

        assertEquals(setOf("s1", "s2"), a)
        assertEquals(setOf("s4", "s5"), b)
        assertTrue(a.intersect(b).isEmpty())
    }

    @Test
    fun `marking A's staples synced leaves B pending`() = runTest {
        seed()

        stapleDao.getPending(HOUSEHOLD_A).forEach { stapleDao.markSynced(it.id) }

        assertTrue(stapleDao.getPending(HOUSEHOLD_A).isEmpty())
        assertEquals(2, stapleDao.getPending(HOUSEHOLD_B).size)
    }

    @Test
    fun `a blank household has no pending staples`() = runTest {
        seed()

        assertTrue(stapleDao.getPending("").isEmpty())
    }

    @Test
    fun `a household with nothing pending returns an empty list`() = runTest {
        seed()

        assertTrue(stapleDao.getPending("household-c").isEmpty())
        assertTrue(chatDao.getPending("household-c").isEmpty())
    }

    private companion object {
        const val HOUSEHOLD_A = "V3TMZD"
        const val HOUSEHOLD_B = "HHH222"
    }
}
