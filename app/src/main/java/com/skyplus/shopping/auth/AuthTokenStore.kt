package com.skyplus.shopping.auth

import android.content.Context
import androidx.core.content.edit

/**
 * Where the tokens and the account's identity live between launches.
 *
 * SharedPreferences rather than DataStore because this is read on the cold-start path, before the
 * first frame, and written only when the session changes. The refresh token is the sensitive one:
 * a stolen one is useless without the pool, but it is still five days of access, so it never leaves
 * the device and is cleared on sign-out.
 *
 * The claims are cached beside the tokens so the Profile screen can show a verified email or phone
 * before any network call — a cold start with no signal still knows who is signed in.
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

    /** The signed-in account, or null when nobody is. Read from the token, cached for offline. */
    fun claims(): CognitoClaims? {
        val id = tokens()?.idToken ?: return null
        val parsed = CognitoClaims.fromIdToken(id)
        return if (parsed == CognitoClaims.EMPTY) cachedClaims() else parsed
    }

    fun save(tokens: CognitoAuth.Tokens) {
        val claims = CognitoClaims.fromIdToken(tokens.idToken)
        prefs.edit {
            putString(KEY_ID, tokens.idToken)
            putString(KEY_ACCESS, tokens.accessToken)
            tokens.refreshToken?.let { putString(KEY_REFRESH, it) }
            putLong(KEY_EXPIRES, tokens.expiresAtMillis)
            if (claims != CognitoClaims.EMPTY) {
                putString(KEY_SUBJECT, claims.subject)
                putString(KEY_EMAIL, claims.email)
                putString(KEY_PHONE, claims.phoneNumber)
                putString(KEY_NAME, claims.name)
            }
        }
    }

    fun clear() {
        prefs.edit { clear() }
    }

    private fun cachedClaims(): CognitoClaims =
        CognitoClaims(
            subject = prefs.getString(KEY_SUBJECT, "").orEmpty(),
            email = prefs.getString(KEY_EMAIL, "").orEmpty(),
            phoneNumber = prefs.getString(KEY_PHONE, "").orEmpty(),
            name = prefs.getString(KEY_NAME, "").orEmpty(),
        )

    private companion object {
        const val PREFS = "skyplus_cognito"
        const val KEY_ID = "id_token"
        const val KEY_ACCESS = "access_token"
        const val KEY_REFRESH = "refresh_token"
        const val KEY_EXPIRES = "expires_at"
        const val KEY_SUBJECT = "claim_sub"
        const val KEY_EMAIL = "claim_email"
        const val KEY_PHONE = "claim_phone"
        const val KEY_NAME = "claim_name"
    }
}
