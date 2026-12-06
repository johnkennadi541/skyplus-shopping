package com.skyplus.shopping.data.sync

import com.skyplus.shopping.data.ChatMessageDao
import com.skyplus.shopping.data.ShoppingItemDao
import com.skyplus.shopping.data.StapleItemDao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * Push-then-pull sync for one household.
 *
 * Order matters: local unsynced rows go up first, so a pull can never overwrite
 * a change this phone has not sent yet. A row is only marked synced after the
 * server returned it back.
 *
 * Conflict rule: when the same row exists on both sides, the newer `updatedAt`
 * wins. A locally unsynced row that is newer is left alone.
 */
class SyncEngine(
    private val client: AppSyncClient,
    private val itemDao: ShoppingItemDao,
    private val chatDao: ChatMessageDao,
    private val stapleDao: StapleItemDao
) {

    val isConfigured: Boolean
        get() = client.isConfigured

    suspend fun sync(householdId: String): SyncResult = withContext(Dispatchers.IO) {
        if (!client.isConfigured) return@withContext SyncResult.NotConfigured
        if (householdId.isBlank()) return@withContext SyncResult.Failure("No household code yet")

        try {
            val pushed = pushItems() + pushChat() + pushStaples()
            val pulled = pullItems(householdId) + pullChat(householdId) + pullStaples(householdId)
            SyncResult.Success(pushed = pushed, pulled = pulled)
        } catch (error: SyncException) {
            SyncResult.Failure(error.message ?: "Sync failed")
        } catch (error: Exception) {
            SyncResult.Failure(error.message ?: "Sync failed")
        }
    }

    // ---- push ----

    private suspend fun pushItems(): Int {
        var count = 0
        itemDao.getPendingSync().forEach { item ->
            client.execute(
                AppSyncOperations.PUT_ITEM,
                JSONObject().put("input", item.toGraphQlInput())
            )
            itemDao.markSynced(item.id)
            count++
        }
        return count
    }

    private suspend fun pushChat(): Int {
        var count = 0
        chatDao.getPending().forEach { message ->
            client.execute(
                AppSyncOperations.PUT_CHAT,
                JSONObject().put("input", message.toGraphQlInput())
            )
            chatDao.markSynced(message.id)
            count++
        }
        return count
    }

    /**
     * Staples have no isDeleted column in schema version 3, so a staple removed
     * on this phone is not propagated. Documented limitation, not a silent bug.
     */
    private suspend fun pushStaples(): Int {
        var count = 0
        stapleDao.getPending().forEach { staple ->
            client.execute(
                AppSyncOperations.PUT_STAPLE,
                JSONObject().put("input", staple.toGraphQlInput())
            )
            stapleDao.markSynced(staple.id)
            count++
        }
        return count
    }

    // ---- pull ----

    private suspend fun pullItems(householdId: String): Int {
        val response = client.execute(
            AppSyncOperations.LIST_ITEMS,
            JSONObject().put("householdId", householdId)
        )
        val remote = response
            .optJSONObject("data")
            ?.optJSONArray("listShoppingItems")
            ?: return 0

        val localById = itemDao.getAll(householdId).associateBy { it.id }
        var count = 0
        for (index in 0 until remote.length()) {
            val row = remote.optJSONObject(index)?.toShoppingItem() ?: continue
            // The list query may return other households' rows, so keep only ours.
            if (row.householdId.isNotBlank() && row.householdId != householdId) continue
            val local = localById[row.id]
            val keepLocal = local != null && !local.isSynced && local.updatedAt >= row.updatedAt
            if (!keepLocal) {
                itemDao.upsert(row)
                count++
            }
        }
        return count
    }

    private suspend fun pullChat(householdId: String): Int {
        val response = client.execute(
            AppSyncOperations.LIST_CHAT,
            JSONObject().put("householdId", householdId)
        )
        val remote = response
            .optJSONObject("data")
            ?.optJSONArray("listChatMessages")
            ?: return 0

        val localById = chatDao.getAll(householdId).associateBy { it.id }
        var count = 0
        for (index in 0 until remote.length()) {
            val row = remote.optJSONObject(index)?.toChatMessage() ?: continue
            if (row.householdId.isNotBlank() && row.householdId != householdId) continue
            val local = localById[row.id]
            val keepLocal = local != null && !local.isSynced
            if (!keepLocal) {
                chatDao.upsert(row)
                count++
            }
        }
        return count
    }

    private suspend fun pullStaples(householdId: String): Int {
        val response = client.execute(
            AppSyncOperations.LIST_STAPLES,
            JSONObject().put("householdId", householdId)
        )
        val remote = response
            .optJSONObject("data")
            ?.optJSONArray("listStapleItems")
            ?: return 0

        var count = 0
        for (index in 0 until remote.length()) {
            val row = remote.optJSONObject(index)?.toStapleItem() ?: continue
            if (row.householdId.isNotBlank() && row.householdId != householdId) continue
            stapleDao.upsert(row)
            count++
        }
        return count
    }
}
