package com.skyplus.shopping.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * The code as separate boxes, one digit each.
 *
 * Three details make this behave the way a person expects:
 *
 * - **The last box takes the rest.** This pool issues an eight-digit code, not six, so a fixed
 *   six-box field would make the real code impossible to enter. The last box accepts the remaining
 *   digits, which means a six-digit code behaves like six boxes and an eight-digit one still fits.
 *   Nothing about the layout says so; it simply works either way.
 * - **A paste lands anywhere and fills everything.** Android's SMS/email autofill and a clipboard
 *   paste both arrive as one multi-character change, and distributing it across the boxes is what
 *   makes autofill useful instead of inserting eight characters into box one.
 * - **Backspace at an empty box moves back**, rather than doing nothing, because a field that
 *   ignores a key press feels broken.
 */
@Composable
fun OtpInput(
    code: String,
    boxCount: Int = 6,
    enabled: Boolean = true,
    onCodeChange: (String) -> Unit,
) {
    val focusRequesters = remember(boxCount) { List(boxCount) { FocusRequester() } }
    val keyboard = LocalSoftwareKeyboardController.current
    val digits = remember(code, boxCount) {
        List(boxCount) { index ->
            // Boxes before the last hold one digit; the last holds everything left over.
            if (index == boxCount - 1) code.drop(index).take(8)
            else code.drop(index).take(1)
        }
    }

    // Focus the first box as soon as the step opens, so the user can type without aiming.
    LaunchedEffect(Unit) {
        runCatching { focusRequesters.first().requestFocus() }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
    ) {
        digits.forEachIndexed { index, value ->
            val isLast = index == boxCount - 1
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.size(width = if (isLast) 58.dp else 42.dp, height = 54.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    BasicTextField(
                        value = value,
                        enabled = enabled,
                        onValueChange = { input ->
                            val typed = input.filter { it.isDigit() }
                            val rebuilt =
                                buildString {
                                    append(code.take(index))
                                    append(typed)
                                }.take(boxCount - 1 + 8)
                            onCodeChange(rebuilt)

                            when {
                                // A paste or autofill: everything arrived at once.
                                typed.length > 1 -> keyboard?.hide()
                                typed.isNotEmpty() && index < boxCount - 1 ->
                                    runCatching { focusRequesters[index + 1].requestFocus() }
                                // Backspace on an empty box: go back and clear that one too.
                                typed.isEmpty() && index > 0 ->
                                    runCatching { focusRequesters[index - 1].requestFocus() }
                            }
                        },
                        singleLine = true,
                        textStyle =
                            TextStyle(
                                fontSize = 20.sp,
                                textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        keyboardOptions =
                            KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier.focusRequester(focusRequesters[index]),
                        decorationBox = { inner ->
                            if (value.isEmpty()) {
                                Text(
                                    text = "•",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                                )
                            }
                            inner()
                        },
                    )
                }
            }
        }
    }
}
