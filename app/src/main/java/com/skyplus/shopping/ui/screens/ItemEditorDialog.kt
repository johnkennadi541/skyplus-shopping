package com.skyplus.shopping.ui.screens

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.skyplus.shopping.R
import com.skyplus.shopping.data.ShoppingCategory
import com.skyplus.shopping.data.ShoppingItem
import com.skyplus.shopping.data.ShoppingPriority
import com.skyplus.shopping.data.ShoppingUnit
import com.skyplus.shopping.ui.asRupees
import com.skyplus.shopping.ui.categoryLabelRes
import com.skyplus.shopping.ui.formatQuantity
import com.skyplus.shopping.ui.priorityLabelRes
import com.skyplus.shopping.ui.unitLabelRes
import com.skyplus.shopping.ui.theme.SkySpacing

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

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(
                    if (initial == null) R.string.add_item else R.string.edit_item
                )
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(SkySpacing.md)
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
                                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ta-IN")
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

                Row(horizontalArrangement = Arrangement.spacedBy(SkySpacing.md)) {
                    OutlinedTextField(
                        value = quantity,
                        onValueChange = { input ->
                            quantity = input.filter { it.isDigit() || it == '.' }.take(6)
                        },
                        label = { Text(stringResource(R.string.item_quantity)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = price,
                        onValueChange = { input ->
                            price = input.filter { it.isDigit() || it == '.' }.take(8)
                        },
                        label = { Text(stringResource(R.string.item_price)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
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

                Text(
                    text = stringResource(R.string.item_category),
                    style = MaterialTheme.typography.labelLarge
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(SkySpacing.sm)) {
                    ShoppingCategory.entries.forEach { option ->
                        FilterChip(
                            selected = category == option.key,
                            onClick = { category = option.key },
                            label = { Text(stringResource(categoryLabelRes(option.key))) }
                        )
                    }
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
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank(),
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
                }
            ) { Text(stringResource(R.string.save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    )
}
