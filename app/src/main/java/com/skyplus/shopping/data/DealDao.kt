package com.skyplus.shopping.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/** Reads and writes the prices a household has recorded. */
@Dao
interface DealDao {

    /**
     * Every deal this household has, newest first, deleted ones excluded.
     *
     * Expiry is not filtered here on purpose: a SQL filter on a moving clock only refreshes when
     * something else changes, so a deal that expired an hour ago would sit on screen until the next
     * write. The screen filters against the current time, which is the same rule the notification
     * feed uses.
     */
    @Query("SELECT * FROM deals WHERE householdId = :householdId AND isDeleted = 0 ORDER BY createdAt DESC")
    fun observeDeals(householdId: String): Flow<List<Deal>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(deal: Deal)

    /** Soft delete: the row stays so the deletion can reach the server, as everywhere else. */
    @Query("UPDATE deals SET isDeleted = 1, updatedAt = :now, isSynced = 0 WHERE id = :id")
    suspend fun softDelete(id: String, now: Long = System.currentTimeMillis())

    /** Rows the sync engine still has to push. */
    @Query("SELECT * FROM deals WHERE isSynced = 0")
    suspend fun pending(): List<Deal>
}
