package com.skyplus.shopping.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import com.skyplus.shopping.ui.theme.SkySpacing
import com.skyplus.shopping.ui.theme.skyRaisedSurface

/**
 * A bottom sheet with a title, sized to its content.
 *
 * The app has eleven `AlertDialog`s and two bottom sheets. A dialog is three containers stacked on
 * top of the content the user was reading - scrim, box, content - and a five-field form inside one
 * is the most cramped surface in the app. A sheet has one container, grows with its content, and
 * sits where the thumb already is.
 *
 * `skipPartiallyExpanded` is set because every sheet in this app is short: a half-open state would
 * only add a drag before the user can read what they opened.
 *
 * @param title the sheet's heading; the content follows underneath. Still required when [header] is
 *   supplied, so every sheet has a name for logs and for a future content description - it is simply
 *   not drawn twice.
 * @param onDismissRequest called on scrim tap, drag-down and back
 * @param containerColor the sheet's fill. Defaults to the raised theme surface; the chat passes its
 *   own composer colour so the sheet belongs to the conversation it opened from.
 * @param contentColor the colour of the content inside
 * @param titleColor and @param titleStyle exist for the same reason: the chat's sheet heading is a
 *   small muted label, not a section title, and forcing the default would visibly enlarge it.
 * @param testTag the tag the sheet is found by. Stable and defaulted, so the default heading can be
 *   asserted without every caller inventing a name; overridable because two sheets in one
 *   composition would otherwise collide on one tag.
 * @param header replaces the default title row entirely. The item editor needs its Save action on
 *   the heading line, which the default title cannot carry; the title is then drawn by the header
 *   itself.
 * @param scrollable makes the sheet's column scroll. Off by default: a short sheet that scrolls
 *   gains a scrollbar and a bounce it does not need. On for the two long forms.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SkySheet(
    title: String,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = skyRaisedSurface(),
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    titleColor: Color = MaterialTheme.colorScheme.onSurface,
    titleStyle: TextStyle = MaterialTheme.typography.titleMedium,
    testTag: String = "sky_sheet",
    header: (@Composable RowScope.() -> Unit)? = null,
    scrollable: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    // Captured in a local so the null check below is a plain value check, not a smart cast on a
    // parameter read from inside a lambda.
    val headerContent = header

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier.testTag(testTag),
        sheetState = sheetState,
        containerColor = containerColor,
        contentColor = contentColor,
        dragHandle = { BottomSheetDefaults.DragHandle() },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (scrollable) {
                        Modifier.verticalScroll(rememberScrollState())
                    } else {
                        Modifier
                    }
                )
                .padding(horizontal = SkySpacing.gutter)
                .padding(bottom = SkySpacing.xl),
            verticalArrangement = Arrangement.spacedBy(SkySpacing.md),
        ) {
            if (headerContent == null) {
                // Heading semantics: a sheet's title is a heading, and TalkBack's heading navigation
                // is the only fast way through a screen that opens with one. The custom header path
                // below leaves the heading to its caller, because a row is not a heading.
                Text(
                    text = title,
                    style = titleStyle,
                    color = titleColor,
                    modifier = Modifier.semantics { heading() },
                )
            } else {
                Row(modifier = Modifier.fillMaxWidth()) { headerContent() }
            }
            content()
        }
    }
}
