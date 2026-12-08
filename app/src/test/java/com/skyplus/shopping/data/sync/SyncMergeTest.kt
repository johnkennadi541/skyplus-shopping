package com.skyplus.shopping.data.sync

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The merge rule decides whether somebody's edit survives a sync, so it gets tested directly rather
 * than through a phone.
 */
class SyncMergeTest {

    private fun decide(
        localExists: Boolean = true,
        localSynced: Boolean = true,
        localUpdatedAt: Long = 1_000,
        localServerUpdatedAt: Long = 500,
        remoteUpdatedAt: Long = 1_000,
        remoteServerUpdatedAt: Long = 500,
    ) = SyncMerge.decide(
        localExists, localSynced, localUpdatedAt, localServerUpdatedAt,
        remoteUpdatedAt, remoteServerUpdatedAt
    )

    @Test
    fun `a row the phone has never seen is taken`() {
        assertEquals(
            SyncMerge.Decision.TAKE_REMOTE,
            decide(localExists = false)
        )
    }

    @Test
    fun `an unsent local edit is kept, even when the remote copy claims to be newer`() {
        // The classic clock-skew case: the other phone's clock is five minutes ahead.
        assertEquals(
            SyncMerge.Decision.KEEP_LOCAL,
            decide(
                localSynced = false,
                localUpdatedAt = 1_000,
                localServerUpdatedAt = 500,
                remoteUpdatedAt = 1_300,
                remoteServerUpdatedAt = 500,
            )
        )
    }

    @Test
    fun `an unsent local edit yields to a later server write`() {
        // We had sent this row before (server stamp 500), the other phone changed it after that
        // (server stamp 900). Our copy is stale, not precious.
        assertEquals(
            SyncMerge.Decision.TAKE_REMOTE,
            decide(
                localSynced = false,
                localUpdatedAt = 1_000,
                localServerUpdatedAt = 500,
                remoteUpdatedAt = 1_200,
                remoteServerUpdatedAt = 900,
            )
        )
    }

    @Test
    fun `a strictly newer local edit on a synced row is kept`() {
        assertEquals(
            SyncMerge.Decision.KEEP_LOCAL,
            decide(localUpdatedAt = 2_000, remoteUpdatedAt = 1_000)
        )
    }

    @Test
    fun `a strictly newer remote edit wins`() {
        assertEquals(
            SyncMerge.Decision.TAKE_REMOTE,
            decide(localUpdatedAt = 1_000, remoteUpdatedAt = 2_000)
        )
    }

    @Test
    fun `an exact tie is broken by the server stamp, remote later`() {
        assertEquals(
            SyncMerge.Decision.TAKE_REMOTE,
            decide(
                localUpdatedAt = 1_000,
                localServerUpdatedAt = 500,
                remoteUpdatedAt = 1_000,
                remoteServerUpdatedAt = 700,
            )
        )
    }

    @Test
    fun `an exact tie is broken by the server stamp, local later`() {
        assertEquals(
            SyncMerge.Decision.KEEP_LOCAL,
            decide(
                localUpdatedAt = 1_000,
                localServerUpdatedAt = 900,
                remoteUpdatedAt = 1_000,
                remoteServerUpdatedAt = 700,
            )
        )
    }

    @Test
    fun `two rows that have never been up tie on zero stamps and the remote is taken`() {
        // Both stamps are 0, so the comparison falls through to "remote", which is the safe choice:
        // an unconfirmed remote row is still a row somebody made.
        assertEquals(
            SyncMerge.Decision.TAKE_REMOTE,
            decide(
                localUpdatedAt = 1_000,
                localServerUpdatedAt = 0,
                remoteUpdatedAt = 1_000,
                remoteServerUpdatedAt = 0,
            )
        )
    }

    @Test
    fun `a receipt survives a merge that takes the remote row`() {
        assertEquals("John", SyncMerge.mergedReadBy("John", ""))
        assertEquals("Priya", SyncMerge.mergedReadBy("", "Priya"))
        assertEquals("John", SyncMerge.mergedReadBy("John", "Priya"))
        assertEquals("", SyncMerge.mergedReadBy("", ""))
    }
}
