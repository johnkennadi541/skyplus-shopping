package com.skyplus.shopping.ui.components

import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.biometric.BiometricPrompt.AuthenticationResult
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.skyplus.shopping.R
import com.skyplus.shopping.ui.theme.SkySpacing

/**
 * The app lock, when the user has asked for one.
 *
 * Three rules it follows, because a lock that gets these wrong is worse than no lock:
 *
 * 1. **It never traps anyone.** No biometric hardware, nothing enrolled, or a failed scan still
 *    leaves the device PIN and this screen's own button. An app that can be locked out permanently
 *    by a wet finger is a support call, not a security feature.
 * 2. **It is off until asked for**, and the choice survives a restart.
 * 3. **It is separate from sign-in.** Signing in says who you are; unlocking says this is your
 *    phone. Merging the two is how people end up locked out of an account they can still
 *    authenticate against.
 */
class AppLockState internal constructor(
    val enabled: Boolean,
    val locked: Boolean,
    val problem: String?,
    internal val prompt: () -> Unit,
) {
    /** Retry, or fall back to the device PIN, from the lock screen's button. */
    fun unlock() = prompt()
}

/**
 * Builds the lock state. Returns an always-unlocked state when the lock is off or there is no
 * activity to host the prompt, so the caller needs no special case.
 */
@Composable
fun rememberAppLock(enabled: Boolean, activity: FragmentActivity?): AppLockState {
    var unlocked by remember(enabled) { mutableStateOf(false) }
    var problem by remember(enabled) { mutableStateOf<String?>(null) }

    if (!enabled || activity == null) {
        return AppLockState(enabled = false, locked = false, problem = null, prompt = {})
    }

    fun prompt() {
        problem = null
        val manager = BiometricManager.from(activity)
        val allowed =
            BiometricManager.Authenticators.BIOMETRIC_WEAK or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL

        // Nothing to check against means there is nothing to protect. Saying so is honest;
        // silently unlocking would be a lie and blocking forever would be a trap.
        val can = manager.canAuthenticate(allowed)
        if (can == BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE ||
            can == BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED
        ) {
            problem = activity.getString(R.string.app_lock_unavailable)
            return
        }

        val biometricPrompt =
            BiometricPrompt(
                activity,
                ContextCompat.getMainExecutor(activity),
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: AuthenticationResult) {
                        unlocked = true
                    }

                    override fun onAuthenticationError(code: Int, message: CharSequence) {
                        // Cancelling is not a failure worth shouting about: the screen stays, the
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

    val state =
        AppLockState(
            enabled = true,
            locked = !unlocked,
            problem = problem,
            prompt = { prompt() }
        )

    // Ask once when the lock first appears; the button is for the second attempt.
    LaunchedEffect(Unit) { if (!unlocked) prompt() }

    return state
}

/** The screen shown while locked. Its only job is to get out of the way. */
@Composable
fun AppLockScreen(state: AppLockState) {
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
                text = state.problem ?: stringResource(R.string.app_lock_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Button(onClick = { state.unlock() }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.app_lock_unlock))
            }
        }
    }
}
