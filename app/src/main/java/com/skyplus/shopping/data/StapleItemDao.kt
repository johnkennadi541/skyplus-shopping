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
}
