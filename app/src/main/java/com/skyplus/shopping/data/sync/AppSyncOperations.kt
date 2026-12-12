package com.skyplus.shopping.data.sync

import com.skyplus.shopping.data.ChatMessage
import com.skyplus.shopping.data.ShoppingItem
import com.skyplus.shopping.data.StapleItem
import org.json.JSONObject

/**
 * The exact operations this app sends. They must match the GraphQL schema
 * documented in README.md and listed in SyncConfig.requiredOperations.
 */
object AppSyncOperations {

    const val LIST_ITEMS =
        "query ListItems(\$householdId: ID!) { listShoppingItems(householdId: \$householdId) { id householdId name quantity unit category note priority estimatedPrice isPurchased addedBy checkedBy createdAt updatedAt isDeleted } }"

    const val PUT_ITEM =
        "mutation PutItem(\$input: ShoppingItemInput!) { putShoppingItem(input: \$input) { id updatedAt } }"

    const val LIST_CHAT =
        "query ListChat(\$householdId: ID!) { listChatMessages(householdId: \$householdId) { id householdId senderName text linkedItemId linkedItemName isStatus readBy isFailed mediaType mediaUrl thumbnailUrl mediaName mediaMimeType mediaSize durationMs createdAt isDeleted } }"

    const val PUT_CHAT =
        "mutation PutChat(\$input: ChatMessageInput!) { putChatMessage(input: \$input) { id createdAt } }"

    const val LIST_STAPLES =
        "query ListStaples(\$householdId: ID!) { listStapleItems(householdId: \$householdId) { id householdId name quantity unit category createdAt } }"

    /**
     * Writes this user's membership row.
     *
     * The server takes `memberSub` from the Cognito token and ignores whatever is sent, so the
     * argument here is a placeholder - it exists because the schema requires the field, not because
     * the client gets a say in who it is.
     */
    const val JOIN_HOUSEHOLD =
        "mutation Join(\$input: MembershipInput!) { joinHousehold(input: \$input) { householdId memberSub displayName } }"

    /**
     * Who is in this household.
     *
     * The app has been able to write a membership since the beginning but never able to read one
     * back, so Members always showed 0 - not a display bug, a missing query. This is that query.
     */
    // Only the fields the deployed Membership type actually has.
    //
    // Asking for `status` and `role` was a mistake: they exist in the design document and not in the
    // schema that is live, and GraphQL rejects a selection it cannot resolve. The whole query failed,
    // the pull treated a failure as "no members", and Members read 0 even in a household with people
    // in it. Adding the two fields back here is the last step of that schema change, not the first.
    const val LIST_MEMBERSHIPS =
        "query ListMemberships(\$householdId: ID!) { listMemberships(householdId: \$householdId) { householdId memberSub displayName joinedAt } }"

    const val PUT_STAPLE =
        "mutation PutStaple(\$input: StapleItemInput!) { putStapleItem(input: \$input) { id createdAt } }"
}

/** AppSync timestamps are epoch seconds; Room keeps epoch millis. */
private const val MILLIS_PER_SECOND = 1000L

fun ShoppingItem.toGraphQlInput(): JSONObject = JSONObject().apply {
    put("id", id)
    put("householdId", householdId)
    put("name", name)
    put("quantity", quantity)
    put("unit", unit)
    put("category", category)
    put("note", note)
    put("priority", priority)
    put("estimatedPrice", estimatedPrice)
    put("isPurchased", isPurchased)
    put("addedBy", addedBy)
    put("checkedBy", checkedBy)
    put("createdAt", createdAt / MILLIS_PER_SECOND)
    put("updatedAt", updatedAt / MILLIS_PER_SECOND)
    put("isDeleted", isDeleted)
}

