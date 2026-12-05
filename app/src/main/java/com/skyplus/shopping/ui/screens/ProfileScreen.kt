package com.skyplus.shopping.ui.screens

import android.content.Intent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import com.skyplus.shopping.BuildConfig
import com.skyplus.shopping.R
import com.skyplus.shopping.ui.ShoppingUiState
import com.skyplus.shopping.ui.theme.SkySpacing

@Composable
fun ProfileScreen(
    state: ShoppingUiState,
    onSaveName: (String) -> Unit,
    onSaveMobile: (String) -> Unit,
    buildShareText: () -> String
) {
    var name by rememberSaveable(state.memberName) { mutableStateOf(state.memberName) }
    var mobile by rememberSaveable(state.mobileNumber) { mutableStateOf(state.mobileNumber) }
    var saved by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val isMobileValid = mobile.isEmpty() || mobile.length == 10

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(SkySpacing.lg),
        verticalArrangement = Arrangement.spacedBy(SkySpacing.lg)
    ) {
        Text(
            text = stringResource(R.string.profile_title),
            style = MaterialTheme.typography.headlineSmall
        )

        OutlinedTextField(
            value = name,
            onValueChange = { input ->
                name = input.take(30)
                saved = false
            },
            label = { Text(stringResource(R.string.member_label)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = mobile,
            onValueChange = { input ->
                mobile = input.filter { it.isDigit() }.take(10)
                saved = false
            },
            label = { Text(stringResource(R.string.mobile_number)) },
            placeholder = { Text(stringResource(R.string.mobile_hint)) },
            isError = !isMobileValid,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Button(
            onClick = {
                onSaveName(name)
                onSaveMobile(mobile)
                saved = true
            },
            enabled = name.isNotBlank() && isMobileValid,
            modifier = Modifier.fillMaxWidth()
        ) { Text(stringResource(R.string.save)) }

        if (saved) {
            Text(
                text = stringResource(R.string.profile_saved),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.secondary
            )
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(SkySpacing.lg),
                verticalArrangement = Arrangement.spacedBy(SkySpacing.xs)
            ) {
                Text(
                    text = stringResource(R.string.household_code),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = state.householdCode,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = stringResource(R.string.household_created),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        OutlinedButton(
            onClick = {
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, buildShareText())
                }
                context.startActivity(
                    Intent.createChooser(intent, context.getString(R.string.share_sheet_title))
                )
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text(stringResource(R.string.share_list)) }

        if (!state.cloudEnabled) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                )
            ) {
                Column(
                    modifier = Modifier.padding(SkySpacing.lg),
                    verticalArrangement = Arrangement.spacedBy(SkySpacing.xs)
                ) {
                    Text(
                        text = stringResource(R.string.cloud_off),
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = stringResource(R.string.cloud_off_hint),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }

        Text(
            text = stringResource(R.string.about_version, BuildConfig.VERSION_NAME),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
