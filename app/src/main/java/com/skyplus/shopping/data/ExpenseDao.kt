package com.skyplus.shopping.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

/** Reads and writes shared expenses and the shares that belong to them. */
@Dao
interface ExpenseDao {

    @Query("SELECT * FROM expenses WHERE householdId = :householdId ORDER BY spentAt DESC")
    fun observe(householdId: String): Flow<List<Expense>>

    @Query("SELECT * FROM expense_shares")
    fun observeAllShares(): Flow<List<ExpenseShare>>

    @Query("SELECT * FROM expenses WHERE householdId = :householdId ORDER BY spentAt DESC")
    suspend fun list(householdId: String): List<Expense>

    @Query("SELECT * FROM expense_shares WHERE expenseId IN (:expenseIds)")
    suspend fun sharesFor(expenseIds: List<String>): List<ExpenseShare>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(expense: Expense)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertShares(shares: List<ExpenseShare>)

    @Query("DELETE FROM expense_shares WHERE expenseId = :expenseId")
    suspend fun deleteShares(expenseId: String)

    @Query("DELETE FROM expenses WHERE id = :id")
    suspend fun delete(id: String)

    /**
     * Records an expense and its shares together.
     *
     * One transaction, because an expense without its shares would show a debt that can never be
     * settled - and a crash between the two writes is exactly when that happens.
     */
    @Transaction
    suspend fun save(expense: Expense, shares: List<ExpenseShare>) {
        upsert(expense)
        deleteShares(expense.id)
        upsertShares(shares.map { it.copy(expenseId = expense.id) })
    }

    @Query("SELECT * FROM expenses WHERE isSynced = 0")
    suspend fun pendingSync(): List<Expense>
}
