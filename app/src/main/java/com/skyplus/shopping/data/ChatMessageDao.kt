package com.skyplus.shopping.data

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface ChatMessageDao {

    @Query(
        "SELECT * FROM chat_messages WHERE householdId = :householdId AND isDeleted = 0 " +
            "ORDER BY createdAt ASC"
    )
    fun observe(householdId: String): Flow<List<ChatMessage>>

    /** The unsent badge for one household - another household's backlog is not ours to show. */
    @Query(
        "SELECT COUNT(*) FROM chat_messages WHERE householdId = :householdId AND isSynced = 0"
    )
    fun observePendingCount(householdId: String): Flow<Int>

    /**
     * Messages waiting to be pushed, for **one household**.
     *
     * Unscoped, a sync for one household pushed another household's messages and then marked them
     * synced - so they reached the server under the wrong sync, or never at all.
     */
    @Query(
        "SELECT * FROM chat_messages WHERE householdId = :householdId AND isSynced = 0"
    )
    suspend fun getPending(householdId: String): List<ChatMessage>

    @Query("SELECT * FROM chat_messages WHERE householdId = :householdId")
    suspend fun getAll(householdId: String): List<ChatMessage>

    /**
     * Clears the failed mark as well as the pending flag.
     *
     * A message that finally goes up is no longer failed, and leaving the flag set would push
     * isFailed = true to the other phone for a message that arrived perfectly well.
     */
    @Query("UPDATE chat_messages SET isSynced = 1, isFailed = 0 WHERE id = :id")
    suspend fun markSynced(id: String)

    /** Records that this message could not be sent. It stays pending, so the next sync retries. */
    @Query("UPDATE chat_messages SET isFailed = 1 WHERE id = :id")
    suspend fun markFailed(id: String)

    @Upsert
    suspend fun upsert(message: ChatMessage)

    @Upsert
    suspend fun upsertAll(messages: List<ChatMessage>)

    @Query("UPDATE chat_messages SET isDeleted = 1, isSynced = 0 WHERE id = :id")
    suspend fun softDelete(id: String)

    /**
     * Marks an incoming message read by this member, and unsyncs it so the receipt travels.
     *
     * Guarded on readBy being empty: a receipt, once given, is not taken back by whoever opens the
     * chat next. The first reader keeps it.
     */
    @Query(
        "UPDATE chat_messages SET readBy = :name, isSynced = 0 " +
            "WHERE id = :id AND readBy = '' AND isDeleted = 0"
    )
    suspend fun markRead(id: String, name: String)
}
