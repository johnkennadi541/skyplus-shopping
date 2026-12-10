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
 * A filled text field whose border is a state, not decoration.
 *
 * Twenty-one call sites still use `OutlinedTextField`, which draws a 1 dp outline all the time - the
 * single most visible border in the app. This replaces it with a surface from the `raised` step of
 * the ladder, and a border that appears only when it means something.
 *
 * ## What the border actually does
 *
 * - **At rest: nothing.** By default no border is drawn, so the field is identified by its fill, its
 *   label and its placeholder.
 * - **On focus: 2 dp**, in [skyFocusOutline]. Two dp is the thickness Material uses for an outlined
 *   field's focus border, so the two field types focus alike. The Material focus indicator
 *   underneath is made transparent so there is exactly one line, not two.
 * - **Opt-in at rest: 1 dp**, in the theme's `outline` token, when [showRestingBorder] is true. Off by
 *   default because the chat composer relies on its own fill and must not gain a border.
 *
 * ## What this is not
 *
 * **This is not WCAG 1.4.11 compliant, and must not be described as such.** In the light theme the
 * fill is `#FFFFFF` against a `#F8FAFC` container - 1.05:1 - and the optional resting border is
 * `#CBD5E1` at 1.42:1. Both are below the 3:1 non-text floor. The token that would fix it is
 * `outline`, which is also the border of every `OutlinedTextField` and every chip, so it is an
 * app-wide decision rather than a field decision. Recorded here so the gap is not mistaken for a
 * solution.
 *
 * The fill comes from the `raised` step of the surface ladder, not from `surfaceVariant`, because in
 * the dark scheme `surfaceVariant` is the same colour as `surface` and the field would disappear.
 */
@Composable
fun SkyField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String? = null,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    singleLine: Boolean = true,
    /** Ignored when [singleLine] is true. Raised to at least 1 - see [resolveLineLimits]. */
    minLines: Int = 1,
    /**
     * Ignored when [singleLine] is true. Defaults to [Int.MAX_VALUE], matching Material's own
     * `TextField`, whose default is `if (singleLine) 1 else Int.MAX_VALUE`. A field that does not cap
     * its height grows with its content, exactly as an `OutlinedTextField` does today.
     */
    maxLines: Int = Int.MAX_VALUE,
    /** A message under the field - a validation error, a hint. Null draws nothing. */
    supportingText: String? = null,
    /** The field's corner radius. The chat composer is pill-shaped, not the default 10 dp. */
    shape: Shape = MaterialTheme.shapes.small,
    enabled: Boolean = true,
    isError: Boolean = false,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    /** Draw a 1 dp `outline` border while unfocused. Off by default - see the KDoc above. */
    showRestingBorder: Boolean = false,
    /** Null by default: a shared default tag collides as soon as two fields share a screen. */
    testTag: String? = null,
    colors: TextFieldColors = skyFieldColors(),
    focusBorderColor: Color = skyFocusOutline(),
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()

    // Material does not clamp bad line limits, it throws - see resolveLineLimits. Everything handed
    // to TextField below is already valid.
    val limits = resolveLineLimits(singleLine = singleLine, minLines = minLines, maxLines = maxLines)

    // Focus wins over the resting border: a field being edited should never show the resting grey.
    val borderWidth =
        when {
            focused -> 2.dp
            showRestingBorder -> 1.dp
            else -> 0.dp
        }
    val borderColor =
        when {
            focused -> focusBorderColor
            showRestingBorder -> MaterialTheme.colorScheme.outline
            else -> Color.Transparent
        }

    TextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier
            .fillMaxWidth()
            .border(width = borderWidth, color = borderColor, shape = shape)
            .then(if (testTag == null) Modifier else Modifier.testTag(testTag)),
        enabled = enabled,
        singleLine = singleLine,
        minLines = limits.minLines,
        maxLines = limits.maxLines,
        isError = isError,
        label = if (label == null) null else { { Text(text = label) } },
        placeholder = if (placeholder == null) null else { { Text(text = placeholder) } },
        // Material supplies the error content colour to this slot when isError is true; whether a
        // plain Text picks it up is unverified on device.
        supportingText = if (supportingText == null) null else { { Text(text = supportingText) } },
        shape = shape,
        keyboardOptions = keyboardOptions,
        interactionSource = interactionSource,
        colors = colors,
    )
}

/**
 * A min/max line pair that Material's `TextField` will accept.
 *
 * Constructed only by [resolveLineLimits], which guarantees the invariant `1 <= minLines <= maxLines`.
 */
internal data class LineLimits(val minLines: Int, val maxLines: Int)

/**
 * The line limits actually handed to Material, guaranteed valid.
 *
 * ## Why this exists
 *
 * Compose does **not** clamp bad line limits - it throws. `validateMinMaxLines` in the foundation
 * text module asserts `minLines > 0 && maxLines > 0` and `minLines <= maxLines`, and `TextDelegate`
 * repeats the same three checks on construction. So `minLines = 3, maxLines = 1` does not quietly
 * render one line: it throws `IllegalArgumentException` the moment the field composes, and takes the
 * screen with it.
 *
 * That was a live hazard before this function existed. `SkyField` used to default `maxLines` to 1
 * while Material defaults it to `if (singleLine) 1 else Int.MAX_VALUE`, so any multiline field that
 * set a minimum without also setting a maximum - which is exactly what `PlansScreen.kt:189` does -
 * would have produced `minLines = 3, maxLines = 1` and crashed the dialog.
 *
 * ## The rule
 *
 * 1. A single-line field is `1..1`, whatever the caller asked for. `OutlinedTextField` defaults
 *    `singleLine` to false and `SkyField` defaults it to true, so a field relying on the old default
 *    would silently collapse; this makes the collapse explicit instead.
 * 2. A minimum below 1 is raised to 1. Material requires `minLines > 0`, so 0 and negative values are
 *    invalid rather than meaningful.
 * 3. A maximum below the minimum is raised to the minimum. Of the two values, the minimum is the one
 *    that expresses intent - "at least this many lines" - so it is the one that survives.
 *
 * Clamping rather than throwing is deliberate. Material's throw is correct for a low-level text API,
 * but a composable that throws takes the whole screen down, and a field is not worth a crash. The
 * clamped result is always valid, so the caller sees a sane field and the defect is visible in review
 * instead of on a user's phone.
 *
 * Pure, so a JVM test can assert all of it without a Compose runtime - the same reason
 * `skyCardSurfaceFor` and `motionDurationOrZero` are split out.
 */
internal fun resolveLineLimits(singleLine: Boolean, minLines: Int, maxLines: Int): LineLimits {
    if (singleLine) return LineLimits(minLines = 1, maxLines = 1)
    val minimum = minLines.coerceAtLeast(1)
    return LineLimits(minLines = minimum, maxLines = maxLines.coerceAtLeast(minimum))
}
