package com.skyplus.shopping.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

/**
 * One shared expense: someone paid, and the cost is divided among the people who shared it.
 *
 * Money is stored in **minor units** (paise) as a Long, never a Double. A shopping app that shows
 * "₹0.9999999" once has lost the user's trust in every other number it shows, and rupees-as-double
 * is how that happens. The display layer formats; the storage layer counts.
 *
 * This is separate from [ShoppingItem] on purpose. An item on a list is something to buy; an expense
 * is money already spent, which may never have been on a list at all - a film, a trip, a plate of
 * food shared outside.
 */
@Entity(tableName = "expenses", indices = [Index("householdId")])
data class Expense(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val householdId: String,
    val description: String,
    val amountMinor: Long,
    /** The member who paid: a HouseholdMember.memberKey. */
    val paidBy: String,
    /** "equal" or "custom". Stored as a string so a new mode needs no migration. */
    val splitMode: String = SPLIT_EQUAL,
    /** Free text, not a stored file: a reference keeps the APK small and the backup simple. */
    val receiptNote: String = "",
    val spentAt: Long = System.currentTimeMillis(),
    val isSynced: Boolean = false,
) {
    companion object {
        const val SPLIT_EQUAL = "equal"
        const val SPLIT_CUSTOM = "custom"
    }
}

/**
 * One person's share of one expense, in minor units.
 *
 * A row per participant rather than a map inside [Expense], because a share is the thing that gets
 * summed, and summing rows is what a database is for.
 */
@Entity(tableName = "expense_shares", indices = [Index("expenseId"), Index("memberKey")])
data class ExpenseShare(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val expenseId: String,
    val memberKey: String,
    val shareMinor: Long,
)
