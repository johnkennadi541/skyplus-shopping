package com.skyplus.shopping.auth

import android.util.Base64
import org.json.JSONObject

/**
 * The facts inside the Cognito ID token.
 *
 * The token is a JWT: three base64url parts, and the middle one is the claims. Reading them here
 * means the Profile screen can show a **verified** email or phone number without a second API call —
 * Cognito has already proved the user controls that address, which is exactly what a typed field
 * cannot offer.
 *
 * The signature is not checked. That is deliberate and safe: this token is only used to display the
 * user's own details and to identify them to AppSync, which verifies the signature on the server.
 * Anything that trusted these claims for authorisation would need verification here.
 */
data class CognitoClaims(
    val subject: String,
    val email: String,
    val phoneNumber: String,
    val name: String,
) {
    /** Whichever address the user signed up with — the account's identity, in one line. */
    val identifier: String
        get() = email.ifBlank { phoneNumber }

    companion object {
        val EMPTY = CognitoClaims(subject = "", email = "", phoneNumber = "", name = "")

        fun fromIdToken(idToken: String): CognitoClaims {
            val payload =
                runCatching {
                    val parts = idToken.split('.')
                    if (parts.size < 2) return EMPTY
                    // JWT uses base64url without padding; the decoder needs both flags.
                    val json =
                        Base64.decode(parts[1], Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
                    JSONObject(String(json, Charsets.UTF_8))
                }.getOrNull() ?: return EMPTY

            return CognitoClaims(
                subject = payload.optString("sub"),
                email = payload.optString("email"),
                phoneNumber = payload.optString("phone_number"),
                name = payload.optString("name"),
            )
        }
    }
}
