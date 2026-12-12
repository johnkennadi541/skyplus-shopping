package com.skyplus.shopping.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

/**
 * A price someone actually saw.
 *
 * A deal is not a shop's catalogue and not a promise: it is one household member writing down what
 * something cost, where, and when they saw it. That is why every field is the words a person would
 * use — "Onions", "the shop opposite the school" — and why nothing here is fetched.
 *
 * Deliberately separate from [ShoppingItem]: an item is something to buy, a deal is a fact about a
 * price that may or may not ever be used.
 */
@Entity(
    tableName = "deals",
    indices = [Index("householdId"), Index("expiresAt"), Index("isSynced")]
)
data class Deal(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val householdId: String,
    /** What the price is for, in the words the person used: "Onions". */
    val itemName: String,
    /** Paise, like every other money value in this app. Never a Double. */
    val priceMinor: Long,
    /** The shop, free text: "Big Basket", "the shop opposite the school". */
    val store: String,
    val note: String = "",
    /** [HouseholdMember.memberKey] of whoever added it. */
    val addedBy: String,
    /** 0 means no expiry; otherwise the deal stops showing after this moment. */
    val expiresAt: Long = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    /** The server's own stamp for the last write it accepted. 0 until this row has been up. */
    val serverUpdatedAt: Long = 0,
    val isDeleted: Boolean = false,
    val isSynced: Boolean = false
)
