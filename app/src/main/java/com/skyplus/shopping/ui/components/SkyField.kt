package com.skyplus.shopping.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.skyplus.shopping.ui.theme.skyFocusOutline
import com.skyplus.shopping.ui.theme.skyRaisedSurface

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
    label: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    enabled: Boolean = true,
    isError: Boolean = false,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    testTag: String = "sky_field",
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val shape = MaterialTheme.shapes.small

    TextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier
            .fillMaxWidth()
            .border(
                width = if (focused) 1.dp else 0.dp,
                color = if (focused) skyFocusOutline() else Color.Transparent,
                shape = shape,
            )
            .testTag(testTag),
        enabled = enabled,
        singleLine = singleLine,
        isError = isError,
        label = { Text(text = label) },
        shape = shape,
        keyboardOptions = keyboardOptions,
        interactionSource = interactionSource,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = skyRaisedSurface(),
            unfocusedContainerColor = skyRaisedSurface(),
            disabledContainerColor = skyRaisedSurface(),
            errorContainerColor = skyRaisedSurface(),
            // The Material indicator is hidden on purpose: the focus border above is the only line.
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            disabledIndicatorColor = Color.Transparent,
            errorIndicatorColor = Color.Transparent,
        ),
    )
}
