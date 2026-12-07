package com.skyplus.shopping.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

/** Reads and writes shared plans, their options, and the votes on them. */
@Dao
interface PlanDao {

    @Query("SELECT * FROM plans WHERE householdId = :householdId ORDER BY createdAt DESC")
    fun observePlans(householdId: String): Flow<List<Plan>>

    @Query("SELECT * FROM plan_options")
    fun observeOptions(): Flow<List<PlanOption>>

    @Query("SELECT * FROM plan_votes")
    fun observeVotes(): Flow<List<PlanVote>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlan(plan: Plan)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOptions(options: List<PlanOption>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVote(vote: PlanVote)

    @Query("DELETE FROM plan_votes WHERE planId = :planId AND memberKey = :memberKey")
    suspend fun clearVote(planId: String, memberKey: String)

    @Query("DELETE FROM plan_options WHERE planId = :planId")
    suspend fun deleteOptions(planId: String)

    @Query("DELETE FROM plans WHERE id = :planId")
    suspend fun deletePlan(planId: String)

    @Query("UPDATE plans SET status = :status, decidedOptionId = :optionId WHERE id = :planId")
    suspend fun close(planId: String, status: String, optionId: String)

    /**
     * Creates a plan with its options in one transaction.
     *
     * A plan with no options is a question nobody can answer, and a crash between the two writes
     * would leave exactly that.
     */
    @Transaction
    suspend fun create(plan: Plan, optionLabels: List<String>) {
        upsertPlan(plan)
        upsertOptions(optionLabels.map { PlanOption(planId = plan.id, label = it) })
    }

    /**
     * Records a vote, replacing this member's previous one.
     *
     * Clearing first is what makes a poll a poll: one person, one voice, changeable.
     */
    @Transaction
    suspend fun vote(planId: String, optionId: String, memberKey: String) {
        clearVote(planId, memberKey)
        upsertVote(PlanVote(planId = planId, optionId = optionId, memberKey = memberKey))
    }

    @Query("SELECT * FROM plans WHERE isSynced = 0")
    suspend fun pendingSync(): List<Plan>
}
