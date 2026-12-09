package com.skyplus.shopping.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

/**
 * A household essential that is bought again and again: milk, rice, detergent.
 * It stores the default quantity, unit and category so re-adding is one tap.
 */
@Entity(tableName = "staple_items", indices = [Index("householdId")])
data class StapleItem(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val householdId: String,
    val name: String,
    val quantity: Double = 1.0,
    val unit: String = ShoppingUnit.PCS.key,
    val category: String = ShoppingCategory.PANTRY.key,
    val createdAt: Long = System.currentTimeMillis(),
    val isSynced: Boolean = false,
    /** The server's own stamp for the last write it accepted. 0 until this row has been up. */
    val serverUpdatedAt: Long = 0
)

/**
 * A staple as a list item, keeping its quantity, unit and category.
 *
 * The household comes from the caller rather than from the staple, because a staple is a template
 * and the list belongs to whichever household is active right now.
 */
fun StapleItem.toShoppingItem(
    memberName: String,
    householdId: String,
    listId: String = DEFAULT_LIST_ID,
): ShoppingItem =
    ShoppingItem(
        listId = listId,
        name = name,
        quantity = quantity,
        unit = unit,
        category = category,
        addedBy = memberName,
        householdId = householdId
    )
