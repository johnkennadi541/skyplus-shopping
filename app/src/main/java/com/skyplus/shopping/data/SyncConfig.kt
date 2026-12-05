package com.skyplus.shopping.data

/**
 * Cloud sync switch.
 *
 * The real-time layer is AWS AppSync + DynamoDB. Until that backend exists the
 * app runs offline-first: every change is written to Room and left marked
 * unsynced, ready to be pushed the moment an endpoint is configured here.
 */
object SyncConfig {

    /** Fill in with the AppSync endpoint when the AWS backend is created. */
    const val APPSYNC_ENDPOINT: String? = null

    const val REGION = "ap-south-1"

    val isCloudEnabled: Boolean
        get() = !APPSYNC_ENDPOINT.isNullOrBlank()
}
