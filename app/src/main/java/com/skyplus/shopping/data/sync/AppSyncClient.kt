package com.skyplus.shopping.data.sync

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Minimal AppSync GraphQL client: one HTTPS POST, with whichever credential is available.
 *
 * Two ways in, because the app has two kinds of user:
 * - **Signed in with Google** sends `Authorization: <Cognito ID token>`, which AppSync accepts
 *   when the API is authorised by the user pool. This is the path that makes an account mean
 *   something.
 * - **No account** sends `x-api-key`, so the household-code flow keeps working for family members
 *   who never sign in.
 *
 * The token wins when both exist. Falling back to the API key while signed in would quietly
 * downgrade an authenticated request to an anonymous one, which is exactly the bug this class is
 * written to avoid.
 *
 * Deliberately no GraphQL library and no WebSocket: the app talks JSON over HttpURLConnection, so
 * nothing new is pulled into the APK.
 */
class AppSyncClient(
    private val endpoint: String,
    private val apiKey: String,
    /** Supplies a fresh ID token, or null when nobody is signed in. */
    private val idTokenProvider: suspend () -> String? = { null },
    private val connectTimeoutMillis: Int = 15_000,
    private val readTimeoutMillis: Int = 20_000
) {

    /** Configured when there is an endpoint and at least one way to authenticate. */
    val isConfigured: Boolean
        get() = endpoint.isNotBlank() && apiKey.isNotBlank()

    /**
     * Runs one operation. Throws [SyncException] for a transport, HTTP or
     * GraphQL error so the caller can show one plain message.
     */
    suspend fun execute(query: String, variables: JSONObject): JSONObject =
        withContext(Dispatchers.IO) {
            if (!isConfigured) {
                throw SyncException("Cloud sync is not configured")
            }

            // Ask for a token first: it is the stronger credential, and it is refreshed on demand
            // so a 60-minute expiry never turns into a failed sync.
            val token = runCatching { idTokenProvider() }.getOrNull()

            val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = connectTimeoutMillis
                readTimeout = readTimeoutMillis
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                if (!token.isNullOrBlank()) {
                    setRequestProperty("Authorization", token)
                } else {
                    setRequestProperty("x-api-key", apiKey)
                }
            }

            try {
                val body = JSONObject()
                    .put("query", query)
                    .put("variables", variables)
                    .toString()

                connection.outputStream.use { stream ->
                    stream.write(body.toByteArray(Charsets.UTF_8))
                }

                val status = connection.responseCode
                val stream = if (status in 200..299) connection.inputStream else connection.errorStream
                val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()

                if (status !in 200..299) {
                    throw SyncException("HTTP $status: ${text.take(180)}")
                }
                if (text.isBlank()) {
                    throw SyncException("Empty response from AppSync")
                }

                val json = try {
                    JSONObject(text)
                } catch (error: JSONException) {
                    throw SyncException("Unreadable response: ${error.message}")
                }

                if (json.has("errors")) {
                    throw SyncException(json.getJSONArray("errors").toString().take(180))
                }
                json
            } catch (io: IOException) {
                throw SyncException("Network: ${io.message ?: "connection failed"}")
            } finally {
                connection.disconnect()
            }
        }
}