fun JSONObject.toShoppingItem(): ShoppingItem = ShoppingItem(
    id = optString("id"),
    householdId = optString("householdId", ""),
    name = optString("name", ""),
    quantity = optDouble("quantity", 1.0),
    unit = optString("unit", "pcs"),
    category = optString("category", "pantry"),
    note = optString("note", ""),
    priority = optString("priority", "anytime"),
    estimatedPrice = optDouble("estimatedPrice", 0.0),
    isPurchased = optBoolean("isPurchased", false),
    addedBy = optString("addedBy", ""),
    checkedBy = optString("checkedBy", ""),
    createdAt = optLong("createdAt", 0L) * MILLIS_PER_SECOND,
    updatedAt = optLong("updatedAt", 0L) * MILLIS_PER_SECOND,
    isDeleted = optBoolean("isDeleted", false),
    isSynced = true,
    // Absent on rows written before the server stamped them, and 0 means "never confirmed".
    serverUpdatedAt = optLong("serverUpdatedAt", 0L)
)

fun ChatMessage.toGraphQlInput(): JSONObject = JSONObject().apply {
    put("id", id)
    put("householdId", householdId)
    put("senderName", senderName)
    put("text", text)
    put("linkedItemId", linkedItemId)
    put("linkedItemName", linkedItemName)
    put("isStatus", isStatus)
    // Both are optional in the schema, so an older backend ignores them rather than rejecting the
    // write. They are what makes a read receipt and a failed send travel between phones.
    put("readBy", readBy)
    put("isFailed", isFailed)
    // Only sent when present: an empty string would be stored for every text message otherwise.
    if (mediaType.isNotBlank()) {
        put("mediaType", mediaType)
        put("mediaUrl", mediaUrl)
        put("thumbnailUrl", thumbnailUrl)
        put("mediaName", mediaName)
        put("mediaMimeType", mediaMimeType)
        put("mediaSize", mediaSize)
        put("durationMs", durationMs)
    }
    put("createdAt", createdAt / MILLIS_PER_SECOND)
    put("isDeleted", isDeleted)
}

fun JSONObject.toChatMessage(): ChatMessage = ChatMessage(
    id = optString("id"),
    householdId = optString("householdId", ""),
    senderName = optString("senderName", ""),
    text = optString("text", ""),
    linkedItemId = optString("linkedItemId", ""),
    linkedItemName = optString("linkedItemName", ""),
    isStatus = optBoolean("isStatus", false),
    // Absent on rows written before these fields existed: the defaults keep the tick honest
    // instead of claiming a message was read when nobody ever said so.
    readBy = optString("readBy", ""),
    isFailed = optBoolean("isFailed", false),
    mediaType = optString("mediaType", ""),
    mediaUrl = optString("mediaUrl", ""),
    thumbnailUrl = optString("thumbnailUrl", ""),
    mediaName = optString("mediaName", ""),
    mediaMimeType = optString("mediaMimeType", ""),
    mediaSize = optLong("mediaSize", 0L),
    durationMs = optLong("durationMs", 0L),
    createdAt = optLong("createdAt", 0L) * MILLIS_PER_SECOND,
    isDeleted = optBoolean("isDeleted", false),
    isSynced = true,
    serverUpdatedAt = optLong("serverUpdatedAt", 0L)
)

fun StapleItem.toGraphQlInput(): JSONObject = JSONObject().apply {
    put("id", id)
    put("householdId", householdId)
    put("name", name)
    put("quantity", quantity)
    put("unit", unit)
    put("category", category)
    put("createdAt", createdAt / MILLIS_PER_SECOND)
}

fun JSONObject.toStapleItem(): StapleItem = StapleItem(
    id = optString("id"),
    householdId = optString("householdId", ""),
    name = optString("name", ""),
    quantity = optDouble("quantity", 1.0),
    unit = optString("unit", "pcs"),
    category = optString("category", "pantry"),
    createdAt = optLong("createdAt", 0L) * MILLIS_PER_SECOND,
    isSynced = true,
    serverUpdatedAt = optLong("serverUpdatedAt", 0L)
)
