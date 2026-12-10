package com.skyplus.shopping.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.skyplus.shopping.ui.Motion
import com.skyplus.shopping.ui.motionDuration
import com.skyplus.shopping.ui.theme.SkySpacing

/**
 * What a status line is about.
 *
 * The tone does **not** pick a colour of its own in this phase, and that is deliberate. Measured
 * against the surfaces they would sit on, the tokens that a warning or an error would naturally use
 * do not all clear the 4.5:1 body-text floor:
 *
 *   error   #DC2626 on dark surface #1E293B ... 3.03:1   (fails)
 *   secondary (teal) #0D9488 on white ........ 3.74:1   (fails)
 *   SkyAmberInk #854D0E on dark surface ...... 2.14:1   (fails)
 *
 * So every tone renders its text at full contrast and the state is carried by the wording, which is
 * what the design system already requires anyway: colour is never the only signal. Distinct
 * warning and error text tokens are a colour change and belong to a later phase with approval.
 */
enum class SkyStatusTone {
    /** Quiet, informational, nothing is wrong. */
    Neutral,

    /** Something is happening: syncing, uploading. */
    Info,

    /** Something needs the user's attention but nothing is lost. */
    Warning,

    /** Something failed. */
    Error,
}

/**
 * One line that tells the user what the app is doing.
 *
 * Today that job is done by three different things in three different visual languages: a sync pill
 * in the app bar, an inline spinner in the composer, and a snackbar at the bottom. This is the one
 * component they all become.
 *
 * The size animates through [motionDuration], so the system "remove animations" setting collapses
 * it to zero rather than being ignored.
 *
 * @param action an optional trailing control, usually a retry button
 */
@Composable
fun SkyStatusLine(
    text: String,
    modifier: Modifier = Modifier,
    tone: SkyStatusTone = SkyStatusTone.Neutral,
    action: (@Composable () -> Unit)? = null,
    testTag: String = "sky_status_line",
) {
    val color = when (tone) {
        SkyStatusTone.Neutral -> MaterialTheme.colorScheme.onSurfaceVariant
        SkyStatusTone.Info,
        SkyStatusTone.Warning,
        SkyStatusTone.Error -> MaterialTheme.colorScheme.onSurface
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = tween(durationMillis = motionDuration(Motion.FAST)))
            .testTag(testTag)
            .padding(vertical = SkySpacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(SkySpacing.sm),
    ) {
        Text(
            text = text,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodySmall,
            color = color,
        )
        if (action != null) action()
    }
}
