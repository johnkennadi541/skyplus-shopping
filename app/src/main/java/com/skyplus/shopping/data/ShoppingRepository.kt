package com.skyplus.shopping.data

import kotlinx.coroutines.flow.Flow

/** Single place the ViewModel talks to for list data. */
class ShoppingRepository(private val dao: ShoppingItemDao) {

    fun observeItems(): Flow<List<ShoppingItem>> = dao.observeAll()

    suspend fun add(item: ShoppingItem): Long = dao.insert(item)

    suspend fun update(item: ShoppingItem) = dao.update(item)

    suspend fun delete(item: ShoppingItem) = dao.delete(item)

    suspend fun clearPurchased() = dao.deletePurchased()
}
