package com.skyplus.shopping.data.sync

sealed interface SyncResult {

    data class Success(
        val pushed: Int,
        val pulled: Int,
        val at: Long = System.currentTimeMillis()
    ) : SyncResult

    data class Failure(val message: String) : SyncResult

    data object NotConfigured : SyncResult
}
