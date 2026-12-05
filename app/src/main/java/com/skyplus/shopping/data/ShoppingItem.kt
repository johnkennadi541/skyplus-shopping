package com.skyplus.shopping.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * One line of a shopping list.
 *
 * [category] stores a stable English key; the UI maps it to a Tamil label so a
 * locale change never rewrites rows already in the database.
 */
@Entity(tableName = "shopping_items")
data class ShoppingItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val quantity: Int = 1,
    val estimatedPrice: Double = 0.0,
    val actualPrice: Double? = null,
    val category: String = CATEGORY_GENERAL,
    val isPurchased: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val purchasedAt: Long? = null
) {
    /** Planned cost of this line: price x quantity. */
    val lineEstimate: Double
        get() = estimatedPrice * quantity

    /** Money actually spent on this line. */
    val spentAmount: Double
        get() = (actualPrice ?: estimatedPrice) * quantity

    companion object {
        const val CATEGORY_GENERAL = "general"
        const val CATEGORY_GROCERY = "grocery"
        const val CATEGORY_VEGETABLES = "vegetables"
        const val CATEGORY_DAIRY = "dairy"
        const val CATEGORY_HOUSEHOLD = "household"
        const val CATEGORY_OTHER = "other"

        val CATEGORIES = listOf(
            CATEGORY_GENERAL,
            CATEGORY_GROCERY,
            CATEGORY_VEGETABLES,
            CATEGORY_DAIRY,
            CATEGORY_HOUSEHOLD,
            CATEGORY_OTHER
        )
    }
}
