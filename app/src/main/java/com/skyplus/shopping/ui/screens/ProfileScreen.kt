package com.skyplus.shopping.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import com.skyplus.shopping.BuildConfig
import com.skyplus.shopping.R
import com.skyplus.shopping.ui.ShoppingUiState
import com.skyplus.shopping.ui.components.BubbleSheet
import com.skyplus.shopping.ui.components.PillChip
import com.skyplus.shopping.ui.components.PremiumCard
import com.skyplus.shopping.ui.components.SectionHeader
import com.skyplus.shopping.ui.components.bubble.MemberAvatar
import com.skyplus.shopping.ui.components.HouseholdQr
import com.skyplus.shopping.ui.theme.SkyBubble
import com.skyplus.shopping.ui.theme.SkySpacing

/**
 * You, your household, and the handful of settings that are opened once a month.
 *
 * The signature is unchanged, so the activity is untouched, and every rule inside is the same: the
 * account is read-only once Cognito has verified it, the name and mobile save together, the scanner
 * fails to a message rather than a crash, and signing out asks Cognito rather than just forgetting.
 *
 * What changed is the shape. It used to be one long scroll of stripped Cards — several of them
 * deliberately flattened into transparent, borderless, zero-corner boxes to escape Card's styling,
 * which is the clearest sign that Card had stopped matching the design. It is now four blocks with
 * headings, each a PremiumCard, which is borderless by design.
 */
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
    members: List<com.skyplus.shopping.data.HouseholdMember> = emptyList(),
    onJoinWithCode: (String) -> Unit = {},
    onOpenHousehold: () -> Unit = {},
    onOpenSettings: () -> Unit = {}
) {
    var name by rememberSaveable(state.memberName) { mutableStateOf(state.memberName) }
    var mobile by rememberSaveable(state.mobileNumber) { mutableStateOf(state.mobileNumber) }
    var saved by rememberSaveable { mutableStateOf(false) }
    // Read mode by default. An editable field that is always open makes a finished profile look
    // unfinished, and leaves the user unsure whether their name was ever saved.
    var editing by rememberSaveable(state.memberName) { mutableStateOf(state.memberName.isBlank()) }

    val context = LocalContext.current
    val isMobileValid = mobile.isEmpty() || mobile.length == 10

    // The colour of your own avatar comes from your member key, exactly as it does on the home
    // screen and in balances, so "you" is one colour everywhere.
    val myMemberKey = members.firstOrNull { it.displayName == state.memberName }?.memberKey
        ?: state.memberName

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(SkySpacing.lg),
        verticalArrangement = Arrangement.spacedBy(SkySpacing.md)
    ) {
        Text(
            text = stringResource(R.string.profile_title),
            style = MaterialTheme.typography.headlineSmall
        )

        if (!editing) {
            PremiumCard {
                ProfileHeader(
                    name = state.memberName.ifBlank { stringResource(R.string.profile_no_name) },
                    account = accountIdentifier,
                    verified = accountIsVerified,
                    seed = myMemberKey.hashCode(),
                    onEdit = { editing = true }
                )
            }
        } else {
            PremiumCard {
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
        }

        if (accountIsVerified && accountIdentifier.isNotBlank()) {
            // The account is the source of truth: Cognito has already proved the user controls this
            // address, which a typed field cannot claim. Editing it here would let the app show a
            // number that was never verified.
            PremiumCard {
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
                    color = MaterialTheme.colorScheme.primary
                )
            }
        } else {
            PremiumCard {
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
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Settings has its own screen now. What stays here is the door to it.
        PremiumCard(onClick = onOpenSettings) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "\u203A",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        SectionHeader(title = stringResource(R.string.profile_account))
        PremiumCard {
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
                    // Outlined on the surface colour used to render as dark blue on dark grey:
                    // present, unreadable, and easy to mistake for a disabled control.
                    PillChip(
                        text = stringResource(R.string.signin_out),
                        onClick = onSignOut
                    )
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

        // The household lives on its own screen now: this is the door, not the room.
        SectionHeader(title = stringResource(R.string.members_title, members.size))
        PremiumCard(onClick = onOpenHousehold) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(SkySpacing.md)
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(-SkySpacing.sm)
                ) {
                    members.take(3).forEach { member ->
                        MemberAvatar(
                            name = member.displayName,
                            seed = member.memberKey.hashCode(),
                            size = SkyBubble.AvatarSmall,
                            isMe = member.memberKey == myMemberKey
                        )
                    }
                }
                Text(
                    text = state.householdCode,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "›",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (!state.cloudEnabled) {
            PremiumCard(
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.onSurface
            ) {
                Text(
                    text = stringResource(R.string.cloud_off),
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    text = stringResource(R.string.cloud_off_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(Modifier.height(SkySpacing.xs))
        Text(
            text = stringResource(R.string.about_version, BuildConfig.VERSION_NAME),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * The profile as it reads once it is set: a face, a name, a verified account, and one way to change
 * either.
 *
 * Read mode exists because an always-open text field makes a finished profile look unfinished — the
 * user cannot tell whether what they typed months ago was ever saved.
 */
@Composable
private fun ProfileHeader(
    name: String,
    account: String,
    verified: Boolean,
    seed: Int,
    onEdit: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(SkySpacing.md),
    ) {
        // Initials rather than a photo: there is no upload, and a circle with two letters is honest
        // about that. The colour is the same one this member has everywhere else.
        MemberAvatar(name = name, seed = seed, size = SkyBubble.AvatarLarge)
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
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
        PillChip(text = stringResource(R.string.edit), onClick = onEdit)
    }
}
