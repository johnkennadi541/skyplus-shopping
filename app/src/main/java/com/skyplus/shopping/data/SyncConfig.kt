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
 *        skyplus.sync.region=ap-south-1
 *   3. They reach the app as BuildConfig fields. Nothing is committed.
 *
 * **There is no API key.** It was removed from the build, the client and CI: a shared credential
 * compiled into every installed copy grants access to every household, and a request with no
 * identity must fail rather than borrow one. Sync now requires a Cognito session.
 *
 * While [isCloudEnabled] is false the app is fully offline: every row is written
 * to Room with isSynced = false and the UI says cloud sync is not on yet.
 */
object SyncConfig {

    val endpoint: String = BuildConfig.APPSYNC_ENDPOINT

    /**
     * No API key exists any more.
     *
     * It used to be a `buildConfigField`, which means it was a string in `classes.dex` and could be
     * read out of any installed copy - a shared credential granting access to every household.
     * Removed from the build, from the client and from here, rather than left as a field that can
     * never be filled.
     */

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
