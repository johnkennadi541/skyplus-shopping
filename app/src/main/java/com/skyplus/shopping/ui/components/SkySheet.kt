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
import androidx.compose.ui.platform.testTag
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
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SkySheet(
    title: String,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "sky_sheet",
    content: @Composable ColumnScope.() -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier.testTag(testTag),
        sheetState = sheetState,
        containerColor = skyRaisedSurface(),
        contentColor = MaterialTheme.colorScheme.onSurface,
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
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            content()
        }
    }
}
