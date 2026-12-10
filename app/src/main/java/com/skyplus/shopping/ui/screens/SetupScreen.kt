package com.skyplus.shopping.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.activity.compose.rememberLauncherForActivityResult
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import com.skyplus.shopping.ui.components.HouseholdQr
import androidx.compose.runtime.remember
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.skyplus.shopping.R
import com.skyplus.shopping.ui.ShoppingUiState
import com.skyplus.shopping.ui.theme.SkySpacing

@Composable
fun SetupScreen(
    state: ShoppingUiState,
    startInJoinMode: Boolean = false,
    onCreate: (String) -> Unit,
    onJoin: (String, String) -> Unit
) {
    var name by rememberSaveable { mutableStateOf("") }
    // Opening straight into the join flow is what "scan QR" means; a create screen first would be
    // a step in the wrong direction.
    var joinMode by rememberSaveable { mutableStateOf(startInJoinMode) }
    var code by rememberSaveable { mutableStateOf("") }
    var scanError by remember { mutableStateOf<String?>(null) }
    var showError by rememberSaveable { mutableStateOf(false) }


    // The capture activity asks for the camera itself, so there is no permission plumbing here and
    // no way for the app to end up in a state where it thinks it has permission and does not.
    val scanLauncher =
        rememberLauncherForActivityResult(ScanContract()) { result ->
            val scanned = HouseholdQr.codeFromScan(result.contents)
            if (scanned != null) {
                code = scanned
                scanError = null
                showError = false
            } else if (result.contents != null) {
                scanError = "That is not a SkyPlus household code."
            }
        }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("screen_setup")
            .verticalScroll(rememberScrollState())
            .padding(SkySpacing.xl),
        verticalArrangement = Arrangement.spacedBy(SkySpacing.lg),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(SkySpacing.xxl))

        Text(
            text = stringResource(R.string.setup_title),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.Center
        )
        Text(
            text = stringResource(R.string.setup_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        OutlinedTextField(
            value = name,
            onValueChange = { input ->
                name = input.take(30)
                showError = false
            },
            label = { Text(stringResource(R.string.your_name)) },
            placeholder = { Text(stringResource(R.string.name_hint)) },
            singleLine = true,
            isError = showError && name.isBlank(),
            modifier = Modifier.fillMaxWidth()
        )

        if (joinMode) {
            OutlinedTextField(
                value = code,
                onValueChange = { input ->
                    code = input.uppercase().filter { it.isLetterOrDigit() }.take(6)
                    showError = false
                },
                label = { Text(stringResource(R.string.household_code)) },
                placeholder = { Text(stringResource(R.string.household_code_hint)) },
                singleLine = true,
                isError = showError && code.length != 6,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedButton(
                onClick = {
                    scanError = null
                    scanLauncher.launch(
                        ScanOptions()
                            .apply {
                                setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                                setPrompt("Point the camera at the household QR")
                                setBeepEnabled(false)
                                setOrientationLocked(false)
                            }
                    )
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text(stringResource(R.string.qr_scan_join)) }

            scanError?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }

        if (showError) {
            Text(
                text = stringResource(
                    if (name.isBlank()) R.string.setup_name_required
                    else R.string.setup_code_required
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }

        Button(
            onClick = {
                val valid = name.isNotBlank() && (!joinMode || code.length == 6)
                if (!valid) {
                    showError = true
                } else if (joinMode) {
                    onJoin(name, code)
                } else {
                    onCreate(name)
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                stringResource(
                    if (joinMode) R.string.join else R.string.create_household
                )
            )
        }

        TextButton(onClick = {
            joinMode = !joinMode
            showError = false
        }) {
            Text(
                stringResource(
                    if (joinMode) R.string.create_household else R.string.join_household
                )
            )
        }

        if (state.householdCode.isNotBlank()) {
            Text(
                text = stringResource(R.string.household_code) + ": " + state.householdCode,
                style = MaterialTheme.typography.titleMedium
            )
        }
    }
}
