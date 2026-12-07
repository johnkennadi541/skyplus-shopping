package com.skyplus.shopping.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

/**
 * A shared plan: dinner tonight, a film, an outing.
 *
 * The point is not the plan itself but the decision. A household argues about where to eat; this
 * gives the argument somewhere to end. So a plan always has options, and the winner is whichever
 * option most people voted for - not whichever the loudest person wanted.
 */
@Entity(tableName = "plans", indices = [Index("householdId")])
data class Plan(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val householdId: String,
    val title: String,
    val note: String = "",
    /** "open" or "closed". A closed plan is decided and stops accepting votes. */
    val status: String = STATUS_OPEN,
    val createdAt: Long = System.currentTimeMillis(),
    val decidedOptionId: String = "",
    val isSynced: Boolean = false,
) {
    val isOpen: Boolean
        get() = status == STATUS_OPEN

    companion object {
        const val STATUS_OPEN = "open"
        const val STATUS_CLOSED = "closed"
    }
}

/** One thing a group can choose: "Pizza", "Biryani", "Cook at home". */
@Entity(tableName = "plan_options", indices = [Index("planId")])
data class PlanOption(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val planId: String,
    val label: String,
)

/**
 * One person's vote on one plan.
 *
 * Keyed by plan and member rather than by option, so changing your mind replaces your vote instead
 * of adding a second one - which is the difference between a poll and a petition.
 */
@Entity(
    tableName = "plan_votes",
    indices = [Index(value = ["planId", "memberKey"], unique = true)]
)
data class PlanVote(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val planId: String,
    val optionId: String,
    val memberKey: String,
    val votedAt: Long = System.currentTimeMillis(),
)
