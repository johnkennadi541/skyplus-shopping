package com.skyplus.shopping.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/**
 * Offline-first access to the list. Every write lands in Room first; the row is
 * left with isSynced = false so a later cloud push has nothing to guess about.
 */
class ShoppingRepository(private val dao: ShoppingItemDao) {

    fun observeItems(listId: String): Flow<List<ShoppingItem>> = dao.observeActive(listId)

    /** Bought rows of one household, including cleared ones - what the app remembers about prices. */
    fun observePriceHistory(householdId: String): Flow<List<ShoppingItem>> =
        if (householdId.isBlank()) flowOf(emptyList()) else dao.observePriceHistory(householdId)

    suspend fun add(item: ShoppingItem) = dao.upsert(item.copy(isSynced = false))

    suspend fun update(item: ShoppingItem) =
        dao.upsert(item.copy(updatedAt = System.currentTimeMillis(), isSynced = false))

    suspend fun delete(item: ShoppingItem) = dao.upsert(
        item.copy(isDeleted = true, updatedAt = System.currentTimeMillis(), isSynced = false)
    )

    /** Clears the ticked items of one list of one household, as tombstones that sync can carry. */
    suspend fun clearChecked(householdId: String, listId: String): Int {
        if (householdId.isBlank()) return 0
        return dao.tombstoneChecked(householdId, listId, System.currentTimeMillis())
    }

    /**
     * The last price seen for a name in this household, across every list, including cleared rows.
     *
     * A blank household id returns null rather than searching globally.
     */
    suspend fun lastKnown(householdId: String, name: String): ShoppingItem? =
        if (householdId.isBlank() || name.isBlank()) null
        else dao.findLastByName(householdId, name.trim())

    suspend fun pendingSyncCount(): Int = dao.getPendingSync().size
}
