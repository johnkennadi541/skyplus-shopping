package com.skyplus.shopping.ui

import com.skyplus.shopping.data.Deal

/**
 * Which deals are worth putting in front of someone who did not ask for them.
 *
 * Plain Kotlin on purpose, like the notification feed: the rule can be read, tested and argued with
 * without a screen. The screen decides how to draw the answer; this decides what the answer is.
 */
object DealHighlights {

    /** Two days. A price is worth a nudge when it is about to stop being true, not before. */
    const val DEFAULT_WINDOW_MILLIS: Long = 48L * 60L * 60L * 1000L

    /**
     * The deals that expire inside [windowMillis], soonest first.
     *
     * Three exclusions, and each one is a decision:
     * - a deal with no expiry is never a highlight, because nothing is about to change
     * - a deal that has already expired is never a highlight, because it is no longer a price
     * - deleted deals are excluded, for the same reason
     *
     * [limit] keeps the strip to one line. A home screen that lists every deal is the deals screen
     * with a different title.
     */
    fun soonExpiring(
        deals: List<Deal>,
        now: Long,
        windowMillis: Long = DEFAULT_WINDOW_MILLIS,
        limit: Int = 1
    ): List<Deal> {
        if (limit <= 0) return emptyList()
        return deals
            .asSequence()
            .filter { !it.isDeleted }
            .filter { it.expiresAt > now }
            .filter { it.expiresAt - now <= windowMillis }
            .sortedBy { it.expiresAt }
            .take(limit)
            .toList()
    }
}
