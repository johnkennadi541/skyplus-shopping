package com.skyplus.shopping.data.media

import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Thrown when media cannot be fetched because the app has no usable sign-in.
 *
 * A separate type from [com.skyplus.shopping.data.sync.SyncException] so the UI can say
 * "sign in again" rather than "something went wrong" - the two need different words.
 */
class MediaAuthException(message: String) : IOException(message)

/**
 * The single door between the chat UI and private media.
 *
 * ## What changed and why
 *
 * Before this file, the app turned a stored URL into bytes with
 * `java.net.URL(url).openStream()`. That worked only because the Worker served every object to
 * anybody, forever, from a public cache. Once the bucket is private that call returns 401, so the
 * read path has to carry the user's ID token - and it has to refuse to try when there is no token,
 * rather than sending an anonymous request and showing a spinner forever.
 *
 * ## Two shapes of reference, one resolver
 *
 * A chat row can hold either:
 *
 *  - **a reference** written since A-01, e.g. `hh-4f2a/9f1c....jpg` - resolved against the Worker's
 *    origin, and always fetched with an `Authorization` header;
 *  - **a legacy absolute URL** written by the old app, e.g.
 *    `https://skyplus-media.<subdomain>.workers.dev/media/1699...-photo.jpg` - fetched as it is,
 *    still with an `Authorization` header, because the Worker now requires one.
 *
 * Nothing is rewritten on disk. Old rows keep working and new rows never store a permanent public
 * URL, which is what the migration had to achieve without touching a single existing record.
 */
object MediaAccess {

    /** The Worker's origin, e.g. `https://skyplus-media.example.workers.dev`. */
    @Volatile
    private var baseUrl: String = ""

    /** Where the ID token comes from. Set once, at app start. */
    @Volatile
    private var tokenProvider: (suspend () -> String?)? = null

    private const val CONNECT_TIMEOUT_MILLIS = 15_000
    private const val READ_TIMEOUT_MILLIS = 30_000

    /**
     * Wires the reader up. Called once from the ViewModel, which is the only place that already
     * knows how to get a fresh ID token.
     *
     * @param baseUrl the Worker origin; blank disables media reads honestly
     * @param tokenProvider returns a valid ID token, or null when nobody is signed in
     */
    fun install(baseUrl: String, tokenProvider: suspend () -> String?) {
        this.baseUrl = baseUrl.trim().trimEnd('/')
        this.tokenProvider = tokenProvider
    }

    /** Forgets the configuration. Used by tests, and by sign-out. */
    fun reset() {
        baseUrl = ""
        tokenProvider = null
    }

    /** True when a Worker origin is configured for this build. */
    fun isConfigured(): Boolean = baseUrl.isNotBlank()

    /** True when [ref] is a URL rather than a reference - i.e. written before A-01. */
    fun isLegacy(ref: String): Boolean =
        ref.startsWith("http://", ignoreCase = true) || ref.startsWith("https://", ignoreCase = true)

    /**
     * Turns whatever a chat row holds into a URL that can be requested.
     *
     * @return the URL, or an empty string when it cannot be built (no reference, no origin)
     */
    fun absolute(ref: String): String = when {
        ref.isBlank() -> ""
        isLegacy(ref) -> ref
        baseUrl.isBlank() -> ""
        else -> baseUrl + "/media/" + ref.trimStart('/')
    }

    /**
     * A fresh ID token, or a refusal.
     *
     * This is the fail-closed point: no token means no request is attempted at all.
     */
    suspend fun requireToken(): String {
        val token = tokenProvider?.invoke()?.takeIf { it.isNotBlank() }
            ?: throw MediaAuthException("Sign in again to open this photo or voice note")
        return token
    }

    /** The headers a private media request must carry. */
    suspend fun headers(): Map<String, String> = mapOf("Authorization" to "Bearer " + requireToken())

    /**
     * Opens an authenticated stream for [ref].
     *
     * The caller owns the stream and must close it. Every non-2xx answer becomes a
     * [MediaAuthException], because from the UI's point of view all of them mean the same thing:
     * this media cannot be shown right now.
     */
    suspend fun openStream(ref: String): InputStream {
        val url = absolute(ref)
        if (url.isBlank()) throw MediaAuthException("Media is not configured in this build")
        val authorization = "Bearer " + requireToken()
        return withContext(Dispatchers.IO) {
            val connection = URL(url).openConnection() as HttpURLConnection
            connection.connectTimeout = CONNECT_TIMEOUT_MILLIS
            connection.readTimeout = READ_TIMEOUT_MILLIS
            connection.setRequestProperty("Authorization", authorization)
            connection.setRequestProperty("Accept", "*/*")
            try {
                val code = connection.responseCode
                if (code !in 200..299) {
                    connection.disconnect()
                    throw MediaAuthException("This media could not be opened ($code)")
                }
                connection.inputStream
            } catch (error: Exception) {
                connection.disconnect()
                throw error
            }
        }
    }

    /** [openStream] for callers that want the whole object in memory, such as a bitmap decode. */
    suspend fun readBytes(ref: String): ByteArray = openStream(ref).use { it.readBytes() }
}
