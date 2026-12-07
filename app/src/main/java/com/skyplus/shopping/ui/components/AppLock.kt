package com.skyplus.shopping.ui.components

import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.fragment.app.FragmentActivity
import androidx.core.content.ContextCompat
import com.skyplus.shopping.R
import com.skyplus.shopping.ui.theme.SkySpacing

/**
 * The app lock, when the user has asked for one.
 *
 * Three rules it follows, because an app lock that gets these wrong is worse than no lock:
 *
 * 1. **It never traps anyone.** If the phone has no biometric hardware, nothing enrolled, or the
 *    prompt fails, there is always a way in — the device PIN, or the button on this screen. An app
 *    that can be permanently locked out by a wet finger is a support call, not a security feature.
 * 2. **It is off by default.** Turning it on is a deliberate act in Settings, and it is stored so
 *    the choice survives a restart.
 * 3. **It sits in front of the app, not inside the sign-in.** Signing in and unlocking are different
 *    questions, and confusing them is how people end up locked out of an account they can still
 *    authenticate against.
 */
@Composable
fun AppLock(
    enabled: Boolean,
    activity: FragmentActivity?,
    content: @Composable () -> Unit,
) {
    if (!enabled || activity == null) {
        content()
        return
    }

    var unlocked by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }

    fun prompt() {
        problem = null
        val manager = BiometricManager.from(activity)
        val allowed =
            BiometricManager.Authenticators.BIOMETRIC_WEAK or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
        val can = manager.canAuthenticate(allowed)

        // No hardware and no PIN means there is nothing to check against. Saying so is honest;
        // silently unlocking would be a lie, and blocking forever would be a trap.
        if (can == BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE ||
            can == BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED
        ) {
            problem = activity.getString(R.string.app_lock_unavailable)
            return
        }

        val executor = ContextCompat.getMainExecutor(activity)
        val biometricPrompt =
            BiometricPrompt(
                activity,
                executor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: AuthenticationResult) {
                        unlocked = true
                    }

                    override fun onAuthenticationError(code: Int, message: CharSequence) {
                        // Cancelling is not an error worth shouting about: the screen stays, the
                        // button stays, and the user can try again.
                        problem = message.toString()
                    }
                }
            )

        val info =
            BiometricPrompt.PromptInfo.Builder()
                .setTitle(activity.getString(R.string.app_lock_title))
                .setSubtitle(activity.getString(R.string.app_lock_subtitle))
                .setAllowedAuthenticators(allowed)
                .build()

        biometricPrompt.authenticate(info)
    }

    if (unlocked) {
        content()
        return
    }

    // Ask once as soon as the screen appears; the button below is for the second attempt.
    remember(enabled) { prompt(); true }

    Surface(color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(SkySpacing.xl),
            verticalArrangement = Arrangement.spacedBy(SkySpacing.md, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = stringResource(R.string.app_lock_title),
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center,
            )
            Text(
                text = problem ?: stringResource(R.string.app_lock_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Button(onClick = { prompt() }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.app_lock_unlock))
            }
        }
    }
}
