package com.skyplus.shopping.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [ShoppingItem::class, ChatMessage::class, StapleItem::class],
    version = 3,
    exportSchema = false
)
abstract class ShoppingDatabase : RoomDatabase() {

    abstract fun shoppingItemDao(): ShoppingItemDao

    abstract fun chatMessageDao(): ChatMessageDao

    abstract fun stapleItemDao(): StapleItemDao

    companion object {
        private const val DB_NAME = "skyplus-shopping.db"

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
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { instance = it }
            }
    }
}
