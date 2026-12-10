package com.skyplus.shopping.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.skyplus.shopping.ui.theme.SkySpacing
import com.skyplus.shopping.ui.theme.SkyTabularNumbers

/**
 * One line of information: a title, an optional supporting line, and an optional value on the right.
 *
 * This is the replacement for the `Row` + `HorizontalDivider` pair that appears eleven times across
 * the app. The separation between two rows is [SkySpacing.md] of whitespace, not a 1 dp line: a
 * divider is a border drawn horizontally, and the brief forbids borders.
 *
 * The row is at least 48 dp tall even when it holds a single line of 14 sp text, so it meets the
 * minimum touch target whenever it is made tappable.
 *
 * @param title the primary line
 * @param value the right-aligned value; rendered with tabular figures so a changing total does not
 *   make the row jump
 * @param supporting a quieter second line under the title
 * @param leading a slot before the title, for a checkbox or a thumbnail
 * @param trailing a slot after the value, for a chevron or a menu
 * @param onClick when non-null the row is tappable; when null nothing is clickable
 * @param titleColor and @param supportingColor are typed overrides for the two text colours. The chat
 *   passes its own palette; every other caller keeps the theme defaults.
 * @param supportingStyle lets the chat keep its hint at caption size instead of the default body
 *   size, so adopting the component does not silently enlarge secondary text.
 */
@Composable
fun SkyRow(
    title: String,
    modifier: Modifier = Modifier,
    value: String? = null,
    supporting: String? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    titleColor: Color = MaterialTheme.colorScheme.onSurface,
    supportingColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    supportingStyle: TextStyle = MaterialTheme.typography.bodySmall,
    testTag: String = "sky_row",
) {
    val base = Modifier
        .fillMaxWidth()
        .heightIn(min = 48.dp)
    Row(
        modifier = modifier
            .then(if (onClick == null) base else base.clickable(onClick = onClick))
            .testTag(testTag)
            .padding(vertical = SkySpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(SkySpacing.md),
    ) {
        if (leading != null) leading()
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = titleColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (supporting != null) {
                Text(
                    text = supporting,
                    style = supportingStyle,
                    color = supportingColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (value != null) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.merge(SkyTabularNumbers),
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        if (trailing != null) trailing()
    }
}
