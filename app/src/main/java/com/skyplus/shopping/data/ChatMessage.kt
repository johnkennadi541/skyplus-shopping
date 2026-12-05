package com.skyplus.shopping.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

/**
 * One chat message inside a household. [linkedItemId] / [linkedItemName] carry
 * the shopping item the message is about, so a partner can ask "which brand?"
 * without describing the item again.
 */
@Entity(
    tableName = "chat_messages",
    indices = [Index("householdId"), Index("createdAt"), Index("isSynced")]
)
data class ChatMessage(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val householdId: String,
    val senderName: String,
    val text: String,
    val linkedItemId: String = "",
    val linkedItemName: String = "",
    val isStatus: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val isSynced: Boolean = false,
    val isDeleted: Boolean = false
) {
    val hasLinkedItem: Boolean
        get() = linkedItemName.isNotBlank()
}
