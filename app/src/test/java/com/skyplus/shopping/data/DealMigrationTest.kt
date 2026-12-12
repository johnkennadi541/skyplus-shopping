package com.skyplus.shopping.data

import androidx.room.testing.MigrationTestHelper
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Proves the one thing the schema-drift tests cannot: that a real version 10 database, with real
 * rows in it, survives the migration to 11.
 *
 * This is the test that stands between a typo and someone losing their shopping list, and it is the
 * reason the two test-only dependencies exist. Nothing here is packaged into the app.
 *
 * The helper builds the version 10 database from the schema Room exported into app/schemas, which
 * the build wires in as test assets. Both 10.json and 11.json are committed for that reason.
 */
@RunWith(RobolectricTestRunner::class)
class DealMigrationTest {

    private companion object {
        const val DB_NAME = "deal-migration-test.db"
    }

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        ShoppingDatabase::class.java
    )

    @Test
    fun `migrating 10 to 11 keeps every existing row`() {
        // A version 10 database with one row in each of three tables - the three that carry the
        // household's actual work: what to buy, what was said, what was decided.
        helper.createDatabase(DB_NAME, 10).use { db ->
            db.execSQL(
                "INSERT INTO shopping_items " +
                    "(id, name, quantity, unit, category, note, priority, estimatedPrice, " +
                    "isPurchased, addedBy, checkedBy, householdId, createdAt, updatedAt, " +
                    "serverUpdatedAt, listId, isDeleted, isSynced) " +
                    "VALUES ('item-1', 'Onions', 2.0, 'kg', 'vegetables', 'the small ones', " +
                    "'today', 40.0, 0, 'John', '', 'house-1', 1000, 1000, 0, 'default', 0, 0)"
            )
            db.execSQL(
                "INSERT INTO chat_messages " +
                    "(id, householdId, senderName, text, linkedItemId, linkedItemName, isStatus, " +
                    "createdAt, isSynced, serverUpdatedAt, mediaType, mediaUrl, thumbnailUrl, " +
                    "mediaName, mediaMimeType, mediaSize, durationMs, isDeleted, readBy, isFailed) " +
                    "VALUES ('msg-1', 'house-1', 'Meena', 'Got the onions', '', '', 0, " +
                    "2000, 0, 0, '', '', '', '', '', 0, 0, 0, '', 0)"
            )
            db.execSQL(
                "INSERT INTO plans " +
                    "(id, householdId, title, note, status, createdAt, decidedOptionId, isSynced) " +
                    "VALUES ('plan-1', 'house-1', 'Sunday shopping', '', 'open', 3000, '', 0)"
            )
        }

        val migrated = helper.runMigrationsAndValidate(
            DB_NAME,
            11,
            true,
            ShoppingDatabase.MIGRATION_10_11
        )

        // The item, with the fields that matter, still exactly as it was.
        migrated.query("SELECT name, quantity, note, addedBy FROM shopping_items WHERE id = 'item-1'")
            .use { cursor ->
                assertTrue("the shopping item did not survive the migration", cursor.moveToFirst())
                assertEquals("Onions", cursor.getString(0))
                assertEquals(2.0, cursor.getDouble(1), 0.0)
                assertEquals("the small ones", cursor.getString(2))
                assertEquals("John", cursor.getString(3))
            }

        // The message, unchanged.
        migrated.query("SELECT text FROM chat_messages WHERE id = 'msg-1'").use { cursor ->
            assertTrue("the chat message did not survive", cursor.moveToFirst())
            assertEquals("Got the onions", cursor.getString(0))
        }

        // The plan, unchanged.
        migrated.query("SELECT title, status FROM plans WHERE id = 'plan-1'").use { cursor ->
            assertTrue("the plan did not survive", cursor.moveToFirst())
            assertEquals("Sunday shopping", cursor.getString(0))
            assertEquals("open", cursor.getString(1))
        }

        // And the new table exists, and starts empty rather than pretending to have history.
        migrated.query("SELECT COUNT(*) FROM deals").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("the new table should start empty", 0, cursor.getInt(0))
        }

        migrated.close()
    }

    @Test
    fun `a deal written after the migration round-trips`() {
        helper.createDatabase(DB_NAME + "-write", 10).close()

        val migrated = helper.runMigrationsAndValidate(
            DB_NAME + "-write",
            11,
            true,
            ShoppingDatabase.MIGRATION_10_11
        )

        migrated.execSQL(
            "INSERT INTO deals " +
                "(id, householdId, itemName, priceMinor, store, note, addedBy, expiresAt, " +
                "createdAt, updatedAt, serverUpdatedAt, isDeleted, isSynced) " +
                "VALUES ('deal-1', 'house-1', 'Onions', 2800, 'Big Basket', '', 'John', 0, " +
                "4000, 4000, 0, 0, 0)"
        )

        migrated.query("SELECT itemName, priceMinor, store FROM deals WHERE id = 'deal-1'")
            .use { cursor ->
                assertTrue("the new table cannot hold a deal", cursor.moveToFirst())
                assertEquals("Onions", cursor.getString(0))
                assertEquals(2800L, cursor.getLong(1))
                assertEquals("Big Basket", cursor.getString(2))
            }

        migrated.close()
    }
}
