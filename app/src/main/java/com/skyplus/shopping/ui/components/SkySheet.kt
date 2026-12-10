package com.skyplus.shopping.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
 * @param title the sheet's heading; the content follows underneath
 * @param onDismissRequest called on scrim tap, drag-down and back
 * @param containerColor the sheet's fill. Defaults to the raised theme surface; the chat passes its
 *   own composer colour so the sheet belongs to the conversation it opened from.
 * @param contentColor the colour of the content inside
 * @param titleColor and @param titleStyle exist for the same reason: the chat's sheet heading is a
 *   small muted label, not a section title, and forcing the default would visibly enlarge it.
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
    content: @Composable ColumnScope.() -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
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
                .padding(horizontal = SkySpacing.gutter)
                .padding(bottom = SkySpacing.xl),
            verticalArrangement = Arrangement.spacedBy(SkySpacing.md),
        ) {
            Text(
                text = title,
                style = titleStyle,
                color = titleColor,
            )
            content()
        }
    }
}
