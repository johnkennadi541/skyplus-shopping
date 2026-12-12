package com.skyplus.shopping.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        ShoppingItem::class,
        ChatMessage::class,
        StapleItem::class,
        HouseholdMember::class,
        Expense::class,
        ExpenseShare::class,
        Plan::class,
        PlanOption::class,
        PlanVote::class,
        Deal::class
    ],
    version = 11,
    // Exporting is what makes a migration testable at all: without a schema on disk there is
    // nothing to compare a hand-written migration against, and no way to build an old database.
    exportSchema = true
)
abstract class ShoppingDatabase : RoomDatabase() {

    abstract fun shoppingItemDao(): ShoppingItemDao

    abstract fun chatMessageDao(): ChatMessageDao

    abstract fun stapleItemDao(): StapleItemDao

    abstract fun householdMemberDao(): HouseholdMemberDao

    abstract fun expenseDao(): ExpenseDao

    abstract fun planDao(): PlanDao

    abstract fun dealDao(): DealDao

    companion object {
        private const val DB_NAME = "skyplus-shopping.db"

        /**
         * Adds the two columns the message ticks need.
         *
         * Additive only, with defaults, so every existing message keeps its place and its meaning:
         * an old message is treated as sent-but-unread, which is the truth as far as this app knows.
         *
         * The destructive fallback stays for now because this is still pre-release and a v2 database
         * has no migration path; it must be removed before the first Play release.
         */
        /**
         * Adds the members table.
         *
         * Purely additive: a new table, nothing altered, so every existing household keeps working
         * and simply has no members recorded until someone opens the app and is added.
         */
        /**
         * Adds shared expenses and their shares.
         *
         * Additive: two new tables, nothing altered. A household that never records an expense keeps
         * working exactly as before, and the balances screen simply has nothing to show.
         */
        /**
         * Adds plans, their options and the votes on them.
         *
         * Additive: three new tables, nothing altered. A household that never makes a plan sees
         * nothing different.
         */
        /**
         * Adds the server's own revision stamp to the three synced tables.
         *
         * Additive, and every existing row starts at 0 - which reads correctly as "the server has
         * never confirmed this row", because until now it never had a way to say so.
         */
        /**
         * Adds the media columns to chat. All additive and all defaulted, so every existing message
         * stays a plain text message.
         */
        /**
         * Gives every item a list. Existing rows land in the default list, which is exactly what
         * they were already in - nobody has to choose anything or lose anything.
         */
        /**
         * Adds the deals table.
         *
         * Additive: one new table and its three indexes, nothing altered, so every existing row in
         * every other table is untouched. A household that never records a deal simply has an empty
         * table.
         */
        internal val MIGRATION_10_11: Migration = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(DealSchema.CREATE_TABLE)
                DealSchema.CREATE_INDEXES.forEach { db.execSQL(it) }
            }
        }

        private val MIGRATION_9_10: Migration =
            object : Migration(9, 10) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        "ALTER TABLE `shopping_items` ADD COLUMN `listId` TEXT NOT NULL DEFAULT 'default'"
                    )
                }
            }

        private val MIGRATION_8_9: Migration =
            object : Migration(8, 9) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL("ALTER TABLE `chat_messages` ADD COLUMN `mediaType` TEXT NOT NULL DEFAULT ''")
                    db.execSQL("ALTER TABLE `chat_messages` ADD COLUMN `mediaUrl` TEXT NOT NULL DEFAULT ''")
                    db.execSQL("ALTER TABLE `chat_messages` ADD COLUMN `thumbnailUrl` TEXT NOT NULL DEFAULT ''")
                    db.execSQL("ALTER TABLE `chat_messages` ADD COLUMN `mediaName` TEXT NOT NULL DEFAULT ''")
                    db.execSQL("ALTER TABLE `chat_messages` ADD COLUMN `mediaMimeType` TEXT NOT NULL DEFAULT ''")
                    db.execSQL("ALTER TABLE `chat_messages` ADD COLUMN `mediaSize` INTEGER NOT NULL DEFAULT 0")
                    db.execSQL("ALTER TABLE `chat_messages` ADD COLUMN `durationMs` INTEGER NOT NULL DEFAULT 0")
                }
            }

        private val MIGRATION_7_8: Migration =
            object : Migration(7, 8) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    listOf("shopping_items", "staple_items", "chat_messages").forEach { table ->
                        db.execSQL(
                            "ALTER TABLE `$table` ADD COLUMN `serverUpdatedAt` INTEGER NOT NULL DEFAULT 0"
                        )
                    }
                }
            }

        private val MIGRATION_6_7: Migration =
            object : Migration(6, 7) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `plans` (
                          `id` TEXT NOT NULL,
                          `householdId` TEXT NOT NULL,
                          `title` TEXT NOT NULL,
                          `note` TEXT NOT NULL,
                          `status` TEXT NOT NULL,
                          `createdAt` INTEGER NOT NULL,
                          `decidedOptionId` TEXT NOT NULL,
                          `isSynced` INTEGER NOT NULL,
                          PRIMARY KEY(`id`)
                        )
                        """.trimIndent()
                    )
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_plans_householdId` ON `plans` (`householdId`)")
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `plan_options` (
                          `id` TEXT NOT NULL,
                          `planId` TEXT NOT NULL,
                          `label` TEXT NOT NULL,
                          PRIMARY KEY(`id`)
                        )
                        """.trimIndent()
                    )
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_plan_options_planId` ON `plan_options` (`planId`)")
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `plan_votes` (
                          `id` TEXT NOT NULL,
                          `planId` TEXT NOT NULL,
                          `optionId` TEXT NOT NULL,
                          `memberKey` TEXT NOT NULL,
                          `votedAt` INTEGER NOT NULL,
                          PRIMARY KEY(`id`)
                        )
                        """.trimIndent()
                    )
                    db.execSQL(
                        "CREATE UNIQUE INDEX IF NOT EXISTS `index_plan_votes_planId_memberKey` " +
                            "ON `plan_votes` (`planId`, `memberKey`)"
                    )
                }
            }

        private val MIGRATION_5_6: Migration =
            object : Migration(5, 6) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `expenses` (
                          `id` TEXT NOT NULL,
                          `householdId` TEXT NOT NULL,
                          `description` TEXT NOT NULL,
                          `amountMinor` INTEGER NOT NULL,
                          `paidBy` TEXT NOT NULL,
                          `splitMode` TEXT NOT NULL,
                          `receiptNote` TEXT NOT NULL,
                          `spentAt` INTEGER NOT NULL,
                          `isSynced` INTEGER NOT NULL,
                          PRIMARY KEY(`id`)
                        )
                        """.trimIndent()
                    )
                    db.execSQL(
                        "CREATE INDEX IF NOT EXISTS `index_expenses_householdId` ON `expenses` (`householdId`)"
                    )
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `expense_shares` (
                          `id` TEXT NOT NULL,
                          `expenseId` TEXT NOT NULL,
                          `memberKey` TEXT NOT NULL,
                          `shareMinor` INTEGER NOT NULL,
                          PRIMARY KEY(`id`)
                        )
                        """.trimIndent()
                    )
                    db.execSQL(
                        "CREATE INDEX IF NOT EXISTS `index_expense_shares_expenseId` " +
                            "ON `expense_shares` (`expenseId`)"
                    )
                    db.execSQL(
                        "CREATE INDEX IF NOT EXISTS `index_expense_shares_memberKey` " +
                            "ON `expense_shares` (`memberKey`)"
                    )
                }
            }

        private val MIGRATION_4_5: Migration =
            object : Migration(4, 5) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `household_members` (
                          `id` TEXT NOT NULL,
                          `householdId` TEXT NOT NULL,
                          `memberKey` TEXT NOT NULL,
                          `displayName` TEXT NOT NULL,
                          `role` TEXT NOT NULL,
                          `accountId` TEXT NOT NULL,
                          `joinedAt` INTEGER NOT NULL,
                          `isSynced` INTEGER NOT NULL,
                          PRIMARY KEY(`id`)
                        )
                        """.trimIndent()
                    )
                    db.execSQL(
                        "CREATE UNIQUE INDEX IF NOT EXISTS " +
                            "`index_household_members_householdId_memberKey` " +
                            "ON `household_members` (`householdId`, `memberKey`)"
                    )
                }
            }

        private val MIGRATION_3_4: Migration =
            object : Migration(3, 4) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        "ALTER TABLE chat_messages ADD COLUMN readBy TEXT NOT NULL DEFAULT ''"
                    )
                    db.execSQL(
                        "ALTER TABLE chat_messages ADD COLUMN isFailed INTEGER NOT NULL DEFAULT 0"
                    )
                }
            }

        @Volatile
        private var instance: ShoppingDatabase? = null

        fun get(context: Context): ShoppingDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    ShoppingDatabase::class.java,
                    DB_NAME
                )
                    // Pre-release only: no real user data exists yet, so a schema
                    // change wipes and rebuilds. The first Play Store release must
                    // replace this with written migrations.
                    .addMigrations(
                        MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8,
                        MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11
                    )
                    // No destructive fallback: it is what deletes a database when a migration
                    // fails, and it existed only because an early version had no path. Every
                    // version from 3 up now has one, and the 10 to 11 migration is covered by
                    // DealMigrationTest, which migrates a real version 10 database and asserts
                    // every row survived. An unhandled old version should crash loudly, not erase
                    // a shopping list.
                    .build()
                    .also { instance = it }
            }
    }
}
