package com.skyplus.shopping.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

/**
 * One line of the shared household shopping list.
 *
 * [id] is a UUID rather than an auto-increment number so a row created on one
 * phone can never collide with a row created on the other phone once cloud sync
 * is switched on. [isSynced] and [isDeleted] exist for that same reason: the row
 * is never removed locally before the change has been pushed.
 */
@Entity(
    tableName = "shopping_items",
    indices = [Index("householdId"), Index("isPurchased"), Index("isSynced")]
)
data class ShoppingItem(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val name: String,
    val quantity: Double = 1.0,
    val unit: String = ShoppingUnit.PCS.key,
    val category: String = ShoppingCategory.PANTRY.key,
    val note: String = "",
    val priority: String = ShoppingPriority.ANYTIME.key,
    val estimatedPrice: Double = 0.0,
    val isPurchased: Boolean = false,
    val addedBy: String = "",
    val checkedBy: String = "",
    val householdId: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    /** The server's own stamp for the last write it accepted. 0 until this row has been up. */
    val serverUpdatedAt: Long = 0,

    /**
     * Which list this item belongs to. "default" is the list everyone had before lists existed, so
     * every existing row keeps working without being touched.
     */
    val listId: String = DEFAULT_LIST_ID,
    val isDeleted: Boolean = false,
    val isSynced: Boolean = false
) {
    /** Planned cost of this line. */
    val lineEstimate: Double
        get() = estimatedPrice * quantity

    val unitEnum: ShoppingUnit
        get() = ShoppingUnit.fromKey(unit)

    val categoryEnum: ShoppingCategory
        get() = ShoppingCategory.fromKey(category)
}

/** The list every item belonged to before lists had names. Never shown to the user. */
const val DEFAULT_LIST_ID = "default"
