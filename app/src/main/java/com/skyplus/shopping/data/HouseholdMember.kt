package com.skyplus.shopping.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

/**
 * One person in a household.
 *
 * Until now a household was two people implied by a shared code — the app never knew who they
 * were. This is the table that makes four roommates possible: one household, many members, each
 * with a name, a role and the account they belong to.
 *
 * The list and the chat stay keyed by `householdId`, so this is additive: nothing that already
 * works has to be rewritten to gain members.
 */
@Entity(
    tableName = "household_members",
    indices = [Index(value = ["householdId", "memberKey"], unique = true)]
)
data class HouseholdMember(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val householdId: String,
    /**
     * Who this is, in a stable form: the Cognito subject when the member has an account, otherwise
     * the name in lower case. The unique index stops the same person being added twice by a QR
     * scanned twice.
     */
    val memberKey: String,
    val displayName: String,
    val role: String = ROLE_MEMBER,
    /** The account behind the member, empty for someone who joined with only a code. */
    val accountId: String = "",
    val joinedAt: Long = System.currentTimeMillis(),
    val isSynced: Boolean = false
) {
    val isOwner: Boolean
        get() = role == ROLE_OWNER

    companion object {
        const val ROLE_OWNER = "owner"
        const val ROLE_MEMBER = "member"

        /**
         * The key for a member: their account when they have one, otherwise their name.
         *
         * Names collide and subjects do not, so an account always wins. Someone without an account
         * is identified by their name, which is the best the app can honestly do.
         */
        fun keyFor(accountId: String, displayName: String): String =
            if (accountId.isNotBlank()) "sub:$accountId"
            else "name:" + displayName.trim().lowercase()
    }
}
