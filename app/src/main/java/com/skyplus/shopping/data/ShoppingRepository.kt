package com.skyplus.shopping.data

import kotlinx.coroutines.flow.Flow

/**
 * Offline-first access to the list. Every write lands in Room first; the row is
 * left with isSynced = false so a later cloud push has nothing to guess about.
 */
class ShoppingRepository(private val dao: ShoppingItemDao) {

    fun observeItems(listId: String): Flow<List<ShoppingItem>> = dao.observeActive(listId)

    /** Bought rows, including cleared ones - what the app remembers about prices. */
    fun observePriceHistory(): Flow<List<ShoppingItem>> = dao.observePriceHistory()

    suspend fun add(item: ShoppingItem) = dao.upsert(item.copy(isSynced = false))

    suspend fun update(item: ShoppingItem) =
        dao.upsert(item.copy(updatedAt = System.currentTimeMillis(), isSynced = false))

    suspend fun delete(item: ShoppingItem) = dao.upsert(
        item.copy(isDeleted = true, updatedAt = System.currentTimeMillis(), isSynced = false)
    )

    /** Clears the ticked items of one list, as tombstones that sync can carry. */
    suspend fun clearChecked(listId: String): Int =
        dao.tombstoneChecked(listId, System.currentTimeMillis())

    /** The last price seen for a name, across every list and including cleared rows. */
    suspend fun lastKnown(name: String): ShoppingItem? = dao.findLastByName(name.trim())

    suspend fun pendingSyncCount(): Int = dao.getPendingSync().size
}
