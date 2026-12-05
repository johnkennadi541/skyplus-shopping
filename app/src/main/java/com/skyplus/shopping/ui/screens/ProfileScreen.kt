package com.skyplus.shopping.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.skyplus.shopping.BuildConfig
import com.skyplus.shopping.R
import com.skyplus.shopping.ui.ShoppingUiState

@Composable
fun ProfileScreen(state: ShoppingUiState, onSaveMobile: (String) -> Unit) {
    var mobile by rememberSaveable(state.mobileNumber) { mutableStateOf(state.mobileNumber) }
    var saved by rememberSaveable { mutableStateOf(false) }
    val isValid = mobile.isEmpty() || mobile.length == 10

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = stringResource(R.string.profile_title),
            style = MaterialTheme.typography.headlineSmall
        )

        OutlinedTextField(
            value = mobile,
            onValueChange = { input ->
                mobile = input.filter { it.isDigit() }.take(10)
                saved = false
            },
            label = { Text(stringResource(R.string.mobile_number)) },
            placeholder = { Text(stringResource(R.string.mobile_hint)) },
            isError = !isValid,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Button(
            onClick = {
                onSaveMobile(mobile)
                saved = true
            },
            enabled = isValid,
            modifier = Modifier.fillMaxWidth()
        ) { Text(stringResource(R.string.save)) }

        if (saved) {
            Text(
                text = stringResource(R.string.profile_saved),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.secondary
            )
        }

        Text(
            text = stringResource(R.string.google_signin_soon),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Text(
            text = stringResource(R.string.about_version, BuildConfig.VERSION_NAME),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
