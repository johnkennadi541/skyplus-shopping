package com.skyplus.shopping.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.animation.animateContentSize
import androidx.compose.ui.res.stringResource
import com.skyplus.shopping.R
import com.skyplus.shopping.ui.ShoppingUiState
import com.skyplus.shopping.ui.skyContentSizeSpec
import com.skyplus.shopping.ui.theme.SkySpacing

/**
 * One small pill that says what the cloud is doing.
 *
 * It lives here rather than inside the list screen because a message can be waiting to send from
 * the chat screen too, and a status that is only visible on one of the two screens is a status the
 * user has to go looking for.
 *
 * The wording is deliberately plain: no backend names, no "AppSync", no HTTP words. A household
 * shopping list does not need to know what the server is called.
 */
@Composable
fun SyncStatusPill(
    state: ShoppingUiState,
    onSyncNow: () -> Unit,
    modifier: Modifier = Modifier
) {
    val label =
        when {
            // Readiness first: an app with no backend credentials is offline on purpose, and a red
            // "failed" pill for that is a lie the user cannot act on.
            !state.syncReady -> stringResource(R.string.sync_local_only)
            state.isSyncing -> stringResource(R.string.sync_running)
            state.lastSyncError != null -> stringResource(R.string.sync_failed)
            state.pendingSyncCount > 0 ->
                stringResource(R.string.sync_pending, state.pendingSyncCount)
            state.lastSyncedAt > 0L -> stringResource(R.string.sync_done)
            else -> stringResource(R.string.sync_tap)
        }

    val isProblem = state.lastSyncError != null
    val container =
        if (isProblem) MaterialTheme.colorScheme.errorContainer
        else MaterialTheme.colorScheme.surfaceVariant
    val content =
        if (isProblem) MaterialTheme.colorScheme.onErrorContainer
        else MaterialTheme.colorScheme.onSurfaceVariant

    Surface(
        color = container,
        contentColor = content,
        shape = RoundedCornerShape(50),
        modifier = modifier.animateContentSize(animationSpec = skyContentSizeSpec()).clickable { onSyncNow() }
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = SkySpacing.md, vertical = SkySpacing.xs)
        )
    }
}
