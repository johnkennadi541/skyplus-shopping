package com.skyplus.shopping.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.skyplus.shopping.ui.theme.skyFocusOutline
import com.skyplus.shopping.ui.theme.skyRaisedSurface

/**
 * The default colour set: a raised fill with no visible indicator, because the focus border drawn by
 * [SkyField] is the only line. Chat passes its own [TextFieldColors] so the composer keeps its
 * palette exactly.
 */
@Composable
fun skyFieldColors(): TextFieldColors = TextFieldDefaults.colors(
    focusedContainerColor = skyRaisedSurface(),
    unfocusedContainerColor = skyRaisedSurface(),
    disabledContainerColor = skyRaisedSurface(),
    errorContainerColor = skyRaisedSurface(),
    // The Material indicator is hidden on purpose: the focus border above is the only line.
    focusedIndicatorColor = Color.Transparent,
    unfocusedIndicatorColor = Color.Transparent,
    disabledIndicatorColor = Color.Transparent,
    errorIndicatorColor = Color.Transparent,
)

/**
 * A text field with no border at rest.
 *
 * Twenty-two call sites currently use `OutlinedTextField`, which draws a 1 dp outline all the time -
 * the single most visible border in the app. This replaces it with a filled surface and one rule:
 * **the border appears only while the field has focus**, so the line still carries information
 * (you are editing this) instead of decoration.
 *
 * The fill comes from the `raised` step of the surface ladder, not from `surfaceVariant`, because in
 * the dark scheme `surfaceVariant` is the same colour as `surface` and the field would disappear.
 *
 * The focus border is a real 1 dp border drawn with [skyFocusOutline]; the Material focus indicator
 * underneath is made transparent so there is exactly one line, not two.
 */
@Composable
fun SkyField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String? = null,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    singleLine: Boolean = true,
    /** Only used when [singleLine] is false. A chat composer needs room for four lines. */
    maxLines: Int = 1,
    /** The field's corner radius. The chat composer is pill-shaped, not the default 10 dp. */
    shape: Shape = MaterialTheme.shapes.small,
    enabled: Boolean = true,
    isError: Boolean = false,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    testTag: String = "sky_field",
    colors: TextFieldColors = skyFieldColors(),
    focusBorderColor: Color = skyFocusOutline(),
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()

    TextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier
            .fillMaxWidth()
            .border(
                width = if (focused) 1.dp else 0.dp,
                color = if (focused) focusBorderColor else Color.Transparent,
                shape = shape,
            )
            .testTag(testTag),
        enabled = enabled,
        singleLine = singleLine,
        maxLines = if (singleLine) 1 else maxLines,
        isError = isError,
        label = if (label == null) null else { { Text(text = label) } },
        placeholder = if (placeholder == null) null else { { Text(text = placeholder) } },
        shape = shape,
        keyboardOptions = keyboardOptions,
        interactionSource = interactionSource,
        colors = colors,
    )
}
