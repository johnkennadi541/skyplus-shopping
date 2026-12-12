package com.skyplus.shopping.ui.screens

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.skyplus.shopping.R
import com.skyplus.shopping.data.ShoppingCategory
import com.skyplus.shopping.data.ShoppingItem
import com.skyplus.shopping.data.ShoppingPriority
import com.skyplus.shopping.data.ShoppingUnit
import com.skyplus.shopping.ui.asRupees
import com.skyplus.shopping.ui.categoryIconRes
import com.skyplus.shopping.ui.formatQuantity
import com.skyplus.shopping.ui.priorityLabelRes
import com.skyplus.shopping.ui.unitLabelRes
import com.skyplus.shopping.ui.components.BubbleSheet
import com.skyplus.shopping.ui.components.MoneyLine
import com.skyplus.shopping.ui.components.PillChip
import com.skyplus.shopping.ui.components.PremiumCard
import com.skyplus.shopping.ui.components.bubble.GlassBubble
import com.skyplus.shopping.ui.theme.SkyBubble
import com.skyplus.shopping.ui.theme.SkySpacing

/**
 * Add or edit one item.
 *
 * The sheet is the approved BubbleSheet, so the drag handle, the scrim and the keyboard behaviour
 * come from Material rather than from this file. The signature is unchanged: the activity still
 * passes the same lambdas, and saving still sends the same seven values in the same order.
 *
 * Category is the one place in this sheet where bubbles are used, because a category is a choice
 * between six pictures, not a list to read. Units and priority stay as pills: they are words, and a
 * word in a circle is harder to read than a word in a pill.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ItemEditorDialog(
    initial: ShoppingItem?,
    onDismiss: () -> Unit,
    onConfirm: (
        name: String,
        quantity: Double,
        unit: String,
        category: String,
        note: String,
        price: Double,
        priority: String
    ) -> Unit,
    onSaveAsStaple: (name: String, quantity: Double, unit: String, category: String) -> Unit,
    onSuggest: (String) -> ShoppingItem?
) {
    var name by rememberSaveable { mutableStateOf(initial?.name ?: "") }
    var quantity by rememberSaveable {
        mutableStateOf(initial?.let { formatQuantity(it.quantity) } ?: "1")
    }
    var unit by rememberSaveable { mutableStateOf(initial?.unit ?: ShoppingUnit.PCS.key) }
    var category by rememberSaveable {
        mutableStateOf(initial?.category ?: ShoppingCategory.PANTRY.key)
    }
    var priority by rememberSaveable {
        mutableStateOf(initial?.priority ?: ShoppingPriority.ANYTIME.key)
    }
    var note by rememberSaveable { mutableStateOf(initial?.note ?: "") }
    // Empty unless the user is inventing a category. Kept separate from `category` so clearing the
    // field does not leave a half-typed name behind as the selection.
    var customCategory by rememberSaveable {
        mutableStateOf(
            initial?.category?.takeIf { key ->
                ShoppingCategory.entries.none { it.key == key }
            } ?: ""
        )
    }
    var price by rememberSaveable {
        mutableStateOf(
            initial?.estimatedPrice?.takeIf { it > 0.0 }?.let { formatQuantity(it) } ?: ""
        )
    }

    val context = LocalContext.current
    val speechLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
            if (!spoken.isNullOrBlank()) name = spoken.take(60)
        }
    }

    val canSave = name.isNotBlank() && (quantity.toDoubleOrNull() ?: 0.0) > 0.0

    BubbleSheet(
        title = stringResource(if (initial == null) R.string.add_item else R.string.edit_item),
        onDismiss = onDismiss,
        actionLabel = stringResource(R.string.save),
        actionEnabled = canSave,
        onAction = {
            onConfirm(
                name,
                quantity.toDoubleOrNull() ?: 1.0,
                unit,
                category,
                note,
                price.toDoubleOrNull() ?: 0.0,
                priority
            )
        }
    ) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it.take(60) },
            label = { Text(stringResource(R.string.item_name)) },
            singleLine = true,
            trailingIcon = {
                IconButton(onClick = {
                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                        putExtra(
                            RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                            RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                        )
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-IN")
                    }
                    try {
                        speechLauncher.launch(intent)
                    } catch (notFound: ActivityNotFoundException) {
                        // No speech service on this phone; typing still works.
                    }
                }) {
                    Icon(
                        Icons.Filled.Mic,
                        contentDescription = stringResource(R.string.voice_input)
                    )
                }
            },
            modifier = Modifier.fillMaxWidth()
        )

        val suggestion = if (initial == null) onSuggest(name) else null
        if (suggestion != null) {
            val suggestedQuantity = formatQuantity(suggestion.quantity)
            val suggestedUnit = stringResource(unitLabelRes(suggestion.unit))
            val suggestedPrice =
                if (suggestion.estimatedPrice > 0.0) " · " + suggestion.estimatedPrice.asRupees()
                else ""
            PillChip(
                text = stringResource(R.string.suggestion_use) + ": " +
                    suggestedQuantity + " " + suggestedUnit + suggestedPrice,
                onClick = {
                    quantity = suggestedQuantity
                    unit = suggestion.unit
                    if (suggestion.estimatedPrice > 0.0) {
                        price = formatQuantity(suggestion.estimatedPrice)
                    }
                }
            )
        }

        val quantityValue = quantity.toDoubleOrNull()
        val priceValue = price.toDoubleOrNull()
        val unitName = stringResource(unitLabelRes(unit))

        // Validation is derived, never destructive: the text the user typed is left exactly
        // as it is, and the message appears underneath. Clearing someone's input to tell
        // them it is wrong is the fastest way to make them type it again.
        val quantityError =
            when {
                quantity.isBlank() -> stringResource(R.string.item_quantity_required)
                quantityValue == null || quantityValue <= 0.0 ->
                    stringResource(R.string.item_quantity_positive)
                else -> null
            }

        Row(horizontalArrangement = Arrangement.spacedBy(SkySpacing.md)) {
            OutlinedTextField(
                value = quantity,
                onValueChange = { input ->
                    quantity = input.filter { it.isDigit() || it == '.' }.take(6)
                },
                label = { Text(stringResource(R.string.item_quantity_with_unit, unitName)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                isError = quantityError != null,
                supportingText = quantityError?.let { { Text(it) } },
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = price,
                onValueChange = { input ->
                    price = input.filter { it.isDigit() || it == '.' }.take(8)
                },
                label = { Text(stringResource(R.string.item_price_per_unit, unitName)) },
                placeholder = { Text(stringResource(R.string.item_price_hint)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }

        // The total updates as the two fields change, so the number is never a surprise at
        // the moment of saving.
        if (quantityValue != null && quantityValue > 0.0 && priceValue != null && priceValue > 0.0) {
            PremiumCard(
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                contentPadding = PaddingValues(
                    horizontal = SkySpacing.md,
                    vertical = SkySpacing.xs
                )
            ) {
                MoneyLine(
                    label = stringResource(R.string.item_estimated_total),
                    amount = (priceValue * quantityValue).asRupees(),
                    emphasis = true
                )
            }
        }

        LabelText(stringResource(R.string.item_category))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(SkySpacing.md)
        ) {
            ShoppingCategory.entries.forEach { option ->
                CategoryBubble(
                    label = stringResource(categoryLabelRes(option.key)),
                    iconRes = categoryIconRes(option.key),
                    selected = category == option.key,
                    onClick = {
                        category = option.key
                        customCategory = ""
                    }
                )
            }
        }

        // "Other" is not a category, it is a question. Asking it inline means the answer
        // is a chip you can tap again tomorrow, not a name typed into a note field.
        if (category == ShoppingCategory.OTHER.key || customCategory.isNotBlank()) {
            OutlinedTextField(
                value = customCategory,
                onValueChange = { input ->
                    customCategory = input.take(24)
                    if (customCategory.isNotBlank()) {
                        category = customCategory.trim().lowercase()
                    }
                },
                label = { Text(stringResource(R.string.custom_category_hint)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        LabelText(stringResource(R.string.item_unit))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(SkySpacing.sm)) {
            ShoppingUnit.entries.forEach { option ->
                PillChip(
                    text = stringResource(unitLabelRes(option.key)),
                    selected = unit == option.key,
                    onClick = { unit = option.key }
                )
            }
        }

        LabelText(stringResource(R.string.priority_label))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(SkySpacing.sm)) {
            ShoppingPriority.entries.forEach { option ->
                PillChip(
                    text = stringResource(priorityLabelRes(option.key)),
                    selected = priority == option.key,
                    onClick = { priority = option.key }
                )
            }
        }

        OutlinedTextField(
            value = note,
            onValueChange = { note = it.take(120) },
            label = { Text(stringResource(R.string.item_note)) },
            singleLine = false,
            maxLines = 3,
            modifier = Modifier.fillMaxWidth()
        )

        // Last, and quiet: saving something as a staple is a good habit, not the main action.
        PillChip(
            text = stringResource(R.string.staple_save),
            enabled = name.isNotBlank(),
            onClick = {
                onSaveAsStaple(name, quantity.toDoubleOrNull() ?: 1.0, unit, category)
            }
        )
    }
}

@Composable
private fun LabelText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

/**
 * One category, as a bubble with its picture and its name.
 *
 * Selected is Sage with a Deep Navy icon; unselected is the quiet surface variant. The label is
 * always visible, because a picture of a carrot is not a reliable label for everyone.
 */
@Composable
private fun CategoryBubble(
    label: String,
    iconRes: Int,
    selected: Boolean,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(SkySpacing.xs),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        GlassBubble(
            size = SkyBubble.QuickAction,
            containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.surfaceVariant,
            contentColor = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
            else MaterialTheme.colorScheme.onSurfaceVariant
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) MaterialTheme.colorScheme.onSurface
            else MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

/** Local copy of the category label lookup, so this file does not import two label helpers. */
@Composable
private fun categoryLabelRes(key: String): Int {
    val category = ShoppingCategory.fromKey(key)
    return when (category) {
        ShoppingCategory.VEGETABLES -> R.string.category_vegetables
        ShoppingCategory.FRUITS -> R.string.category_fruits
        ShoppingCategory.DAIRY -> R.string.category_dairy
        ShoppingCategory.PANTRY -> R.string.category_pantry
        ShoppingCategory.HOUSEHOLD -> R.string.category_household
        ShoppingCategory.OTHER -> R.string.category_other
    }
}
