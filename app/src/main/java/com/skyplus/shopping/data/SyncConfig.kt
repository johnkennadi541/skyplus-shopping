package com.skyplus.shopping.data

import com.skyplus.shopping.BuildConfig

/**
 * The one place cloud sync is configured. Nothing else in the app reads an
 * endpoint, a region or a key directly.
 *
 * How to fill it in (no rebuild of this file needed):
 *   1. Create the AWS AppSync API + DynamoDB tables.
 *   2. Put the values in `gradle.properties` locally, or as CI secrets:
 *        skyplus.sync.endpoint=https://xxxx.appsync-api.ap-south-1.amazonaws.com/graphql
 *        skyplus.sync.apiKey=<the API key, rotated in the AppSync console>
 *        skyplus.sync.region=ap-south-1
 *   3. They reach the app as BuildConfig fields. Nothing is committed.
 *
 * **The API key is a credential, not a constant.** It is read from configuration only, never
 * written into this file or any other source file, so rotating it is a change to a property and
 * nothing else. Once AppSync is authorised by the Cognito user pool, the signed-in path stops using
 * it entirely; it stays only so the household-code flow keeps working for people who never sign in.
 *
 * While [isCloudEnabled] is false the app is fully offline: every row is written
 * to Room with isSynced = false and the UI says cloud sync is not on yet.
 */
object SyncConfig {

    val endpoint: String = BuildConfig.APPSYNC_ENDPOINT

    val apiKey: String = BuildConfig.APPSYNC_API_KEY

    val region: String = BuildConfig.APPSYNC_REGION

    val isCloudEnabled: Boolean
        get() = endpoint.isNotBlank()

    /**
     * Exactly the GraphQL operations this app sends — nothing more. Deletes ride
     * on the same upsert mutation as isDeleted = true, which is why there is no
     * separate delete mutation.
     */
    val requiredOperations: List<String> = listOf(
        "listShoppingItems(householdId)",
        "putShoppingItem(input)",
        "listChatMessages(householdId)",
        "putChatMessage(input)",
        "listStapleItems(householdId)",
        "putStapleItem(input)"
    )
}
