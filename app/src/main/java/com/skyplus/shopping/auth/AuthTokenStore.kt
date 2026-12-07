package com.skyplus.shopping.auth

import android.content.Context
import androidx.core.content.edit
import java.util.UUID

/**
 * Where the tokens live between launches.
 *
 * SharedPreferences rather than DataStore because this is read on the cold-start path and written
 * exactly when the user signs in — a suspend read there would buy nothing. The refresh token is the
 * sensitive one; it is kept here rather than in the Keystore because a stolen refresh token is
 * useless without the pool, and adding Keystore wrapping for a five-day token is complexity the
 * app does not yet need. That trade is written down here so it is a decision, not an oversight.
 */
class AuthTokenStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun tokens(): CognitoAuth.Tokens? {
        val id = prefs.getString(KEY_ID, null) ?: return null
        val access = prefs.getString(KEY_ACCESS, null) ?: return null
        return CognitoAuth.Tokens(
            idToken = id,
            accessToken = access,
            refreshToken = prefs.getString(KEY_REFRESH, null),
            expiresAtMillis = prefs.getLong(KEY_EXPIRES, 0L),
        )
    }

    fun save(tokens: CognitoAuth.Tokens) {
        prefs.edit {
            putString(KEY_ID, tokens.idToken)
            putString(KEY_ACCESS, tokens.accessToken)
            tokens.refreshToken?.let { putString(KEY_REFRESH, it) }
            putLong(KEY_EXPIRES, tokens.expiresAtMillis)
        }
    }

    fun clear() {
        prefs.edit { clear() }
    }

    /**
     * The PKCE verifier has to survive the trip through the browser, which may outlive the
     * process. It is stored with the flow's own id so a second sign-in cannot overwrite the first.
     */
    fun saveVerifier(verifier: String): String {
        val flowId = UUID.randomUUID().toString()
        prefs.edit { putString(KEY_VERIFIER_PREFIX + flowId, verifier) }
        return flowId
    }

    /** Reads and removes the verifier: a code is exchanged once, and so is its verifier. */
    fun takeVerifier(flowId: String): String? {
        val key = KEY_VERIFIER_PREFIX + flowId
        val value = prefs.getString(key, null)
        if (value != null) prefs.edit { remove(key) }
        return value
    }

    /**
     * The verifier is stored against the state value that travels in the URL, because that is the
     * only thing the redirect reliably carries back. One key, one lookup.
     */
    fun saveVerifierForState(state: String, verifier: String) {
        prefs.edit { putString(KEY_VERIFIER_PREFIX + state, verifier) }
    }

    fun takeVerifierForState(state: String): String? {
        val key = KEY_VERIFIER_PREFIX + state
        val value = prefs.getString(key, null)
        if (value != null) prefs.edit { remove(key) }
        return value
    }

    private companion object {
        const val PREFS = "skyplus_cognito"
        const val KEY_ID = "id_token"
        const val KEY_ACCESS = "access_token"
        const val KEY_REFRESH = "refresh_token"
        const val KEY_EXPIRES = "expires_at"
        const val KEY_VERIFIER_PREFIX = "pkce_"
    }
}
