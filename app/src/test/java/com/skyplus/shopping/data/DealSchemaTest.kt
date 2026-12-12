package com.skyplus.shopping.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Guards the one change in this project that can destroy a user's data.
 *
 * A Room migration is hand-written SQL, and Room only discovers it is wrong when an existing user
 * opens the app after an update. The cheapest way to catch that before it ships is to compare the
 * SQL the app runs with the schema Room generated from the entity, which the build exports to
 * app/schemas. These tests need no device, no emulator and no extra dependency.
 *
 * What this does not do: it does not open a real version 10 database and migrate it. That needs
 * room-testing and Robolectric, and it is a separate decision because it adds two test dependencies.
 */
class DealSchemaTest {

    private val schema: String by lazy {
        val candidates = listOf(
            File("schemas/com.skyplus.shopping.data.ShoppingDatabase/11.json"),
            File("app/schemas/com.skyplus.shopping.data.ShoppingDatabase/11.json")
        )
        val file = candidates.firstOrNull { it.exists() }
            ?: error(
                "Room's exported schema is missing. Run :app:compileDebugKotlin first — the build " +
                    "writes it to app/schemas. Candidates tried: " +
                    candidates.joinToString { it.absolutePath }
            )
        file.readText()
    }

    /**
     * Pulls one `"createSql": "…"` value out of the exported JSON, nearest the given name.
     *
     * Room writes the schema pretty-printed, with a space after the colon, so the search has to
     * tolerate that spacing rather than assume compact JSON.
     */
    private fun createSqlFor(anchor: String): String {
        val from = schema.indexOf("\"$anchor\"")
        assertTrue("'$anchor' is not in the exported schema", from >= 0)
        val key = "\"createSql\":"
        val keyStart = schema.indexOf(key, from)
        assertTrue("no createSql after '$anchor'", keyStart >= 0)
        // Skip the colon, any spaces, then the opening quote.
        var cursor = keyStart + key.length
        while (cursor < schema.length && schema[cursor].isWhitespace()) cursor++
        assertTrue("createSql is not a string after '$anchor'", schema.getOrNull(cursor) == '"')
        val valueStart = cursor + 1
        val valueEnd = schema.indexOf("\"", valueStart)
        assertTrue("unterminated createSql after '$anchor'", valueEnd > valueStart)
        return schema.substring(valueStart, valueEnd)
    }

    @Test
    fun `the migration creates exactly the table Room expects`() {
        val expected = createSqlFor("deals")

        assertEquals(
            "The hand-written CREATE TABLE has drifted from the entity. Room will fail this " +
                "migration on a real device.",
            normalise(expected),
            normalise(DealSchema.CREATE_TABLE)
        )
    }

    @Test
    fun `the migration creates exactly the indexes Room expects`() {
        DealSchema.CREATE_INDEXES.forEach { indexSql ->
            val indexName = Regex("`(index_deals_[A-Za-z]+)`").find(indexSql)?.groupValues?.get(1)
                ?: error("index name not found in: $indexSql")
            val expected = createSqlFor(indexName)
            assertEquals(
                "Index $indexName has drifted from the entity.",
                normalise(expected),
                normalise(indexSql)
            )
        }
    }

    @Test
    fun `every column in the entity is in the migration`() {
        val expected = createSqlFor("deals")
        val columns = Regex("`([A-Za-z][A-Za-z0-9]*)` (TEXT|INTEGER|REAL|BLOB)")
            .findAll(expected)
            .map { it.groupValues[1] }
            .toList()

        assertEquals(
            "Expected the entity's thirteen columns; if this changed, the entity changed.",
            listOf(
                "id", "householdId", "itemName", "priceMinor", "store", "note", "addedBy",
                "expiresAt", "createdAt", "updatedAt", "serverUpdatedAt", "isDeleted", "isSynced"
            ),
            columns
        )
        columns.forEach { column ->
            assertTrue(
                "column $column is missing from the migration SQL",
                DealSchema.CREATE_TABLE.contains("`$column`")
            )
        }
    }

    @Test
    fun `the migration is additive only`() {
        // A migration that drops, alters or rewrites anything is a migration that can lose data.
        // This test exists so that a future "quick fix" here fails loudly instead of quietly.
        val forbidden = listOf("DROP ", "ALTER ", "DELETE FROM", "UPDATE ", "TRUNCATE")
        val allSql = (listOf(DealSchema.CREATE_TABLE) + DealSchema.CREATE_INDEXES)
            .joinToString(" ")
            .uppercase()

        forbidden.forEach { word ->
            assertFalse(
                "The deals migration contains '$word'. Additive migrations only.",
                allSql.contains(word)
            )
        }
    }

    private fun normalise(sql: String): String =
        sql.replace("${'$'}{TABLE_NAME}", DealSchema.TABLE_NAME)
            .replace(Regex("\\s+"), " ")
            .trim()
}
