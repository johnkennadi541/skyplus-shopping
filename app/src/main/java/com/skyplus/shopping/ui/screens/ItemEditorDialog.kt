package com.skyplus.shopping.ui.screens

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.skyplus.shopping.R
import com.skyplus.shopping.data.ShoppingCategory
import com.skyplus.shopping.data.ShoppingItem
import com.skyplus.shopping.data.ShoppingPriority
import com.skyplus.shopping.data.ShoppingUnit
import com.skyplus.shopping.ui.asRupees
import com.skyplus.shopping.ui.categoryLabel
import com.skyplus.shopping.ui.categoryLabelRes
import com.skyplus.shopping.ui.formatQuantity
import com.skyplus.shopping.ui.priorityLabelRes
import com.skyplus.shopping.ui.unitLabelRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.ui.res.painterResource
import com.skyplus.shopping.ui.categoryIconRes
import com.skyplus.shopping.ui.components.SkyField
import com.skyplus.shopping.ui.components.SkySheet
import com.skyplus.shopping.ui.theme.SkySpacing

@OptIn(
    ExperimentalLayoutApi::class,
    androidx.compose.material3.ExperimentalMaterial3Api::class
)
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
    var categoriesOpen by rememberSaveable { mutableStateOf(false) }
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

    // A bottom sheet, not a dialog: the dialog was a tall window with everything open at once,
    // which is heavy for a form filled in with one hand. The sheet is compact, scrolls only when it
    // has to, and the categories collapse.
    SkySheet(
        title = stringResource(
            if (initial == null) R.string.add_item else R.string.edit_item
        ),
        onDismissRequest = onDismiss,
        scrollable = true,
        testTag = "item_editor_sheet",
        // The heading line carries the Save action, which the default title row cannot. The sheet
        // therefore draws no title of its own and the header draws it - one heading, not two.
        header = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(
                        if (initial == null) R.string.add_item else R.string.edit_item
                    ),
                    style = MaterialTheme.typography.titleMedium,
                    // The sheet draws no title of its own when a header is supplied, so this Text
                    // is the sheet's heading and must say so. Without it the item editor would be
                    // the one sheet TalkBack's heading navigation cannot reach.
                    modifier = Modifier.semantics { heading() }
                )
                TextButton(
                    enabled = name.isNotBlank() && (quantity.toDoubleOrNull() ?: 0.0) > 0.0,
                    onClick = {
                        onConfirm(
                            name,
                            quantity.toDoubleOrNull() ?: 1.0,
                            unit,
                            category,
                            note,
                            price.toDoubleOrNull() ?: 0.0,
                            priority
                        )
                    },
                    modifier = Modifier.testTag("item_editor_save")
                ) { Text(stringResource(R.string.save)) }
            }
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
                    AssistChip(
                        onClick = {
                            quantity = suggestedQuantity
                            unit = suggestion.unit
                            if (suggestion.estimatedPrice > 0.0) {
                                price = formatQuantity(suggestion.estimatedPrice)
                            }
                        },
                        label = {
                            Text(
                                stringResource(R.string.suggestion_use) + ": " +
                                    suggestedQuantity + " " + suggestedUnit + suggestedPrice
                            )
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
                    SkyField(
                        value = quantity,
                        onValueChange = { input ->
                            quantity = input.filter { it.isDigit() || it == '.' }.take(6)
                        },
                        label = stringResource(R.string.item_quantity_with_unit, unitName),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        isError = quantityError != null,
                        supportingText = quantityError,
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
                    val total = priceValue * quantityValue
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(
                                horizontal = SkySpacing.md,
                                vertical = SkySpacing.sm
                            ),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.item_estimated_total),
                                style = MaterialTheme.typography.labelLarge
                            )
                            Text(
                                text = total.asRupees(),
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                    }
                }

                Text(
                    text = stringResource(R.string.item_unit),
                    style = MaterialTheme.typography.labelLarge
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(SkySpacing.sm)) {
                    ShoppingUnit.entries.forEach { option ->
                        FilterChip(
                            selected = unit == option.key,
                            onClick = { unit = option.key },
                            label = { Text(stringResource(unitLabelRes(option.key))) }
                        )
                    }
                }

                // Categories collapse to one line until asked for. Six chips plus six units plus
                // three priorities made the sheet a page long; the thing you change least should
                // take the least room.
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { categoriesOpen = !categoriesOpen }
                        .padding(vertical = SkySpacing.xs),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(SkySpacing.xs),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            painter = painterResource(categoryIconRes(category)),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = categoryLabel(category),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                    Icon(
                        imageVector = if (categoriesOpen) Icons.Filled.KeyboardArrowUp
                        else Icons.Filled.KeyboardArrowDown,
                        contentDescription = stringResource(
                            if (categoriesOpen) R.string.collapse else R.string.expand
                        )
                    )
                }

                if (categoriesOpen) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(SkySpacing.xs),
                        verticalArrangement = Arrangement.spacedBy(SkySpacing.xs)
                    ) {
                        ShoppingCategory.entries.forEach { option ->
                            val selected = category == option.key
                            AssistChip(
                                onClick = {
                                    category = option.key
                                    customCategory = ""
                                },
                                label = { Text(stringResource(categoryLabelRes(option.key))) },
                                leadingIcon = {
                                    Icon(
                                        painter = painterResource(categoryIconRes(option.key)),
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                colors = if (selected) {
                                    androidx.compose.material3.AssistChipDefaults.assistChipColors(
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        labelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                } else {
                                    androidx.compose.material3.AssistChipDefaults.assistChipColors()
                                }
                            )
                        }
                    }

                    // "Other" is not a category, it is a question. Asking it inline means the answer
                    // is a chip you can tap again tomorrow, not a name typed into a note field.
                    OutlinedTextField(
                        value = customCategory,
                        onValueChange = { input ->
                            customCategory = input.take(24)
                            if (customCategory.isNotBlank()) category = customCategory.trim().lowercase()
                        },
                        label = { Text(stringResource(R.string.custom_category_hint)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Text(
                    text = stringResource(R.string.priority_label),
                    style = MaterialTheme.typography.labelLarge
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(SkySpacing.sm)) {
                    ShoppingPriority.entries.forEach { option ->
                        FilterChip(
                            selected = priority == option.key,
                            onClick = { priority = option.key },
                            label = { Text(stringResource(priorityLabelRes(option.key))) }
                        )
                    }
                }

                TextButton(
                    enabled = name.isNotBlank(),
                    onClick = {
                        onSaveAsStaple(
                            name,
                            quantity.toDoubleOrNull() ?: 1.0,
                            unit,
                            category
                        )
                    }
                ) { Text(stringResource(R.string.staple_save)) }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(120) },
                    label = { Text(stringResource(R.string.item_note)) },
                    singleLine = false,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
    }
}
