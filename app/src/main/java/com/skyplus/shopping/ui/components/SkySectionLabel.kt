package com.skyplus.shopping.ui.components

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
import com.skyplus.shopping.ui.theme.SkySpacing

/**
 * The small heading above a group of rows.
 *
 * A section label is what makes a divider unnecessary: where the current screens draw a line to say
 * "the rows above are a different group from the rows below", this says it in words, which is
 * readable to everyone including TalkBack.
 *
 * Uppercase is not used. Poppins at 12 sp in uppercase is hard to read, and it is worse in Tamil,
 * which has no case at all and would simply be shouted.
 */
@Composable
fun SkySectionLabel(
    text: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
    testTag: String = "sky_section_label",
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .testTag(testTag)
            .padding(top = SkySpacing.md, bottom = SkySpacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(SkySpacing.sm),
    ) {
        Text(
            text = text,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (trailing != null) trailing()
    }
}
