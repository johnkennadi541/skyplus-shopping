package com.skyplus.shopping.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.testTag
import com.skyplus.shopping.ui.theme.SkyBubbleShapes
import com.skyplus.shopping.ui.theme.SkySpacing

/** Which side of the conversation a bubble belongs to. */
enum class SkyBubbleSide {
    /** This phone. The small corner points down-and-right, at the sender. */
    Mine,

    /** Somebody else. The small corner points down-and-left. */
    Theirs,
}

/**
 * The one container a bubble needs.
 *
 * The app currently wraps the same content in a `Card`, a `Column`, a padding modifier and, in
 * several places, a second invisible `Card` around the first. This replaces all of that with one
 * surface, one shape and one padding value, so "borderless" stops being something each screen has
 * to remember.
 *
 * Deliberately absent: elevation (a shadow renders differently on every OEM skin and the brief
 * forbids decorative depth), a border (there is none at rest, anywhere), and any default icon.
 *
 * Colours default to the theme's surface so the component is usable outside the chat, where the
 * chat's own [com.skyplus.shopping.ui.theme.ChatColors] palette is passed in explicitly.
 *
 * @param side which side of the conversation, which picks the asymmetric corner
 * @param containerColor the bubble's fill; defaults to the theme surface
 * @param contentColor the colour of everything inside
 * @param shape overridable for the rare case where a bubble is not a bubble (e.g. a full-bleed photo)
 * @param onClick when non-null the whole bubble is tappable; when null nothing is clickable
 * @param onLongClick when non-null the bubble also answers a long press. A chat bubble needs this
 *   for its action menu, and losing it would be a functional regression rather than a visual one.
 * @param contentPadding the inner padding. The chat passes zero and pads its own content, because a
 *   photo bubble must stay edge to edge.
 * @param testTag a stable tag for UI tests
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SkyBubble(
    side: SkyBubbleSide,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    shape: Shape = if (side == SkyBubbleSide.Mine) SkyBubbleShapes.mine else SkyBubbleShapes.theirs,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(
        horizontal = SkySpacing.md,
        vertical = SkySpacing.bubble,
    ),
    testTag: String = "sky_bubble",
    content: @Composable () -> Unit,
) {
    val interaction = when {
        onLongClick != null -> Modifier.combinedClickable(
            onClick = onClick ?: {},
            onLongClick = onLongClick,
        )
        onClick != null -> Modifier.clickable(onClick = onClick)
        else -> Modifier
    }
    Surface(
        modifier = modifier
            .then(interaction)
            .testTag(testTag),
        shape = shape,
        color = containerColor,
        contentColor = contentColor,
    ) {
        Box(modifier = Modifier.padding(contentPadding)) {
            content()
        }
    }
}
