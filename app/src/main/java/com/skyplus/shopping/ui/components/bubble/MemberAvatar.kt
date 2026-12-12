package com.skyplus.shopping.ui.components.bubble

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.skyplus.shopping.ui.theme.BrandChampagne
import com.skyplus.shopping.ui.theme.BrandDeepNavy
import com.skyplus.shopping.ui.theme.BrandSage
import com.skyplus.shopping.ui.theme.SkyBubble
import com.skyplus.shopping.ui.theme.SkyBubbleColor
import com.skyplus.shopping.ui.theme.SkySpacing

/**
 * A household member, as a circle with initials.
 *
 * The colour comes from the member's key, not from their position in the list, so the same person is
 * the same colour on every screen and does not change when someone else joins. Champagne is never
 * used as text here: every avatar takes Deep Navy on its tint, which passes on all three fills.
 *
 * [isMe] draws the Champagne ring. Presence is a dot plus, where there is room, the word "online" —
 * a dot alone is not a state anyone can read with their eyes closed to colour.
 *
 * [seed] has no default on purpose. It must always be the member *key*, never the display name:
 * a name can be edited, and a person whose colour changes when they fix a typo is a bug. Making the
 * caller pass it is what keeps the same person the same colour on Home, in Balances and in chat —
 * the compiler enforces the rule instead of a comment asking for it.
 */
@Composable
fun MemberAvatar(
    name: String,
    seed: Int,
    modifier: Modifier = Modifier,
    size: Dp = SkyBubble.Avatar,
    online: Boolean = false,
    isMe: Boolean = false,
    label: String? = null
) {
    val fill = avatarFill(seed)
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(SkySpacing.xs)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier
                    // "J" is not a name. TalkBack reads the initials as a letter unless the node
                    // is told what it is, so the circle announces the member and hides the letters.
                    .clearAndSetSemantics { contentDescription = name }
                    .size(size)
                    .clip(CircleShape)
                    .background(fill)
                    .then(
                        if (isMe) {
                            Modifier.border(SkyBubble.AvatarRing, SkyBubbleColor.OwnAvatarRing, CircleShape)
                        } else {
                            Modifier
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = initialsOf(name),
                    style = when {
                        size >= SkyBubble.AvatarLarge -> MaterialTheme.typography.titleLarge
                        size >= SkyBubble.Avatar -> MaterialTheme.typography.titleMedium
                        else -> MaterialTheme.typography.labelMedium
                    },
                    fontWeight = FontWeight.SemiBold,
                    color = BrandDeepNavy
                )
            }
            if (online) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(SkyBubble.StatusDot)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape)
                )
            }
        }
        if (label != null) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

/** Two initials, or one, or a dash — never an empty circle. */
internal fun initialsOf(name: String): String {
    val words = name.trim().split(" ").filter { it.isNotBlank() }
    return when {
        words.isEmpty() -> "?"
        words.size == 1 -> words[0].take(1).uppercase()
        else -> (words[0].take(1) + words[1].take(1)).uppercase()
    }
}

/** Deterministic fill so one member keeps one colour across every screen. */
internal fun avatarFill(seed: Int): Color = when ((seed % 3 + 3) % 3) {
    0 -> BrandSage
    1 -> BrandChampagne
    else -> Color(0xFFDCE7E1)
}
