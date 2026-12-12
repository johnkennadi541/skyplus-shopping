package com.skyplus.shopping.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import com.skyplus.shopping.R
import com.skyplus.shopping.ui.ShoppingUiState
import com.skyplus.shopping.ui.components.PillChip
import com.skyplus.shopping.ui.components.PremiumCard
import com.skyplus.shopping.ui.components.HouseholdQr
import com.skyplus.shopping.ui.theme.SkySpacing

/**
 * Create a household, or join one.
 *
 * Same two paths, the same validation and the same scanner as before: a name is always required, a
 * join needs six characters, and the QR capture activity asks for the camera itself so this screen
 * never has to think about the permission.
 *
 * What changed is the shape. The fields sit in one card so the eye has somewhere to stop, and the
 * switch between creating and joining is a pill rather than a text link that was easy to miss.
 */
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
            .verticalScroll(rememberScrollState())
            .padding(SkySpacing.xl),
        verticalArrangement = Arrangement.spacedBy(SkySpacing.lg),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(SkySpacing.xxl))

        Text(
            text = stringResource(R.string.setup_title),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )
        Text(
            text = stringResource(R.string.setup_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        PremiumCard {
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
                                    setPrompt("")
                                    setBeepEnabled(false)
                                    // Portrait, and our own square-of-camera screen.
                                    setOrientationLocked(true)
                                    setCaptureActivity(
                                        com.skyplus.shopping.ui.scan.HouseholdScanActivity::class.java
                                    )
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

        PillChip(
            text = stringResource(
                if (joinMode) R.string.create_household else R.string.join_household
            ),
            onClick = {
                joinMode = !joinMode
                showError = false
            }
        )

        if (state.householdCode.isNotBlank()) {
            Text(
                text = stringResource(R.string.household_code) + ": " + state.householdCode,
                style = MaterialTheme.typography.titleMedium
            )
        }
    }
}
