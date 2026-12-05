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
    val isSynced: Boolean = false
)
