package com.skyplus.shopping.data

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface StapleItemDao {

    @Query("SELECT * FROM staple_items WHERE householdId = :householdId ORDER BY createdAt ASC")
    fun observe(householdId: String): Flow<List<StapleItem>>

    @Upsert
    suspend fun upsert(staple: StapleItem)

    @Query("DELETE FROM staple_items WHERE id = :id")
    suspend fun delete(id: String)

    @Query("SELECT * FROM staple_items WHERE householdId = :householdId")
    suspend fun getAll(householdId: String): List<StapleItem>

    /**
     * Staples waiting to be pushed, for **one household**.
     *
     * Same reasoning as the chat query: an unscoped push sends another household's rows and marks
     * them synced, so the sync that should have carried them never does.
     */
    @Query(
        "SELECT * FROM staple_items WHERE householdId = :householdId AND isSynced = 0"
    )
    suspend fun getPending(householdId: String): List<StapleItem>

    @Query("UPDATE staple_items SET isSynced = 1 WHERE id = :id")
    suspend fun markSynced(id: String)
}
