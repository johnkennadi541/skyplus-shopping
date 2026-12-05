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
 *        skyplus.sync.apiKey=da2-xxxxxxxxxxxxxxxx
 *   3. They reach the app as BuildConfig fields. Nothing is committed.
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

    /** GraphQL operations the backend must expose once it exists. */
    val requiredOperations: List<String> = listOf(
        "listShoppingItems(householdId)",
        "onCreateShoppingItem(householdId)",
        "onUpdateShoppingItem(householdId)",
        "onDeleteShoppingItem(householdId)",
        "listChatMessages(householdId)",
        "onCreateChatMessage(householdId)",
        "listStapleItems(householdId)"
    )
}
