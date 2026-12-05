package com.skyplus.shopping.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [ShoppingItem::class],
    version = 2,
    exportSchema = false
)
abstract class ShoppingDatabase : RoomDatabase() {

    abstract fun shoppingItemDao(): ShoppingItemDao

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
                    // Version 1 shipped only as a test debug build, so there is no
                    // user data worth a migration. From version 2 onwards every
                    // schema change gets a real migration.
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { instance = it }
            }
    }
}
