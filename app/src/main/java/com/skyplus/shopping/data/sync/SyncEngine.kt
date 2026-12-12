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
    private val stapleDao: StapleItemDao,
    private val memberDao: com.skyplus.shopping.data.HouseholdMemberDao
) {

    val isConfigured: Boolean
        get() = client.isConfigured

    /**
     * @param displayName the signed-in user's name, written into the membership row. The server
     *   takes the identity from the token; this is only the label shown to the other members.
     */
    suspend fun sync(householdId: String, displayName: String = ""): SyncResult =
        withContext(Dispatchers.IO) {
        if (!client.isConfigured) return@withContext SyncResult.NotConfigured
        if (householdId.isBlank()) return@withContext SyncResult.Failure("No household code yet")

        try {
            // Membership first. Every read is gated on it, so syncing items before claiming a place
            // would pull nothing and look like a data loss.
            joinHousehold(householdId, displayName)
            val pushed = pushItems() + pushChat() + pushStaples()
            val pulled = pullItems(householdId) + pullChat(householdId) + pullStaples(householdId) +
                pullMemberships(householdId)
            SyncResult.Success(pushed = pushed, pulled = pulled)
        } catch (error: SyncException) {
            SyncResult.Failure(error.message ?: "Sync failed")
        } catch (error: Exception) {
            SyncResult.Failure(error.message ?: "Sync failed")
        }
    }

    // ---- membership ----

    /**
     * Claims this user's place in the household. Idempotent: the resolver is a PutItem, so running
     * it on every sync costs one write and never creates a duplicate.
     */
    private suspend fun joinHousehold(householdId: String, displayName: String) {
        client.execute(
            AppSyncOperations.JOIN_HOUSEHOLD,
            JSONObject().put(
                "input",
                JSONObject()
                    .put("householdId", householdId)
                    // Ignored by the resolver, required by the schema.
                    .put("memberSub", "")
                    .put("displayName", displayName)
                    .put("joinedAt", 0)
            )
        )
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

    /**
     * Pushes unsent messages, one at a time, and records which ones failed.
     *
     * The per-message try is the point. Before this, one message the server refused threw out of
     * the whole loop: every later message stayed unsent, the sync reported a single failure, and
     * nothing on screen said which message was the problem. Now a refusal marks that one row as
     * failed - red tick, tap to retry - and the rest still go.
     */
    private suspend fun pushChat(): Int {
        var count = 0
        chatDao.getPending().forEach { message ->
            try {
                client.execute(
                    AppSyncOperations.PUT_CHAT,
                    JSONObject().put("input", message.toGraphQlInput())
                )
                chatDao.markSynced(message.id)
                count++
            } catch (error: Exception) {
                // A failure here is about this message, not about the connection: the sync itself
                // carries on. The row keeps isSynced = 0, so the next sync retries it anyway.
                chatDao.markFailed(message.id)
            }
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
            val decision = SyncMerge.decide(
                localExists = local != null,
                localSynced = local?.isSynced ?: true,
                localUpdatedAt = local?.updatedAt ?: 0L,
                localServerUpdatedAt = local?.serverUpdatedAt ?: 0L,
                remoteUpdatedAt = row.updatedAt,
                remoteServerUpdatedAt = row.serverUpdatedAt,
            )
            if (decision == SyncMerge.Decision.TAKE_REMOTE) {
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
            val decision = SyncMerge.decide(
                localExists = local != null,
                localSynced = local?.isSynced ?: true,
                localUpdatedAt = local?.createdAt ?: 0L,
                localServerUpdatedAt = local?.serverUpdatedAt ?: 0L,
                remoteUpdatedAt = row.createdAt,
                remoteServerUpdatedAt = row.serverUpdatedAt,
            )
            if (decision == SyncMerge.Decision.TAKE_REMOTE) {
                // The receipt is the one thing a merge must not erase: a message read on this phone
                // would otherwise look unread again because the other phone edited something.
                chatDao.upsert(row.copy(readBy = SyncMerge.mergedReadBy(local?.readBy ?: "", row.readBy)))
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

        val localById = stapleDao.getAll(householdId).associateBy { it.id }
        var count = 0
        for (index in 0 until remote.length()) {
            val row = remote.optJSONObject(index)?.toStapleItem() ?: continue
            if (row.householdId.isNotBlank() && row.householdId != householdId) continue
            val local = localById[row.id]
            // Staples used to be overwritten unconditionally, so a staple edited on this phone while
            // offline was replaced by the server's older copy the moment the network came back.
            val decision = SyncMerge.decide(
                localExists = local != null,
                localSynced = local?.isSynced ?: true,
                // Staples carry no updatedAt, so createdAt is the only change time there is.
                localUpdatedAt = local?.createdAt ?: 0L,
                localServerUpdatedAt = local?.serverUpdatedAt ?: 0L,
                remoteUpdatedAt = row.createdAt,
                remoteServerUpdatedAt = row.serverUpdatedAt,
            )
            if (decision == SyncMerge.Decision.TAKE_REMOTE) {
                stapleDao.upsert(row)
                count++
            }
        }
        return count
    }

    /**
     * Reads the household's members, so the app can finally say who is in it.
     *
     * Deliberately forgiving: until the query exists on the server, every call fails, and a failed
     * membership read must not fail the whole sync or the list would stop updating because of a
     * cosmetic feature. Anything unexpected here counts as "no members this time".
     */
    private suspend fun pullMemberships(householdId: String): Int {
        val response = runCatching {
            client.execute(
                AppSyncOperations.LIST_MEMBERSHIPS,
                JSONObject().put("householdId", householdId)
            )
        }.getOrNull() ?: return 0

        val remote = response
            .optJSONObject("data")
            ?.optJSONArray("listMemberships")
            ?: return 0

        var count = 0
        for (index in 0 until remote.length()) {
            val row = remote.optJSONObject(index) ?: continue
            val memberSub = row.optString("memberSub")
            if (memberSub.isBlank()) continue
            val household = row.optString("householdId")
            if (household.isNotBlank() && household != householdId) continue
            val name = row.optString("displayName").ifBlank { "Member" }

            // One row per person per household. memberSub is the Cognito subject, which is stable
            // across reinstalls, so the same person never appears twice.
            memberDao.upsert(
                com.skyplus.shopping.data.HouseholdMember(
                    id = householdId + ":" + memberSub,
                    householdId = householdId,
                    memberKey = memberSub,
                    displayName = name,
                    role = row.optString("role").ifBlank { "member" },
                    accountId = memberSub,
                    // The wire carries epoch seconds, the app keeps millis - the same conversion
                    // every other mapper in AppSyncOperations uses.
                    joinedAt = row.optLong("joinedAt", 0L) * 1000L
                )
            )
            count++
        }
        return count
    }
}
