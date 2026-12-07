package com.skyplus.shopping.auth

import android.net.Uri
import android.util.Base64
import com.skyplus.shopping.BuildConfig
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.security.SecureRandom
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * Cognito sign-in with PKCE, without the Amplify SDK.
 *
 * Why no Amplify: this app needs one thing — open a browser, get a code back, exchange it for a
 * token. Amplify brings a plugin system, a configuration file, a CLI workflow and several megabytes
 * for that. The whole flow is under two hundred lines, and every line here is a line we can read.
 *
 * The client is a **public client** with no secret, which is why PKCE is not optional: without the
 * code verifier, anyone who intercepts the redirect could exchange the code themselves.
 */
object CognitoAuth {

    private const val REDIRECT_URI = "skyplus://callback"
    private const val SCOPES = "openid email profile"

    val domain: String = BuildConfig.COGNITO_DOMAIN
    val clientId: String = BuildConfig.COGNITO_CLIENT_ID
    val redirectUri: String = REDIRECT_URI

    /** True when both values are configured, so a build without them simply has no sign-in. */
    val isConfigured: Boolean
        get() = domain.isNotBlank() && clientId.isNotBlank()

    /** A fresh verifier and its challenge. The verifier never leaves the device. */
    data class Pkce(val verifier: String, val challenge: String)

    fun newPkce(): Pkce {
        val random = ByteArray(32)
        SecureRandom().nextBytes(random)
        val verifier = base64Url(random)
        val digest =
            MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII))
        return Pkce(verifier = verifier, challenge = base64Url(digest))
    }

    /**
     * The URL to open in a browser. `identity_provider=Google` skips the Cognito login page and
     * goes straight to Google, which is what the user expects from a button that says Google.
     */
    fun authorizeUrl(pkce: Pkce, state: String, identityProvider: String? = "Google"): String {
        val builder =
            Uri.Builder()
                .scheme("https")
                .authority(domain)
                .appendPath("oauth2")
                .appendPath("authorize")
                .appendQueryParameter("client_id", clientId)
                .appendQueryParameter("response_type", "code")
                .appendQueryParameter("redirect_uri", REDIRECT_URI)
                .appendQueryParameter("scope", SCOPES)
                .appendQueryParameter("code_challenge", pkce.challenge)
                .appendQueryParameter("code_challenge_method", "S256")
                .appendQueryParameter("state", state)
        if (!identityProvider.isNullOrBlank()) {
            builder.appendQueryParameter("identity_provider", identityProvider)
        }
        return builder.build().toString()
    }

    /** What Cognito returns. The refresh token is the only long-lived one: five days. */
    data class Tokens(
        val idToken: String,
        val accessToken: String,
        val refreshToken: String?,
        val expiresAtMillis: Long,
    ) {
        fun isFresh(nowMillis: Long = System.currentTimeMillis()): Boolean =
            nowMillis < expiresAtMillis - 60_000
    }

    /**
     * Exchanges the code from the redirect for tokens.
     *
     * The verifier is sent here, which is the half of PKCE that proves the app that started the
     * flow is the app finishing it.
     */
    suspend fun exchangeCode(code: String, verifier: String): Result<Tokens> =
        withContext(Dispatchers.IO) {
            runCatching {
                val body =
                    form(
                        mapOf(
                            "grant_type" to "authorization_code",
                            "client_id" to clientId,
                            "code" to code,
                            "redirect_uri" to REDIRECT_URI,
                            "code_verifier" to verifier,
                        )
                    )
                parseTokens(post("$baseUrl/oauth2/token", body))
            }
        }

    /** A new ID token from the refresh token, so a 60-minute session does not end the day. */
    suspend fun refresh(refreshToken: String): Result<Tokens> =
        withContext(Dispatchers.IO) {
            runCatching {
                val body =
                    form(
                        mapOf(
                            "grant_type" to "refresh_token",
                            "client_id" to clientId,
                            "refresh_token" to refreshToken,
                        )
                    )
                // A refresh response carries no new refresh token; keep the one we have.
                parseTokens(post("$baseUrl/oauth2/token", body), fallbackRefresh = refreshToken)
            }
        }

    /**
     * The state and code from the redirect, or null when this is not that redirect.
     *
     * The state is not decoration: it is how the app finds the PKCE verifier that belongs to this
     * particular attempt, and how it refuses a redirect it did not start.
     */
    fun stateAndCode(uri: Uri?): Pair<String, String>? {
        if (uri == null) return null
        if (uri.scheme != "skyplus" || uri.host != "callback") return null
        val state = uri.getQueryParameter("state") ?: return null
        val code = uri.getQueryParameter("code") ?: return null
        return state to code
    }

    private val baseUrl: String
        get() = if (domain.startsWith("http")) domain.trimEnd('/') else "https://$domain"

    private fun form(params: Map<String, String>): String =
        params.entries.joinToString("&") { (k, v) -> "$k=${Uri.encode(v)}" }

    private fun post(url: String, body: String): String {
        val connection =
            (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 20_000
                readTimeout = 20_000
                setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
            }
        try {
            connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val stream =
                if (connection.responseCode in 200..299) connection.inputStream
                else connection.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (connection.responseCode !in 200..299) {
                throw IllegalStateException(
                    "Cognito refused the request (${connection.responseCode}): $text"
                )
            }
            return text
        } finally {
            connection.disconnect()
        }
    }

    private fun parseTokens(json: String, fallbackRefresh: String? = null): Tokens {
        val obj = JSONObject(json)
        val expiresIn = obj.optLong("expires_in", 3600L)
        return Tokens(
            idToken = obj.getString("id_token"),
            accessToken = obj.getString("access_token"),
            refreshToken =
                obj.optString("refresh_token").takeIf { it.isNotBlank() } ?: fallbackRefresh,
            expiresAtMillis = System.currentTimeMillis() + (expiresIn * 1000L),
        )
    }

    private fun base64Url(bytes: ByteArray): String =
        Base64.encodeToString(bytes, Base64.NO_WRAP or Base64.NO_PADDING or Base64.URL_SAFE)
}
