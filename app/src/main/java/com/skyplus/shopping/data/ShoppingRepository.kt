package com.skyplus.shopping.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/**
 * Offline-first access to the list. Every write lands in Room first; the row is
 * left with isSynced = false so a later cloud push has nothing to guess about.
 */
class ShoppingRepository(
    private val dao: ShoppingItemDao,
    /**
     * The household in use right now.
     *
     * A function rather than a value: the ViewModel is built before settings are read, and a
     * household can change while the app is open. Every write asks at the moment it happens.
     */
    private val activeHousehold: () -> String = { "" }
) {

    /**
     * The items on screen for one household and one list.
     *
     * A blank household returns nothing rather than everything: there is no global fallback,
     * because a fallback is how one family sees another family's shopping.
     */
    fun observeItems(householdId: String, listId: String): Flow<List<ShoppingItem>> =
        if (householdId.isBlank()) flowOf(emptyList())
        else dao.observeActive(householdId, listId)

    /** Bought rows of one household, including cleared ones - what the app remembers about prices. */
    fun observePriceHistory(householdId: String): Flow<List<ShoppingItem>> =
        if (householdId.isBlank()) flowOf(emptyList()) else dao.observePriceHistory(householdId)

    /**
     * True when this row belongs to the household currently in use.
     *
     * Every write goes through here first. A row from another household is not ours to edit,
     * tombstone or restore, and a blank id on either side fails closed rather than matching.
     */
    private fun owns(item: ShoppingItem): Boolean {
        val active = activeHousehold()
        return active.isNotBlank() && item.householdId.isNotBlank() && item.householdId == active
    }

    /** Adds a row, or refuses if it belongs to a household other than the active one. */
    suspend fun add(item: ShoppingItem): Boolean {
        if (!owns(item)) return false
        dao.upsert(item.copy(isSynced = false))
        return true
    }

    suspend fun update(item: ShoppingItem): Boolean {
        if (!owns(item)) return false
        dao.upsert(item.copy(updatedAt = System.currentTimeMillis(), isSynced = false))
        return true
    }

    suspend fun delete(item: ShoppingItem): Boolean {
        if (!owns(item)) return false
        dao.upsert(
            item.copy(isDeleted = true, updatedAt = System.currentTimeMillis(), isSynced = false)
        )
        return true
    }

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

    suspend fun pendingSyncCount(householdId: String): Int =
        if (householdId.isBlank()) 0 else dao.getPendingSync(householdId).size
}
