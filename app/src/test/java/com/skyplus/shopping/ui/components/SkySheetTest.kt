package com.skyplus.shopping.ui.components

import androidx.activity.ComponentActivity
import androidx.activity.ComponentDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.skyplus.shopping.data.HouseholdMember
import com.skyplus.shopping.ui.screens.ExpenseDialog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog

/**
 * The eight UI tests for N09 Option B, running on the JVM.
 *
 * These were written as instrumentation tests and now run under Robolectric, for one reason: the CI
 * in this repository runs `:app:testDebugUnitTest` and nothing else. An `androidTest` file would
 * need an emulator, a `connectedAndroidTest` job and about ten minutes per run; the same assertions
 * under Robolectric are part of the suite that already runs on every push.
 *
 * What that costs is honesty about what is being tested. Robolectric composes the real sheet, in a
 * real window, with the real semantics tree - so tags, text, enabled state and dismissal are the
 * genuine article. A rendered pixel is the one thing that needs Robolectric's native graphics, and
 * that is exactly one test below, marked.
 *
 * `sdk = [33]` matches the other Robolectric tests in this repository.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [33], qualifiers = "w411dp-h891dp")
class SkySheetTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    /**
     * A sheet animates up from the bottom of the window, so its content does not exist at the moment
     * `setContent` returns. Every test waits for the sheet's tag instead of assuming it is there -
     * `waitForIdle` alone is not a guarantee about a window that is still opening.
     */
    private fun awaitSheet(tag: String) {
        rule.waitUntil(timeoutMillis = 10_000) {
            rule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
        }
        rule.waitForIdle()
    }

    // 1 -------------------------------------------------------------------------------------------
    @Test
    fun defaultHeaderAndStableTestTag() {
        rule.setContent {
            SkySheet(title = "Attach", onDismissRequest = {}) {
                Text("sheet body")
            }
        }

        awaitSheet("sky_sheet")

        rule.onNodeWithTag("sky_sheet").assertIsDisplayed()
        rule.onNodeWithText("Attach").assertIsDisplayed()
        rule.onNodeWithText("sheet body").assertIsDisplayed()
    }

    // 2 -------------------------------------------------------------------------------------------
    @Test
    fun customHeaderReplacesTheDefaultTitle() {
        rule.setContent {
            SkySheet(
                title = "Default title",
                onDismissRequest = {},
                header = { Text("Custom header") },
            ) {
                Text("sheet body")
            }
        }

        awaitSheet("sky_sheet")

        rule.onNodeWithText("Custom header").assertIsDisplayed()
        // The point of the header slot: one heading on screen, not two.
        rule.onNodeWithText("Default title").assertDoesNotExist()
    }

    // 3 -------------------------------------------------------------------------------------------
    @Test
    fun backDismissesTheSheet() {
        var dismissed = false
        rule.setContent {
            SkySheet(title = "Dismiss me", onDismissRequest = { dismissed = true }) {
                Text("sheet body")
            }
        }

        awaitSheet("sky_sheet")

        // The sheet lives in its own window, so back is dispatched to that window's dispatcher, not
        // the activity's. Robolectric exposes the window it just created.
        val dialog = ShadowDialog.getLatestDialog()
        assertTrue("the sheet should own a dialog window", dialog is ComponentDialog)
        rule.runOnUiThread {
            (dialog as ComponentDialog).onBackPressedDispatcher.onBackPressed()
        }
        rule.waitForIdle()

        assertTrue("back should have asked the sheet to dismiss", dismissed)
    }

    // 4 -------------------------------------------------------------------------------------------
    @Test
    fun contentKeepsItsAccessibilitySemantics() {
        rule.setContent {
            SkySheet(title = "Heading", onDismissRequest = {}) {
                Button(onClick = {}) { Text("Confirm") }
            }
        }

        awaitSheet("sky_sheet")

        // The title is a heading, so TalkBack's heading navigation can reach it.
        rule.onNode(
            SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading) and hasText("Heading")
        ).assertExists()
        // And the content inside the sheet is still a real, clickable control - the sheet must not
        // swallow its children's semantics.
        rule.onNodeWithText("Confirm")
            .assertIsDisplayed()
            .assertHasClickAction()
    }

    // 5 -------------------------------------------------------------------------------------------
    @Test
    fun customTestTagReplacesTheDefault() {
        rule.setContent {
            SkySheet(
                title = "Tagged",
                onDismissRequest = {},
                testTag = "custom_sheet_tag",
            ) {
                Text("sheet body")
            }
        }

        awaitSheet("custom_sheet_tag")

        rule.onNodeWithTag("custom_sheet_tag").assertIsDisplayed()
        // A stable default that a caller can replace: two sheets in one composition cannot collide.
        rule.onAllNodesWithTag("sky_sheet").assertCountEquals(0)
    }

    // 6 -------------------------------------------------------------------------------------------
    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun customContainerColourIsDrawnOnTheSheet() {
        val fill = Color(0xFF123456)
        rule.setContent {
            SkySheet(title = "Coloured", onDismissRequest = {}, containerColor = fill) {
                Text("sheet body")
            }
        }

        awaitSheet("sky_sheet")

        // captureToImage() first waits for the composition to be idle, and a ModalBottomSheet in a
        // dialog window never reports idle under Robolectric's native graphics - that wait is what
        // timed out on CI. Stopping the clock first captures what is on screen instead of waiting
        // for a frame that never arrives.
        //
        // The clock's own setting is saved and put back rather than assumed to be `true`: this test
        // must leave the clock exactly as it found it, and `finally` guarantees that even when the
        // capture throws.
        val previousAutoAdvance = rule.mainClock.autoAdvance
        val pixels = try {
            rule.mainClock.autoAdvance = false
            rule.mainClock.advanceTimeByFrame()
            rule.onNodeWithTag("sky_sheet").captureToImage().toPixelMap()
        } finally {
            rule.mainClock.autoAdvance = previousAutoAdvance
        }
        var matching = 0
        var sampled = 0
        // Sampled on a grid rather than at one coordinate: the sheet's fill is behind a title and a
        // drag handle, so a single point is a coin toss. A fifth of the sheet being the requested
        // colour is proof the parameter reached the surface.
        for (x in 0 until pixels.width step 7) {
            for (y in 0 until pixels.height step 7) {
                sampled++
                if (pixels[x, y] == fill) matching++
            }
        }
        assertTrue(
            "expected the sheet fill to be $fill, but only $matching of $sampled sampled " +
                "pixels matched",
            sampled > 0 && matching * 5 > sampled,
        )
    }

    // 7 -------------------------------------------------------------------------------------------
    @Test
    fun expenseSaveNeedsADescriptionAndAPositiveAmount() {
        rule.setContent {
            ExpenseDialog(members = twoMembers(), onDismiss = {}, onConfirm = { _, _, _, _, _ -> })
        }

        awaitSheet("expense_sheet")
        rule.onNodeWithTag("expense_save").assertIsNotEnabled()

        rule.onNodeWithTag("expense_description").performTextInput("Groceries")
        rule.onNodeWithTag("expense_save").assertIsNotEnabled()

        // Zero is not a positive amount: the paise value must be greater than nothing.
        rule.onNodeWithTag("expense_amount").performTextInput("0")
        rule.onNodeWithTag("expense_save").assertIsNotEnabled()

        rule.onNodeWithTag("expense_amount").performTextReplacement("250")
        rule.onNodeWithTag("expense_save").assertIsEnabled()
    }

    // 8 -------------------------------------------------------------------------------------------
    @Test
    fun customSplitMustAddUpAndIsPassedInExactPaise() {
        var confirmed: Map<String, Long>? = null
        var confirmedParticipants: List<String>? = null
        rule.setContent {
            ExpenseDialog(
                members = twoMembers(),
                onDismiss = {},
                onConfirm = { _, _, _, participants, shares ->
                    confirmedParticipants = participants
                    confirmed = shares
                },
            )
        }

        awaitSheet("expense_sheet")
        rule.onNodeWithTag("expense_description").performTextInput("Groceries")
        rule.onNodeWithTag("expense_amount").performTextInput("100")
        rule.onNodeWithTag("expense_custom").performScrollTo().performClick()

        // Nothing typed yet: zero shares against ₹100 is a mismatch, so Save is refused.
        // The form is taller than the sheet's window, so everything from the custom fields down is
        // scrolled to before it is asserted on - a node that exists but is off screen cannot be
        // displayed, and cannot take text input because it cannot take focus.
        rule.onNodeWithTag("expense_shares_message").performScrollTo().assertIsDisplayed()
        rule.onNodeWithTag("expense_save").assertIsNotEnabled()

        rule.onNodeWithTag("expense_custom_amount_name:asha").performScrollTo()
            .performTextInput("60")
        // ₹60 against ₹100 is still ₹40 short.
        rule.onNodeWithTag("expense_save").assertIsNotEnabled()

        rule.onNodeWithTag("expense_custom_amount_name:bala").performScrollTo()
            .performTextInput("40")
        rule.onNodeWithTag("expense_shares_message").performScrollTo().assertIsDisplayed()
        rule.onNodeWithTag("expense_save").assertIsEnabled()

        rule.onNodeWithTag("expense_save").performScrollTo().performClick()
        rule.waitForIdle()

        // ₹60 and ₹40 in paise, exactly - not 0.6 and 0.4, and not 5999 from a rounding step.
        assertEquals(
            mapOf("name:asha" to 6_000L, "name:bala" to 4_000L),
            confirmed,
        )
        assertEquals(setOf("name:asha", "name:bala"), confirmedParticipants?.toSet())
    }

    // 9 -------------------------------------------------------------------------------------------
    @Test
    fun deselectedMemberCustomAmountLeavesTheTotal() {
        var confirmedShares: Map<String, Long>? = null
        var confirmedParticipants: List<String>? = null
        rule.setContent {
            ExpenseDialog(
                members = twoMembers(),
                onDismiss = {},
                onConfirm = { _, _, _, participants, shares ->
                    confirmedParticipants = participants
                    confirmedShares = shares
                },
            )
        }

        awaitSheet("expense_sheet")
        rule.onNodeWithTag("expense_description").performTextInput("Groceries")
        rule.onNodeWithTag("expense_amount").performTextInput("100")
        rule.onNodeWithTag("expense_custom").performScrollTo().performClick()

        rule.onNodeWithTag("expense_custom_amount_name:asha").performScrollTo()
            .performTextInput("100")
        rule.onNodeWithTag("expense_custom_amount_name:bala").performScrollTo()
            .performTextInput("40")

        // Rs 100 + Rs 40 against a Rs 100 expense is a mismatch, so Save is refused.
        rule.onNodeWithTag("expense_save").assertIsNotEnabled()

        // Deselect Bala. His field is gone - and his Rs 40 has to leave the total with it.
        rule.onNodeWithTag("expense_participant_name:bala").performScrollTo().performClick()
        rule.onNodeWithTag("expense_custom_amount_name:bala").assertDoesNotExist()

        // Asha's Rs 100 now matches the expense exactly. This is the assertion that catches the
        // regression: with the deselected member's amount still counted the sum would be Rs 140 and
        // Save would stay disabled for ever, with no field on screen to correct.
        rule.onNodeWithTag("expense_save").assertIsEnabled()

        rule.onNodeWithTag("expense_save").performScrollTo().performClick()
        rule.waitForIdle()

        assertEquals(mapOf("name:asha" to 10_000L), confirmedShares)
        assertEquals(listOf("name:asha"), confirmedParticipants)
    }

    private fun twoMembers() = listOf(
        HouseholdMember(householdId = "h1", memberKey = "name:asha", displayName = "Asha"),
        HouseholdMember(householdId = "h1", memberKey = "name:bala", displayName = "Bala"),
    )
}
