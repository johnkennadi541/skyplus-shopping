package com.skyplus.shopping.ui.screens

import android.content.Intent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.Image
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.runtime.remember
import com.skyplus.shopping.ui.components.HouseholdQr
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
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
    buildShareText: () -> String,
    onSignIn: () -> Unit = {},
    onSignOut: () -> Unit = {},
    isSignedIn: Boolean = false,
    isSignInAvailable: Boolean = false,
    accountIdentifier: String = "",
    accountIsVerified: Boolean = false,
    themeMode: String = "system",
    onThemeChange: (String) -> Unit = {},
    notificationSound: String = "default",
    onNotificationSoundChange: (String) -> Unit = {},
    members: List<com.skyplus.shopping.data.HouseholdMember> = emptyList(),
    biometricLock: Boolean = false,
    onBiometricLockChange: (Boolean) -> Unit = {},
    onJoinWithCode: (String) -> Unit = {}
) {
    var name by rememberSaveable(state.memberName) { mutableStateOf(state.memberName) }
    var mobile by rememberSaveable(state.mobileNumber) { mutableStateOf(state.mobileNumber) }
    var saved by rememberSaveable { mutableStateOf(false) }
    // Read mode by default. An editable field that is always open makes a finished profile look
    // unfinished, and leaves the user unsure whether their name was ever saved.
    var editing by rememberSaveable(state.memberName) { mutableStateOf(state.memberName.isBlank()) }
    var showQr by rememberSaveable { mutableStateOf(false) }
    var joining by rememberSaveable { mutableStateOf(false) }
    var joinCode by rememberSaveable { mutableStateOf("") }
    var joinProblem by remember { mutableStateOf<String?>(null) }

    val scanLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        com.journeyapps.barcodescanner.ScanContract()
    ) { result ->
        val scanned = HouseholdQr.codeFromScan(result.contents)
        when {
            scanned == null && result.contents != null ->
                joinProblem = "That is not a SkyPlus household code."
            scanned != null -> {
                joinProblem = null
                onJoinWithCode(scanned)
            }
            // A cancel is not a failure, and saying so would be a small lie.
            else -> Unit
        }
    }
    val context = LocalContext.current
    val isMobileValid = mobile.isEmpty() || mobile.length == 10

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("screen_profile")
            .verticalScroll(rememberScrollState())
            .padding(SkySpacing.lg),
        verticalArrangement = Arrangement.spacedBy(SkySpacing.lg)
    ) {
        Text(
            text = stringResource(R.string.profile_title),
            style = MaterialTheme.typography.headlineSmall
        )

        if (!editing) {
            ProfileHeader(
                name = state.memberName.ifBlank { stringResource(R.string.profile_no_name) },
                account = accountIdentifier,
                verified = accountIsVerified,
                onEdit = { editing = true }
            )
        } else {
            OutlinedTextField(
                value = name,
                onValueChange = { input ->
                    name = input.take(30)
                    saved = false
                },
                label = { Text(stringResource(R.string.profile_display_name)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (accountIsVerified && accountIdentifier.isNotBlank()) {
            // The account is the source of truth: Cognito has already proved the user controls this
            // address, which a typed field cannot claim. Editing it here would let the app show a
            // number that was never verified.
            Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = androidx.compose.ui.graphics.Color.Transparent
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            border = null,
            shape = androidx.compose.foundation.shape.RoundedCornerShape(0.dp)
        ) {
                Column(
                    modifier = Modifier.padding(SkySpacing.lg),
                    verticalArrangement = Arrangement.spacedBy(SkySpacing.xs)
                ) {
                    Text(
                        text = stringResource(R.string.profile_account),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = accountIdentifier,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = stringResource(R.string.profile_verified),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        } else {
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
        }

        if (editing) {
            Button(
                onClick = {
                    onSaveName(name)
                    onSaveMobile(mobile)
                    saved = true
                    // Collapse back to the card: saving should end the edit, not leave the user
                    // wondering whether it took.
                    editing = false
                },
                enabled = name.isNotBlank() && isMobileValid,
                modifier = Modifier.fillMaxWidth()
            ) { Text(stringResource(R.string.save)) }
        }

        if (saved) {
            Text(
                text = stringResource(R.string.profile_saved),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.secondary
            )
        }

        // Settings live on Profile rather than a sixth tab: they are opened rarely, and a tab that
        // is visited once a month costs a permanent slot on every screen.
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = androidx.compose.ui.graphics.Color.Transparent
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            border = null,
            shape = androidx.compose.foundation.shape.RoundedCornerShape(0.dp)
        ) {
            Column(
                modifier = Modifier.padding(SkySpacing.lg),
                verticalArrangement = Arrangement.spacedBy(SkySpacing.sm)
            ) {
                Text(
                    text = stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.titleMedium
                )

                Text(
                    text = stringResource(R.string.settings_theme),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(SkySpacing.sm)) {
                    listOf(
                        "system" to R.string.settings_theme_system,
                        "light" to R.string.settings_theme_light,
                        "dark" to R.string.settings_theme_dark
                    ).forEach { (key, label) ->
                        FilterChip(
                            selected = themeMode == key,
                            onClick = { onThemeChange(key) },
                            label = { Text(stringResource(label)) }
                        )
                    }
                }

                HorizontalDivider()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.settings_app_lock),
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = stringResource(R.string.settings_app_lock_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = biometricLock, onCheckedChange = onBiometricLockChange)
                }

                HorizontalDivider()

                Text(
                    text = stringResource(R.string.settings_sound),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(SkySpacing.sm)) {
                    FilterChip(
                        selected = notificationSound == "default",
                        onClick = { onNotificationSoundChange("default") },
                        label = { Text(stringResource(R.string.settings_sound_default)) }
                    )
                    FilterChip(
                        selected = notificationSound == "silent",
                        onClick = { onNotificationSoundChange("silent") },
                        label = { Text(stringResource(R.string.settings_sound_silent)) }
                    )
                }
                Text(
                    text = stringResource(R.string.settings_sound_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = androidx.compose.ui.graphics.Color.Transparent
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            border = null,
            shape = androidx.compose.foundation.shape.RoundedCornerShape(0.dp)
        ) {
            Column(
                modifier = Modifier.padding(SkySpacing.lg),
                verticalArrangement = Arrangement.spacedBy(SkySpacing.sm)
            ) {
                Text(
                    text = if (isSignedIn) stringResource(R.string.signin_signed_in_as)
                    else stringResource(R.string.auth_title),
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = stringResource(R.string.signin_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                when {
                    isSignedIn ->
                        // An outlined button inherits the outline colour, which on this surface
                        // rendered as dark blue on dark grey - present, unreadable, and easy to
                        // mistake for a disabled control.
                        OutlinedButton(
                            onClick = onSignOut,
                            modifier = Modifier.fillMaxWidth(),
                            colors =
                                ButtonDefaults.outlinedButtonColors(
                                    contentColor = MaterialTheme.colorScheme.error
                                )
                        ) {
                            Text(stringResource(R.string.signin_out))
                        }
                    isSignInAvailable ->
                        Button(onClick = onSignIn, modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.auth_open))
                        }
                    else ->
                        Text(
                            text = stringResource(R.string.auth_error_unknown),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = androidx.compose.ui.graphics.Color.Transparent
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            border = null,
            shape = androidx.compose.foundation.shape.RoundedCornerShape(0.dp)
        ) {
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
                if (members.isNotEmpty()) {
                    HorizontalDivider()
                    Text(
                        text = stringResource(R.string.members_title, members.size),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    members.forEach { member ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = member.displayName,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Text(
                                text =
                                    if (member.isOwner) stringResource(R.string.member_owner)
                                    else stringResource(R.string.member_role),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // The QR is not shown here any more. A code sitting open on the profile screen is
                // a screen someone can photograph across a room, and it pushed everything else
                // down. It opens on request instead.
                Spacer(Modifier.height(SkySpacing.xs))

                Text(
                    text = stringResource(R.string.household_created),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        OutlinedButton(
            onClick = {
                joinProblem = null
                try {
                    scanLauncher.launch(
                        com.journeyapps.barcodescanner.ScanOptions().apply {
                            setDesiredBarcodeFormats(
                                com.journeyapps.barcodescanner.ScanOptions.QR_CODE
                            )
                            setPrompt("Point the camera at the household QR")
                            setBeepEnabled(false)
                            setOrientationLocked(false)
                        }
                    )
                } catch (error: Throwable) {
                    // No camera, no scanner activity, or a device policy that forbids it.
                    joinProblem = "The scanner could not be opened: " +
                        (error.message ?: "unknown error")
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text(stringResource(R.string.qr_scan_join)) }

        TextButton(onClick = { joining = !joining }) {
            Text(stringResource(R.string.join_enter_code))
        }

        if (joining) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(SkySpacing.sm)
            ) {
                OutlinedTextField(
                    value = joinCode,
                    onValueChange = { joinCode = it.uppercase().take(12) },
                    label = { Text(stringResource(R.string.household_code)) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    enabled = joinCode.isNotBlank(),
                    onClick = {
                        joinProblem = null
                        onJoinWithCode(joinCode)
                        joinCode = ""
                        joining = false
                    }
                ) { Text(stringResource(R.string.join)) }
            }
        }

        joinProblem?.let { message ->
            Text(
                text = message,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(SkySpacing.sm)
        ) {
            OutlinedButton(
                onClick = { showQr = true },
                modifier = Modifier.weight(1f)
            ) { Text(stringResource(R.string.share_with_qr)) }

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
                modifier = Modifier.weight(1f)
            ) { Text(stringResource(R.string.share_list)) }
        }

        if (showQr) {
            QrDialog(
                code = state.householdCode,
                onDismiss = { showQr = false },
                onShare = {
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, buildShareText())
                    }
                    context.startActivity(
                        Intent.createChooser(intent, context.getString(R.string.share_sheet_title))
                    )
                }
            )
        }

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

/**
 * The profile as it reads once it is set: a name, a verified account, and one way to change either.
 *
 * Read mode exists because an always-open text field makes a finished profile look unfinished — the
 * user cannot tell whether what they typed months ago was ever saved.
 */
@Composable
private fun ProfileHeader(
    name: String,
    account: String,
    verified: Boolean,
    onEdit: () -> Unit,
) {
    Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = androidx.compose.ui.graphics.Color.Transparent
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            border = null,
            shape = androidx.compose.foundation.shape.RoundedCornerShape(0.dp)
        ) {
        Row(
            modifier = Modifier.padding(SkySpacing.lg),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(SkySpacing.md),
        ) {
            // Initials rather than a photo: there is no upload, and a grey circle with two letters
            // is honest about that.
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(56.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = initialsOf(name),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(text = name, style = MaterialTheme.typography.titleMedium)
                if (account.isNotBlank()) {
                    Text(
                        text = account,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (verified) {
                    Text(
                        text = stringResource(R.string.profile_verified),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
            TextButton(onClick = onEdit) { Text(stringResource(R.string.edit)) }
        }
    }
}

/** "John Kennadi" becomes "JK"; one word becomes its first letter; nothing becomes "?". */
private fun initialsOf(name: String): String {
    val parts = name.trim().split(' ').filter { it.isNotBlank() }
    return when {
        parts.isEmpty() -> "?"
        parts.size == 1 -> parts.first().take(1).uppercase()
        else -> (parts.first().take(1) + parts.last().take(1)).uppercase()
    }
}

/** The QR on request: big enough to scan, with the code and a share action beside it. */
@Composable
private fun QrDialog(code: String, onDismiss: () -> Unit, onShare: () -> Unit) {
    val qr = remember(code) {
        if (code.isBlank()) null else HouseholdQr.bitmap(code, 512)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.share_with_qr)) },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(SkySpacing.md),
                modifier = Modifier.fillMaxWidth(),
            ) {
                qr?.let {
                    Image(
                        bitmap = it.asImageBitmap(),
                        contentDescription = stringResource(R.string.qr_household_description),
                        modifier = Modifier.size(220.dp)
                    )
                }
                Text(
                    text = code,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = stringResource(R.string.qr_scan_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        },
        confirmButton = {
            Button(onClick = onShare) { Text(stringResource(R.string.share_list)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) }
        },
    )
}
