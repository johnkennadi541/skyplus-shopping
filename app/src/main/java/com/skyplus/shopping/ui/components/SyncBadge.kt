package com.skyplus.shopping.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.skyplus.shopping.ui.components.bubble.StatusDot
import com.skyplus.shopping.ui.theme.SkySpacing

/** What the sync state is, from the user's point of view. */
enum class SyncVisualState { Synced, Syncing, Offline, Problem }

/**
 * The one place that decides which state the app is in.
 *
 * Written as a pure function of the four facts so that the list screen and the chat screen cannot
 * drift apart: two screens disagreeing about whether the app is offline is worse than either answer
 * being slightly wrong.
 *
 * [ready] is the readiness flag, not the error flag: an app with no backend configured is offline
 * on purpose, and calling that "failed" is a message the user cannot act on.
 */
fun syncVisualState(
    ready: Boolean,
    syncing: Boolean,
    error: String?,
    pending: Int
): SyncVisualState = when {
    !ready -> SyncVisualState.Offline
    syncing -> SyncVisualState.Syncing
    error != null -> SyncVisualState.Problem
    else -> SyncVisualState.Synced
}

/**
 * Replaces SyncStatusPill: a dot plus a word, never a colour alone.
 *
 * The word is the accessible half of the state; the dot is the part that is noticed first. A user
 * who cannot tell Sage from Champagne still reads "Offline · 3 changes waiting".
 */
@Composable
fun SyncBadge(
    state: SyncVisualState,
    label: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val dotColor = when (state) {
        SyncVisualState.Synced -> MaterialTheme.colorScheme.primaryContainer
        SyncVisualState.Syncing -> MaterialTheme.colorScheme.secondary
        SyncVisualState.Offline -> MaterialTheme.colorScheme.outline
        SyncVisualState.Problem -> MaterialTheme.colorScheme.error
    }
    val row: @Composable () -> Unit = {
        Row(
            modifier = Modifier.padding(vertical = SkySpacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(SkySpacing.sm)
        ) {
            StatusDot(color = dotColor)
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
    if (onClick != null) {
        TextButton(onClick = onClick) { row() }
    } else {
        row()
    }
}
