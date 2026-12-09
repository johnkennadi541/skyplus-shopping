package com.skyplus.shopping.data

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface ShoppingItemDao {

    /**
     * The items on screen: one list of one household, tombstones excluded.
     *
     * Both ids are required. Every household's first list is called "default", so a list-only
     * filter shows a neighbour's shopping. There is no default and no fallback - a blank household
     * returns nothing, which the repository enforces before the query runs.
     */
    @Query(
        "SELECT * FROM shopping_items " +
            "WHERE householdId = :householdId AND listId = :listId AND isDeleted = 0 " +
            "ORDER BY isPurchased ASC, createdAt DESC"
    )
    fun observeActive(householdId: String, listId: String): Flow<List<ShoppingItem>>

    @Query("SELECT * FROM shopping_items WHERE isDeleted = 0")
    suspend fun getAllActive(): List<ShoppingItem>

    @Query("SELECT * FROM shopping_items WHERE householdId = :householdId")
    suspend fun getAll(householdId: String): List<ShoppingItem>

    /**
     * Rows waiting to be pushed, for **one household**.
     *
     * Unscoped, this pushed every household's rows on every sync - a leak on the way out, and a
     * way to mark another household's rows synced without ever sending them.
     *
     * Tombstones are included on purpose: a deletion that is never pushed is a deletion the other
     * phone never hears about, and the item comes back on its next pull.
     */
    @Query(
        "SELECT * FROM shopping_items WHERE householdId = :householdId AND isSynced = 0"
    )
    suspend fun getPendingSync(householdId: String): List<ShoppingItem>

    /** The unsent badge for one household - another household's backlog is not ours to show. */
    @Query(
        "SELECT COUNT(*) FROM shopping_items WHERE householdId = :householdId AND isSynced = 0"
    )
    fun observePendingCount(householdId: String): Flow<Int>

    @Upsert
    suspend fun upsert(item: ShoppingItem)

    @Upsert
    suspend fun upsertAll(items: List<ShoppingItem>)

    @Query("UPDATE shopping_items SET isSynced = 1 WHERE id = :id")
    suspend fun markSynced(id: String)

    /**
     * Tombstones the ticked items of **one list of one household**.
     *
     * Four things here are deliberate and each fixes a separate defect:
     *
     * - `householdId = :householdId` - every household's default list is called "default", so a
     *   list-only filter would still clear the neighbours' lists. The DAO tests caught this.
     * - `listId = :listId` - the original query had no list filter at all.
     * - `isDeleted = 1` instead of DELETE - a hard delete is invisible to the other phone, which
     *   re-uploads its copies on the next pull and the items reappear. A tombstone travels.
     * - `isSynced = 0` - the tombstone itself has to be pushed, or the other phone never learns.
     *
     * The row is kept, which is also what preserves the price memory: the price lookup reads rows
     * that are deleted, so a bought item still remembers what it cost.
     */
    @Query(
        "UPDATE shopping_items SET isDeleted = 1, isSynced = 0, updatedAt = :now " +
            "WHERE householdId = :householdId AND listId = :listId " +
            "AND isPurchased = 1 AND isDeleted = 0"
    )
    suspend fun tombstoneChecked(householdId: String, listId: String, now: Long): Int

    /**
     * The last row with this name in any list, tombstones included.
     *
     * Price memory has to outlive the list: the old lookup read only active rows, and clearing the
     * list therefore erased what the app knew about prices.
     */
    /**
     * Every purchased row **of one household**, tombstones included.
     *
     * The list screen must not see deleted rows; the price lookup must. Two flows over the same
     * table, because one question is "what do I still need" and the other is "what did this cost".
     *
     * `householdId` is required and never defaulted. An empty id returns nothing rather than every
     * household's rows: a global fallback would be a data leak wearing the name of a convenience.
     */
    @Query(
        "SELECT * FROM shopping_items WHERE householdId = :householdId AND isPurchased = 1 " +
            "ORDER BY updatedAt DESC"
    )
    fun observePriceHistory(householdId: String): Flow<List<ShoppingItem>>

    @Query(
        "SELECT * FROM shopping_items WHERE householdId = :householdId AND name = :name COLLATE NOCASE " +
            "ORDER BY isPurchased DESC, updatedAt DESC LIMIT 1"
    )
    suspend fun findLastByName(householdId: String, name: String): ShoppingItem?
}
