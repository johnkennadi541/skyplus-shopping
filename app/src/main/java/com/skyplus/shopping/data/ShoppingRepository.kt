package com.skyplus.shopping.data

import kotlinx.coroutines.flow.Flow

/**
 * Offline-first access to the list. Every write lands in Room first; the row is
 * left with isSynced = false so a later cloud push has nothing to guess about.
 */
class ShoppingRepository(private val dao: ShoppingItemDao) {

    fun observeItems(listId: String): Flow<List<ShoppingItem>> = dao.observeActive(listId)

    suspend fun add(item: ShoppingItem) = dao.upsert(item.copy(isSynced = false))

    suspend fun update(item: ShoppingItem) =
        dao.upsert(item.copy(updatedAt = System.currentTimeMillis(), isSynced = false))

    suspend fun delete(item: ShoppingItem) = dao.upsert(
        item.copy(isDeleted = true, updatedAt = System.currentTimeMillis(), isSynced = false)
    )

    suspend fun clearChecked(): Int = dao.deleteChecked()

    suspend fun pendingSyncCount(): Int = dao.getPendingSync().size
}
