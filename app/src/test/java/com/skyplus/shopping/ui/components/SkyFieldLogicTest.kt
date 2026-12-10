package com.skyplus.shopping.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pins the line-limit rule that the `OutlinedTextField` migration depends on.
 *
 * Two separate hazards are covered here.
 *
 * **The collapse.** `OutlinedTextField` defaults `singleLine` to **false**, and [SkyField] defaults it
 * to **true**. A field that relied on the old default - the bulk-import box at `ListScreen.kt:877` and
 * the options field at `PlansScreen.kt:189` - would silently become one line.
 *
 * **The crash.** Compose does not clamp invalid line limits, it throws. `validateMinMaxLines` in the
 * foundation text module asserts `minLines > 0 && maxLines > 0` and `minLines <= maxLines`, and
 * `TextDelegate` repeats the same checks on construction. `SkyField` used to default `maxLines` to 1
 * while Material defaults it to `if (singleLine) 1 else Int.MAX_VALUE`, so `PlansScreen.kt:189` -
 * which sets `minLines = 3` and no maximum - would have produced `3..1` and thrown
 * `IllegalArgumentException` the moment the dialog opened.
 *
 * [resolveLineLimits] is the single place both are handled, so these tests assert it directly rather
 * than through a composition. Pure JVM: no Compose runtime, no Robolectric, no device, no new
 * dependency - the same technique `skyCardSurfaceFor` and `motionDurationOrZero` use.
 */
class SkyFieldLogicTest {

    // ---- The collapse: single-line fields ------------------------------------------------

    @Test
    fun `a single line field is one line whatever the caller asks for`() {
        assertEquals(
            "minLines must be forced to 1",
            LineLimits(minLines = 1, maxLines = 1),
            resolveLineLimits(singleLine = true, minLines = 5, maxLines = 10)
        )
    }

    @Test
    fun `a single line field with the defaults stays one line`() {
        // Every single-line form field in the app passes no line limits at all.
        assertEquals(
            LineLimits(minLines = 1, maxLines = 1),
            resolveLineLimits(singleLine = true, minLines = 1, maxLines = Int.MAX_VALUE)
        )
    }

    // ---- The real call sites --------------------------------------------------------------

    @Test
    fun `the bulk import box keeps its five to ten lines`() {
        // ListScreen.kt:877 - minLines 5, maxLines 10, no singleLine, so multiline by the old default.
        assertEquals(
            LineLimits(minLines = 5, maxLines = 10),
            resolveLineLimits(singleLine = false, minLines = 5, maxLines = 10)
        )
    }

    @Test
    fun `the plans options field keeps its three line minimum and stays uncapped`() {
        // PlansScreen.kt:189 - minLines 3 and no maxLines. With the default now Int.MAX_VALUE this
        // matches what an OutlinedTextField does today: grow with the content.
        assertEquals(
            LineLimits(minLines = 3, maxLines = Int.MAX_VALUE),
            resolveLineLimits(singleLine = false, minLines = 3, maxLines = Int.MAX_VALUE)
        )
    }

    @Test
    fun `the item note field keeps its three line ceiling`() {
        // ItemEditorDialog.kt:392 - explicit singleLine = false with maxLines 3.
        assertEquals(
            LineLimits(minLines = 1, maxLines = 3),
            resolveLineLimits(singleLine = false, minLines = 1, maxLines = 3)
        )
    }

    @Test
    fun `the chat composer keeps its four lines`() {
        // ChatScreen.kt:488 - singleLine = false, maxLines 4, minLines left at its default.
        assertEquals(
            LineLimits(minLines = 1, maxLines = 4),
            resolveLineLimits(singleLine = false, minLines = 1, maxLines = 4)
        )
    }

    @Test
    fun `a multiline field may still be exactly one line`() {
        // Not a contradiction: singleLine false means "the caller decides", not "more than one".
        assertEquals(
            LineLimits(minLines = 1, maxLines = 1),
            resolveLineLimits(singleLine = false, minLines = 1, maxLines = 1)
        )
    }

    // ---- Invalid values: every one of these would throw inside Material ---------------------

    @Test
    fun `a zero minimum is raised to one`() {
        // Material asserts minLines > 0 with "no minLines". Zero is invalid, not meaningful.
        assertEquals(
            LineLimits(minLines = 1, maxLines = 10),
            resolveLineLimits(singleLine = false, minLines = 0, maxLines = 10)
        )
    }

    @Test
    fun `a negative minimum is raised to one`() {
        assertEquals(
            LineLimits(minLines = 1, maxLines = 4),
            resolveLineLimits(singleLine = false, minLines = -2, maxLines = 4)
        )
    }

    @Test
    fun `a zero maximum is raised to the minimum`() {
        assertEquals(
            LineLimits(minLines = 1, maxLines = 1),
            resolveLineLimits(singleLine = false, minLines = 1, maxLines = 0)
        )
    }

    @Test
    fun `a maximum below the minimum is raised to the minimum`() {
        // The exact combination PlansScreen.kt:189 would have produced before this rule existed.
        // Material's message would have been "minLines 3 must be less than or equal to maxLines 1".
        assertEquals(
            "the caller's stated minimum must survive",
            LineLimits(minLines = 3, maxLines = 3),
            resolveLineLimits(singleLine = false, minLines = 3, maxLines = 1)
        )
    }

    @Test
    fun `a deeply negative maximum is raised to the minimum`() {
        assertEquals(
            LineLimits(minLines = 2, maxLines = 2),
            resolveLineLimits(singleLine = false, minLines = 2, maxLines = Int.MIN_VALUE)
        )
    }

    // ---- The invariant Material actually requires -------------------------------------------

    @Test
    fun `every combination produces limits Material will accept`() {
        // Material's own contract, from validateMinMaxLines: minLines > 0, maxLines > 0,
        // minLines <= maxLines. If this ever fails, a field will throw instead of drawing.
        val values = listOf(Int.MIN_VALUE, -5, -1, 0, 1, 2, 3, 5, 10, Int.MAX_VALUE)
        for (singleLine in listOf(true, false)) {
            for (minLines in values) {
                for (maxLines in values) {
                    val limits = resolveLineLimits(singleLine, minLines, maxLines)
                    val where = "singleLine=$singleLine minLines=$minLines maxLines=$maxLines -> $limits"
                    assertTrue("minLines must be > 0: $where", limits.minLines > 0)
                    assertTrue("maxLines must be > 0: $where", limits.maxLines > 0)
                    assertTrue("minLines must be <= maxLines: $where", limits.minLines <= limits.maxLines)
                }
            }
        }
    }
}
