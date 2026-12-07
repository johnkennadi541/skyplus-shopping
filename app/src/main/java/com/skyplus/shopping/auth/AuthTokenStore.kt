package com.skyplus.shopping.auth

import android.content.Context
import androidx.core.content.edit

/**
 * Where the tokens live between launches.
 *
 * SharedPreferences rather than DataStore because this is read on the cold-start path and written
 * only when the session changes. The refresh token is the sensitive one: a stolen one is useless
 * without the pool, but it is still five days of access, so it never leaves the device and is
 * cleared on sign-out.
 *
 * There is no PKCE state here any more: native OTP has no browser round trip, so there is no code
 * verifier to keep between the two halves of a flow.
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

    /** The address that signed in, so the Profile screen can say who rather than just "signed in". */
    var lastIdentifier: String?
        get() = prefs.getString(KEY_IDENTIFIER, null)
        private set(value) = prefs.edit { putString(KEY_IDENTIFIER, value) }

    fun rememberIdentifier(identifier: String) {
        lastIdentifier = identifier
    }

    fun clear() {
        prefs.edit { clear() }
    }

    private companion object {
        const val PREFS = "skyplus_cognito"
        const val KEY_ID = "id_token"
        const val KEY_ACCESS = "access_token"
        const val KEY_REFRESH = "refresh_token"
        const val KEY_EXPIRES = "expires_at"
        const val KEY_IDENTIFIER = "last_identifier"
    }
}
