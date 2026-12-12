package com.skyplus.shopping.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import com.skyplus.shopping.R
import com.skyplus.shopping.data.HouseholdMember
import com.skyplus.shopping.ui.ShoppingUiState
import com.skyplus.shopping.ui.components.BubbleSheet
import com.skyplus.shopping.ui.components.PillChip
import com.skyplus.shopping.ui.components.PremiumCard
import com.skyplus.shopping.ui.components.SectionHeader
import com.skyplus.shopping.ui.components.HouseholdQr
import com.skyplus.shopping.ui.components.bubble.MemberAvatar
import com.skyplus.shopping.ui.theme.SkyBubble
import com.skyplus.shopping.ui.theme.SkySpacing

/**
 * The household, on its own screen.
 *
 * It used to be a block inside Profile, which made Profile the longest scroll in the app and put
 * the household code — the one thing a new member needs — below three unrelated sections.
 *
 * Nothing here is new behaviour: the code, the member list, the scanner, the join field and both
 * share actions are the same code that lived in ProfileScreen, moved. What is new is that the
 * system back gesture returns to Profile instead of closing the app, which is why the BackHandler
 * is here as well as in the host.
 */
@Composable
fun HouseholdScreen(
    state: ShoppingUiState,
    members: List<HouseholdMember>,
    buildShareText: () -> String,
    onJoinWithCode: (String) -> Unit,
    onBack: () -> Unit,
) {
    var showQr by rememberSaveable { mutableStateOf(false) }
    var joining by rememberSaveable { mutableStateOf(false) }
    var joinCode by rememberSaveable { mutableStateOf("") }
    var joinProblem by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current

    BackHandler { onBack() }

    val scanLauncher = rememberLauncherForActivityResult(ScanContract()) { result ->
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

    val myMemberKey = members.firstOrNull { it.displayName == state.memberName }?.memberKey
        ?: state.memberName

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(SkySpacing.lg),
        verticalArrangement = Arrangement.spacedBy(SkySpacing.md)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(SkySpacing.xs)
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.back)
                )
            }
            Text(
                text = stringResource(R.string.members_title, members.size),
                style = MaterialTheme.typography.headlineSmall
            )
        }

        PremiumCard {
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
            Row(horizontalArrangement = Arrangement.spacedBy(SkySpacing.sm)) {
                PillChip(
                    text = stringResource(R.string.share_with_qr),
                    accent = true,
                    onClick = { showQr = true }
                )
                PillChip(
                    text = stringResource(R.string.share_list),
                    onClick = {
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, buildShareText())
                        }
                        context.startActivity(
                            Intent.createChooser(
                                intent,
                                context.getString(R.string.share_sheet_title)
                            )
                        )
                    }
                )
            }
        }

        SectionHeader(title = stringResource(R.string.members_title, members.size))
        PremiumCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(SkySpacing.md)
            ) {
                members.take(4).forEach { member ->
                    MemberAvatar(
                        name = member.displayName,
                        seed = member.memberKey.hashCode(),
                        size = SkyBubble.Avatar,
                        isMe = member.memberKey == myMemberKey,
                        label = member.displayName
                    )
                }
            }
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

        SectionHeader(title = stringResource(R.string.qr_scan_join))
        PremiumCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(SkySpacing.sm)
            ) {
                PillChip(
                    text = stringResource(R.string.qr_scan_join),
                    onClick = {
                        joinProblem = null
                        try {
                            scanLauncher.launch(
                                ScanOptions().apply {
                                    setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                                    setPrompt("")
                                    setBeepEnabled(false)
                                    // Portrait, and our own square-of-camera screen. Unlocked
                                    // orientation is what made it open sideways.
                                    setOrientationLocked(true)
                                    setCaptureActivity(
                                        com.skyplus.shopping.ui.scan.HouseholdScanActivity::class.java
                                    )
                                }
                            )
                        } catch (error: Throwable) {
                            // No camera, no scanner activity, or a device policy that forbids it.
                            joinProblem = "The scanner could not be opened: " +
                                (error.message ?: "unknown error")
                        }
                    }
                )
                PillChip(
                    text = stringResource(R.string.join_enter_code),
                    onClick = { joining = !joining }
                )
            }

            if (joining) {
                HorizontalDivider()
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
        }

        if (showQr) {
            QrSheet(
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
    }
}

/** The QR on request: big enough to scan, with the code and a share action beside it. */
@Composable
private fun QrSheet(code: String, onDismiss: () -> Unit, onShare: () -> Unit) {
    val qr = remember(code) {
        if (code.isBlank()) null else HouseholdQr.bitmap(code, 512)
    }
    BubbleSheet(
        title = stringResource(R.string.share_with_qr),
        onDismiss = onDismiss,
        actionLabel = stringResource(R.string.share_list),
        onAction = onShare
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(SkySpacing.md),
            modifier = Modifier.fillMaxWidth()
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
    }
}
