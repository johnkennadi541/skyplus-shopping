package com.skyplus.shopping.auth

import com.skyplus.shopping.BuildConfig
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * The tokens and the one Cognito call that needs them.
 *
 * Sign-up and sign-in live in [CognitoNativeAuth]; this file keeps only what the rest of the app
 * needs afterwards — the token type, and the refresh that keeps a 60-minute ID token alive from the
 * five-day refresh token.
 *
 * The Hosted UI and PKCE flow that used to be here is gone: with native OTP there is no browser, so
 * there is no redirect to protect and no code verifier to store.
 */
object CognitoAuth {

    val domain: String = BuildConfig.COGNITO_DOMAIN
    val clientId: String = BuildConfig.COGNITO_CLIENT_ID

    /** True when the build has a client id, so a screen can say so instead of failing on tap. */
    val isConfigured: Boolean
        get() = clientId.isNotBlank()

    data class Tokens(
        val idToken: String,
        val accessToken: String,
        val refreshToken: String?,
        val expiresAtMillis: Long,
    ) {
        /** Fresh means "use it"; stale means "refresh it first". A minute of slack avoids a race. */
        fun isFresh(nowMillis: Long = System.currentTimeMillis()): Boolean =
            nowMillis < expiresAtMillis - 60_000
    }

    /**
     * Exchanges the refresh token for a new ID token.
     *
     * `InitiateAuth` with `REFRESH_TOKEN_AUTH` is a public call like the rest, so it needs no
     * credentials — only the client id and the token.
     */
    suspend fun refresh(refreshToken: String): Result<Tokens> =
        withContext(Dispatchers.IO) {
            runCatching {
                val body =
                    JSONObject()
                        .put("ClientId", clientId)
                        .put("AuthFlow", "REFRESH_TOKEN_AUTH")
                        .put("AuthParameters", JSONObject().put("REFRESH_TOKEN", refreshToken))

                val result = JSONObject(post(body)).getJSONObject("AuthenticationResult")
                Tokens(
                    idToken = result.getString("IdToken"),
                    accessToken = result.getString("AccessToken"),
                    // A refresh response carries no new refresh token; keep the one we have.
                    refreshToken = refreshToken,
                    expiresAtMillis =
                        System.currentTimeMillis() + result.optLong("ExpiresIn", 3600L) * 1000L,
                )
            }
        }

    private fun post(body: JSONObject): String {
        val connection =
            (URL("https://cognito-idp.${BuildConfig.COGNITO_REGION}.amazonaws.com/").openConnection() as
                    HttpURLConnection)
                .apply {
                    requestMethod = "POST"
                    doOutput = true
                    connectTimeout = 20_000
                    readTimeout = 20_000
                    setRequestProperty("Content-Type", "application/x-amz-json-1.1")
                    setRequestProperty(
                        "X-Amz-Target",
                        "AWSCognitoIdentityProviderService.InitiateAuth",
                    )
                }
        try {
            connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (status !in 200..299) {
                throw IllegalStateException("Refresh refused ($status): ${text.take(160)}")
            }
            return text
        } finally {
            connection.disconnect()
        }
    }
}
