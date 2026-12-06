package com.skyplus.shopping.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [ShoppingItem::class, ChatMessage::class, StapleItem::class],
    version = 4,
    exportSchema = false
)
abstract class ShoppingDatabase : RoomDatabase() {

    abstract fun shoppingItemDao(): ShoppingItemDao

    abstract fun chatMessageDao(): ChatMessageDao

    abstract fun stapleItemDao(): StapleItemDao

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
                    .addMigrations(MIGRATION_3_4)
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { instance = it }
            }
    }
}
