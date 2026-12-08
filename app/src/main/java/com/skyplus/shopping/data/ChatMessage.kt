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
    /** The server's own stamp for the last write it accepted. 0 until this row has been up. */
    val serverUpdatedAt: Long = 0,

    /** IMAGE, VIDEO or AUDIO. Empty for a plain text message. */
    val mediaType: String = "",
    /** Where the file lives. Never the bytes themselves - a 2 MB photo does not fit in an item. */
    val mediaUrl: String = "",
    val thumbnailUrl: String = "",
    val mediaName: String = "",
    val mediaMimeType: String = "",
    /** Bytes. */
    val mediaSize: Long = 0,
    /** Milliseconds, for video and voice notes. */
    val durationMs: Long = 0,
    val isDeleted: Boolean = false,
    /** Name of the household member who read it. Blank means nobody has read it yet. */
    val readBy: String = "",
    /** True when the last send attempt failed. Tapping the tick retries. */
    val isFailed: Boolean = false
) {
    val hasLinkedItem: Boolean
        get() = linkedItemName.isNotBlank()
}

/**
 * What the tick next to a message should say.
 *
 * Four states, because a chat needs to distinguish "it left my phone" from "the other person has
 * seen it" — and because a message that never left must be visible as such rather than silently
 * sitting there looking sent.
 */
enum class MessageTick {
    /** Saved on this phone, not yet sent to the household. */
    QUEUED,

    /** Sent and acknowledged by the shared state. */
    SENT,

    /** The other member has read it. */
    READ,

    /** The send failed; tapping retries. */
    FAILED
}

val ChatMessage.tick: MessageTick
    get() =
        when {
            isFailed -> MessageTick.FAILED
            !isSynced -> MessageTick.QUEUED
            readBy.isNotBlank() -> MessageTick.READ
            else -> MessageTick.SENT
        }
