package com.skyplus.shopping.data

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface ShoppingItemDao {

    @Query(
        "SELECT * FROM shopping_items WHERE isDeleted = 0 AND listId = :listId " +
            "ORDER BY isPurchased ASC, createdAt DESC"
    )
    fun observeActive(listId: String): Flow<List<ShoppingItem>>

    @Query("SELECT * FROM shopping_items WHERE isDeleted = 0")
    suspend fun getAllActive(): List<ShoppingItem>

    @Query("SELECT * FROM shopping_items WHERE householdId = :householdId")
    suspend fun getAll(householdId: String): List<ShoppingItem>

    @Query("SELECT * FROM shopping_items WHERE isSynced = 0")
    suspend fun getPendingSync(): List<ShoppingItem>

    @Query("SELECT COUNT(*) FROM shopping_items WHERE isSynced = 0")
    fun observePendingCount(): Flow<Int>

    @Upsert
    suspend fun upsert(item: ShoppingItem)

    @Upsert
    suspend fun upsertAll(items: List<ShoppingItem>)

    @Query("UPDATE shopping_items SET isSynced = 1 WHERE id = :id")
    suspend fun markSynced(id: String)

    @Query("DELETE FROM shopping_items WHERE isPurchased = 1")
    suspend fun deleteChecked(): Int
}
