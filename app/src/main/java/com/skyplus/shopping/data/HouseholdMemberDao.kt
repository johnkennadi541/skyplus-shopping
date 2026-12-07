package com.skyplus.shopping.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/** Reads and writes the people in a household. */
@Dao
interface HouseholdMemberDao {

    @Query("SELECT * FROM household_members WHERE householdId = :householdId ORDER BY joinedAt ASC")
    fun observe(householdId: String): Flow<List<HouseholdMember>>

    @Query("SELECT * FROM household_members WHERE householdId = :householdId ORDER BY joinedAt ASC")
    suspend fun list(householdId: String): List<HouseholdMember>

    @Query("SELECT COUNT(*) FROM household_members WHERE householdId = :householdId")
    suspend fun count(householdId: String): Int

    /**
     * Adds or updates a member.
     *
     * REPLACE on the unique (householdId, memberKey) index is what makes a QR scanned twice
     * harmless: the second scan updates the row instead of creating a duplicate person.
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(member: HouseholdMember)

    @Query("DELETE FROM household_members WHERE id = :id")
    suspend fun delete(id: String)

    @Query("SELECT * FROM household_members WHERE isSynced = 0")
    suspend fun pendingSync(): List<HouseholdMember>
}
