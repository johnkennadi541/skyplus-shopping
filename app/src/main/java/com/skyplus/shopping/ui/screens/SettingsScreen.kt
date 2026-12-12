package com.skyplus.shopping.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.skyplus.shopping.R
import com.skyplus.shopping.ui.components.PillChip
import com.skyplus.shopping.ui.components.PremiumCard
import com.skyplus.shopping.ui.theme.SkySpacing

/**
 * Settings, on its own screen.
 *
 * These three controls used to sit in the middle of Profile, between the household code and the
 * account block, which meant the two things a profile is actually for — who you are, and who you
 * share a list with — were separated by a switch most people touch once.
 *
 * Nothing here is new behaviour. The theme pills, the app lock switch and the sound pills are the
 * same controls, with the same callbacks, moved out. The screen holds no state of its own: every
 * value arrives as a parameter and every change leaves through a callback, so there is exactly one
 * copy of the truth, still in the view model.
 */
@Composable
fun SettingsScreen(
    themeMode: String,
    onThemeChange: (String) -> Unit,
    notificationSound: String,
    onNotificationSoundChange: (String) -> Unit,
    biometricLock: Boolean,
    onBiometricLockChange: (Boolean) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }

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
                text = stringResource(R.string.settings_title),
                style = MaterialTheme.typography.headlineSmall
            )
        }

        PremiumCard {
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
                    PillChip(
                        text = stringResource(label),
                        selected = themeMode == key,
                        onClick = { onThemeChange(key) }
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
                PillChip(
                    text = stringResource(R.string.settings_sound_default),
                    selected = notificationSound == "default",
                    onClick = { onNotificationSoundChange("default") }
                )
                PillChip(
                    text = stringResource(R.string.settings_sound_silent),
                    selected = notificationSound == "silent",
                    onClick = { onNotificationSoundChange("silent") }
                )
            }
            Text(
                text = stringResource(R.string.settings_sound_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
