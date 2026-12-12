package com.skyplus.shopping.data

/**
 * The SQL that creates the deals table, in one place.
 *
 * It lives here rather than inline in the migration for one reason: a test has to be able to read
 * the exact string the app runs and compare it with the schema Room generates. A migration whose
 * SQL has drifted from its entity is the classic way a release corrupts a database, and the only
 * defence is comparing the two automatically.
 *
 * `${TABLE_NAME}` is Room's own placeholder. Room's exported schema writes it the same way, so the
 * comparison in DealSchemaTest is like for like.
 */
internal object DealSchema {

    const val TABLE_NAME = "deals"

    const val CREATE_TABLE =
        "CREATE TABLE IF NOT EXISTS `${TABLE_NAME}` (" +
            "`id` TEXT NOT NULL, " +
            "`householdId` TEXT NOT NULL, " +
            "`itemName` TEXT NOT NULL, " +
            "`priceMinor` INTEGER NOT NULL, " +
            "`store` TEXT NOT NULL, " +
            "`note` TEXT NOT NULL, " +
            "`addedBy` TEXT NOT NULL, " +
            "`expiresAt` INTEGER NOT NULL, " +
            "`createdAt` INTEGER NOT NULL, " +
            "`updatedAt` INTEGER NOT NULL, " +
            "`serverUpdatedAt` INTEGER NOT NULL, " +
            "`isDeleted` INTEGER NOT NULL, " +
            "`isSynced` INTEGER NOT NULL, " +
            "PRIMARY KEY(`id`))"

    val CREATE_INDEXES: List<String> = listOf(
        "CREATE INDEX IF NOT EXISTS `index_deals_householdId` ON `${TABLE_NAME}` (`householdId`)",
        "CREATE INDEX IF NOT EXISTS `index_deals_expiresAt` ON `${TABLE_NAME}` (`expiresAt`)",
        "CREATE INDEX IF NOT EXISTS `index_deals_isSynced` ON `${TABLE_NAME}` (`isSynced`)"
    )
}
