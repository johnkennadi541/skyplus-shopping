package com.skyplus.shopping.data.sync

/**
 * Decides which copy of a row survives a sync.
 *
 * Pure Kotlin with no Room, no network and no Android, because this is the rule that decides whether
 * somebody's edit disappears — and a rule like that should be testable without a phone.
 *
 * The order of reasoning:
 *
 * 1. **A local row that has never been sent wins by default.** It is the only copy of that change;
 *    taking the remote row would delete it. It goes up on the next push.
 * 2. **Otherwise the newer edit wins**, compared on `updatedAt` — the time the change was made.
 * 3. **A tie is broken by the server's stamp.** Two edits in the same second, or two phones whose
 *    clocks disagree, land here. `serverUpdatedAt` is written by the server itself, so it orders
 *    writes the way the server saw them rather than the way each phone believed.
 *
 * Why the server stamp is not the *primary* comparison: a row that has never been up has no server
 * stamp at all, so it cannot be compared on one. `updatedAt` is always present.
 */
object SyncMerge {

    /** What to do with one row. */
    enum class Decision {
        /** Take the remote copy; it is the newer edit or the only confirmed one. */
        TAKE_REMOTE,

        /** Keep what is on the phone; it is unsent, or strictly newer. */
        KEEP_LOCAL,
    }

    /**
     * @param localExists whether this row is on the phone at all
     * @param localSynced whether the phone's copy has been acknowledged by the server
     * @param localUpdatedAt the device clock at the time of the local edit
     * @param localServerUpdatedAt the server stamp this phone last saw for the row, 0 if never
     * @param remoteUpdatedAt the device clock of the phone that made the remote edit
     * @param remoteServerUpdatedAt the server's stamp for the remote write
     */
    fun decide(
        localExists: Boolean,
        localSynced: Boolean,
        localUpdatedAt: Long,
        localServerUpdatedAt: Long,
        remoteUpdatedAt: Long,
        remoteServerUpdatedAt: Long,
    ): Decision {
        if (!localExists) return Decision.TAKE_REMOTE

        // Never sent: the phone holds the only copy of this change.
        if (!localSynced) {
            // Unless the remote edit is strictly newer AND the server has seen it after our last
            // confirmed write - then the other phone made a later change to a row we had already
            // sent, and our copy is stale rather than precious.
            val remoteIsNewer = remoteUpdatedAt > localUpdatedAt
            val serverSeesRemoteLater =
                remoteServerUpdatedAt > 0 && remoteServerUpdatedAt > localServerUpdatedAt
            return if (remoteIsNewer && serverSeesRemoteLater) {
                Decision.TAKE_REMOTE
            } else {
                Decision.KEEP_LOCAL
            }
        }

        // Already acknowledged: the phone has nothing unsent, so the remote copy is authoritative
        // unless the phone's edit is strictly newer (an edit made after the last push).
        if (localUpdatedAt > remoteUpdatedAt) return Decision.KEEP_LOCAL
        if (remoteUpdatedAt > localUpdatedAt) return Decision.TAKE_REMOTE

        // Same second, or clocks that disagree: the server's order decides.
        return if (remoteServerUpdatedAt >= localServerUpdatedAt) {
            Decision.TAKE_REMOTE
        } else {
            Decision.KEEP_LOCAL
        }
    }

    /**
     * Read receipts are the one field that must survive a merge.
     *
     * A message can be edited on one phone while the other has already read it. Taking the whole
     * remote row would erase the receipt and make a read message look unread again — so the receipt
     * is carried across, first reader kept.
     */
    fun mergedReadBy(localReadBy: String, remoteReadBy: String): String =
        when {
            localReadBy.isBlank() -> remoteReadBy
            remoteReadBy.isBlank() -> localReadBy
            else -> localReadBy
        }
}
