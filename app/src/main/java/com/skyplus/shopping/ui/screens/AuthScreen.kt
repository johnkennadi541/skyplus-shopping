package com.skyplus.shopping.ui.screens

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.skyplus.shopping.R
import com.skyplus.shopping.auth.AuthTokenStore
import com.skyplus.shopping.auth.CognitoNativeAuth
import com.skyplus.shopping.ui.theme.SkySpacing
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Sign in with a code sent to an email address or a phone number.
 *
 * One screen with two steps rather than two screens: the second step only makes sense as the
 * continuation of the first, and a back button that loses the address the user just typed is a
 * worse experience than one screen that changes shape.
 *
 * The account is optional throughout — the household code still works for anyone who never signs
 * in — so the copy says so and the close button is always there.
 */
@Composable
fun AuthScreen(
    store: AuthTokenStore,
    onClose: () -> Unit,
    onSignedIn: () -> Unit,
    canDismiss: Boolean = true,
) {
    var usePhone by remember { mutableStateOf(false) }
    var identifier by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var step by remember { mutableStateOf(Step.ENTRY) }
    var pending by remember { mutableStateOf<CognitoNativeAuth.Step.CodeSent?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var lastDetail by remember { mutableStateOf<String?>(null) }
    var resendSeconds by remember { mutableIntStateOf(0) }

    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val channel =
        if (usePhone) CognitoNativeAuth.Channel.SMS else CognitoNativeAuth.Channel.EMAIL

    // A countdown instead of an always-live resend: the tap that does nothing for thirty seconds is
    // better than the tap that silently fails because Cognito is rate limiting.
    LaunchedEffect(resendSeconds) {
        if (resendSeconds > 0) {
            delay(1000)
            resendSeconds -= 1
        }
    }

    fun sendCode() {
        val clean = if (usePhone) normalisePhone(identifier) else identifier.trim()
        if (clean.isBlank()) return
        busy = true
        error = null
        scope.launch {
            when (val result = CognitoNativeAuth.requestCode(clean, channel)) {
                is CognitoNativeAuth.Step.CodeSent -> {
                    pending = result
                    identifier = clean
                    step = Step.CODE
                    resendSeconds = 30
                }
                // The message is resolved here, outside composition, so this lambda never calls a
                // @Composable function: that is what the compiler forbids, and it is right to.
                is CognitoNativeAuth.Step.Failed -> {
                    error = messageFor(context, result)
                    lastDetail = result.detail
                }
                is CognitoNativeAuth.Step.SignedIn -> {
                    store.save(result.tokens)
                    onSignedIn()
                }
            }
            busy = false
        }
    }

    fun verify() {
        val current = pending ?: return
        busy = true
        error = null
        scope.launch {
            val result =
                CognitoNativeAuth.verifyCode(
                    identifier = current.identifier,
                    code = code.trim(),
                    channel = current.channel,
                    signUp = current.signUp,
                    challengeName = current.challengeName,
                    session = current.session,
                )
            when (result) {
                is CognitoNativeAuth.Step.SignedIn -> {
                    store.save(result.tokens)
                    onSignedIn()
                }
                is CognitoNativeAuth.Step.Failed -> {
                    error = messageFor(context, result)
                    lastDetail = result.detail
                }
                is CognitoNativeAuth.Step.CodeSent -> error = null
            }
            busy = false
        }
    }

    fun resend() {
        val current = pending ?: return
        busy = true
        error = null
        scope.launch {
            when (
                val result =
                    CognitoNativeAuth.resendCode(
                        current.identifier,
                        current.channel,
                        current.signUp,
                    )
            ) {
                is CognitoNativeAuth.Step.CodeSent -> {
                    pending = result
                    resendSeconds = 30
                }
                is CognitoNativeAuth.Step.Failed -> {
                    error = messageFor(context, result)
                    lastDetail = result.detail
                }
                is CognitoNativeAuth.Step.SignedIn -> Unit
            }
            busy = false
        }
    }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                // Scrolls rather than clipping: with the keyboard up, a short phone cannot show
                // every field, and a form that cannot be scrolled is a form that cannot be filled.
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(SkySpacing.xl),
            verticalArrangement = Arrangement.spacedBy(SkySpacing.md, Alignment.CenterVertically),
        ) {
            Text(
                text = stringResource(R.string.auth_title),
                style = MaterialTheme.typography.headlineSmall,
            )
            Text(
                text = stringResource(R.string.auth_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (step == Step.ENTRY) {
                Row(horizontalArrangement = Arrangement.spacedBy(SkySpacing.sm)) {
                    FilterChip(
                        selected = !usePhone,
                        onClick = {
                            usePhone = false
                            error = null
                        },
                        label = { Text(stringResource(R.string.auth_email)) },
                    )
                    FilterChip(
                        selected = usePhone,
                        onClick = {
                            usePhone = true
                            error = null
                        },
                        label = { Text(stringResource(R.string.auth_phone)) },
                    )
                }

                if (usePhone) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(SkySpacing.sm),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // India only, so this is a label rather than a picker: a list of two hundred
                        // countries to choose from one of them is worse than a fixed prefix.
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = MaterialTheme.shapes.small,
                        ) {
                            Text(
                                text = stringResource(R.string.auth_country_code),
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.padding(
                                    horizontal = SkySpacing.md,
                                    vertical = SkySpacing.sm,
                                ),
                            )
                        }
                        OutlinedTextField(
                            value = identifier,
                            onValueChange = { input ->
                                identifier = input.filter { it.isDigit() }.take(10)
                            },
                            label = { Text(stringResource(R.string.auth_phone_label)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                } else {
                    OutlinedTextField(
                        value = identifier,
                        onValueChange = { identifier = it },
                        label = { Text(stringResource(R.string.auth_email_label)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                Button(
                    onClick = { sendCode() },
                    enabled = !busy && identifier.isNotBlank(),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (busy) {
                        CircularProgressIndicator(modifier = Modifier.width(20.dp))
                    } else {
                        Text(stringResource(R.string.auth_send_code))
                    }
                }
            } else {
                Text(
                    text =
                        pending?.destination?.let { stringResource(R.string.auth_code_sent_to, it) }
                            ?: stringResource(R.string.auth_code_sent, identifier),
                    style = MaterialTheme.typography.bodyMedium,
                )
                OutlinedTextField(
                    value = code,
                    // Cognito's email code is not always six digits - this pool sends eight. The
                    // field accepts up to ten and the button enables at four, so the app never
                    // argues with a code the server actually issued.
                    onValueChange = { input -> code = input.filter { it.isDigit() }.take(10) },
                    label = { Text(stringResource(R.string.auth_code_label)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth(),
                )
                Button(
                    onClick = { verify() },
                    enabled = !busy && code.length >= 4,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (busy) {
                        CircularProgressIndicator(modifier = Modifier.width(20.dp))
                    } else {
                        Text(stringResource(R.string.auth_verify))
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(SkySpacing.sm)) {
                    TextButton(onClick = { resend() }, enabled = resendSeconds == 0 && !busy) {
                        Text(
                            if (resendSeconds > 0) {
                                stringResource(R.string.auth_resend_in, resendSeconds)
                            } else {
                                stringResource(R.string.auth_resend)
                            }
                        )
                    }
                    TextButton(
                        onClick = {
                            step = Step.ENTRY
                            code = ""
                            pending = null
                            error = null
                        }
                    ) { Text(stringResource(R.string.auth_change)) }
                }
            }

            error?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            // The raw reason Cognito gave, when there is one. This screen is the only place the
            // cause can be seen: without it, every failure looks like the same silent nothing.
            lastDetail?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (canDismiss) {
                OutlinedButton(onClick = onClose, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.close))
                }
            } else {
                // No way past this screen on a fresh install: the account is how the list is kept.
                // The line says what happens to a list that already exists, because the person
                // reading it may have one and is right to worry about it.
                Text(
                    text = stringResource(R.string.auth_required_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private enum class Step { ENTRY, CODE }

/** +91 numbers are stored as E.164, which is what Cognito expects as a username. */
private fun normalisePhone(raw: String): String {
    val digits = raw.filter { it.isDigit() }
    return when {
        digits.length == 10 -> "+91$digits"
        digits.startsWith("91") && digits.length == 12 -> "+$digits"
        else -> "+$digits"
    }
}

/**
 * Turns a failure into a sentence.
 *
 * Deliberately **not** @Composable: it is called from inside a coroutine, and a composable call
 * there is exactly what the compiler refuses. Taking a Context instead of reading stringResource
 * keeps the mapping in one place and keeps the coroutine plain Kotlin.
 */
private fun messageFor(context: Context, failure: CognitoNativeAuth.Step.Failed): String {
    val res =
        when (failure.reason) {
            CognitoNativeAuth.Reason.CODE_WRONG -> R.string.auth_error_code_wrong
            CognitoNativeAuth.Reason.CODE_EXPIRED -> R.string.auth_error_code_expired
            CognitoNativeAuth.Reason.RATE_LIMITED -> R.string.auth_error_rate_limited
            CognitoNativeAuth.Reason.NETWORK -> R.string.auth_error_network
            CognitoNativeAuth.Reason.INVALID_INPUT -> R.string.auth_error_invalid
            CognitoNativeAuth.Reason.USER_NOT_FOUND -> R.string.auth_error_not_found
            CognitoNativeAuth.Reason.ALREADY_EXISTS -> R.string.auth_error_exists
            CognitoNativeAuth.Reason.NOT_CONFIRMED -> R.string.auth_error_not_confirmed
            CognitoNativeAuth.Reason.UNKNOWN -> R.string.auth_error_unknown
        }
    return context.getString(res)
}
