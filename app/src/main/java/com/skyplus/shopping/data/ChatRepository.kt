package com.skyplus.shopping.data

import kotlinx.coroutines.flow.Flow

/** Chat is written to Room first, exactly like the list: offline works, sync follows. */
class ChatRepository(private val dao: ChatMessageDao) {

    fun observe(householdId: String): Flow<List<ChatMessage>> = dao.observe(householdId)

    suspend fun send(message: ChatMessage) = dao.upsert(message.copy(isSynced = false))

    suspend fun delete(message: ChatMessage) = dao.softDelete(message.id)
}
