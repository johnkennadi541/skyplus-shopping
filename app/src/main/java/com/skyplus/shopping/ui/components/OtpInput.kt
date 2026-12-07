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
 * The code as six boxes, exactly one digit each.
 *
 * Strict one-digit-per-box is enforced in the change handler, not just the keyboard: an IME that
 * composes several characters at once, a clipboard paste and an autofill suggestion all arrive as
 * one multi-character change, and without this a box would happily hold "035". The handler takes the
 * digits, drops anything past the last box, and lays them out from the box that received them.
 *
 * Three interactions are handled because a field that gets them wrong feels broken:
 * - the first box takes focus when the step opens, so nobody has to aim before typing;
 * - a digit advances to the next box, and the keyboard closes on the last one;
 * - backspace on an empty box moves back and clears the previous one.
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

    // One source of truth: the boxes render from the string, so they can never disagree with the
    // value being verified.
    val digits = remember(code, boxCount) {
        List(boxCount) { index -> code.getOrNull(index)?.toString().orEmpty() }
    }

    LaunchedEffect(Unit) {
        runCatching { focusRequesters.first().requestFocus() }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
    ) {
        digits.forEachIndexed { index, value ->
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.size(width = 42.dp, height = 54.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    BasicTextField(
                        value = value,
                        enabled = enabled,
                        onValueChange = { input ->
                            val typed = input.filter { it.isDigit() }

                            if (typed.isEmpty()) {
                                // Backspace. Clear this box and step back if it was already empty.
                                val updated = code.toMutableList()
                                if (index < updated.size) updated[index] = ' '
                                val rebuilt = String(updated.toCharArray()).trimEnd()
                                onCodeChange(rebuilt)
                                if (value.isEmpty() && index > 0) {
                                    runCatching { focusRequesters[index - 1].requestFocus() }
                                }
                                return@BasicTextField
                            }

                            // Typing or pasting: fill from this box onward, one digit per box,
                            // and drop anything that does not fit.
                            val chars = code.padEnd(boxCount, ' ').toCharArray()
                            var cursor = index
                            typed.forEach { digit ->
                                if (cursor < boxCount) {
                                    chars[cursor] = digit
                                    cursor += 1
                                }
                            }
                            val rebuilt = String(chars).replace(" ", "").take(boxCount)
                            onCodeChange(rebuilt)

                            when {
                                // A paste filled several boxes: no more typing to do.
                                typed.length > 1 -> keyboard?.hide()
                                cursor >= boxCount -> keyboard?.hide()
                                else -> runCatching { focusRequesters[cursor].requestFocus() }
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
                                    color =
                                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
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
