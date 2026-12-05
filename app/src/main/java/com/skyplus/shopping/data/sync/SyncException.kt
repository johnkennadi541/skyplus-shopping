package com.skyplus.shopping.data.sync

/** Anything the sync layer wants to report to the user instead of crashing. */
class SyncException(message: String) : Exception(message)
