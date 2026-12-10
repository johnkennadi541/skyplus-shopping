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
 * One authenticated media request: where to go, and what to send.
 *
 * A pair rather than two calls, so a caller cannot take the headers from one address and the URL
 * from another.
 */
data class MediaRequest(
    val url: String,
    val headers: Map<String, String>,
)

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
 *
 * ## The token goes to one origin and nowhere else
 *
 * A chat row's `mediaUrl` is not trusted input. It arrives from AppSync, so any member of a household
 * - or anyone who can write a chat row - can put an arbitrary absolute URL in it. This object used
 * to attach the user's Cognito ID token to whatever URL that field contained, which turned a chat
 * message into a way to collect somebody else's credential.
 *
 * So a request is built in exactly one place, [authorizedRequest], and it refuses any address whose
 * normalised origin is not the configured Worker origin. [absolute] is kept as a pure resolver that
 * decides what a row means; it never attaches anything, and it never decides whether a host is
 * trusted.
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
     * Turns whatever a chat row holds into a URL.
     *
     * **This does not decide whether the host is trusted.** It only says what the row means. Use
     * [authorizedRequest] or [openStream] to actually fetch, because those compare the origin
     * against the configured Worker before a token is attached.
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
     * The normalised origin of [rawUrl], or null when it is not a plain http(s) address.
     *
     * Normalised means: scheme lowercased, host lowercased, and the port made explicit (80 for
     * http, 443 for https) so that `https://host/x` and `https://host:443/x` compare equal. Ports
     * are never guessed from the string, and the comparison is on this value - never on a prefix,
     * because `https://trusted.example.evil.com` starts with `https://trusted.example` and is a
     * different host.
     *
     * Rejected outright: a scheme that is not http or https, a missing host, and any user-info
     * (`https://user:pass@host/`), which is the shape a prefix check is easiest to fool with.
     */
    private fun originOf(rawUrl: String): String? {
        val url = runCatching { URL(rawUrl) }.getOrNull() ?: return null
        val scheme = url.protocol?.lowercase() ?: return null
        val defaultPort = when (scheme) {
            "https" -> 443
            "http" -> 80
            else -> return null
        }
        if (!url.userInfo.isNullOrEmpty()) return null
        val host = url.host?.lowercase() ?: return null
        if (host.isBlank()) return null
        val port = if (url.port != -1) url.port else defaultPort
        if (port <= 0) return null
        return "$scheme://$host:$port"
    }

    /**
     * The scheme a stored value declares, or null when it declares none.
     *
     * A stored value is either an absolute http(s) URL or a plain reference such as
     * `hh-4f2a/9f1c.jpg`. A reference has no colon before its first slash, so it reports no scheme.
     * This exists because [absolute] would happily prefix the Worker origin to `ftp://x` and turn it
     * into a URL that *looks* trusted.
     */
    private fun schemeOf(value: String): String? {
        val colon = value.indexOf(':')
        if (colon <= 0) return null
        val candidate = value.substring(0, colon)
        val looksLikeScheme = candidate[0].isLetter() &&
            candidate.all { it.isLetterOrDigit() || it == '+' || it == '-' || it == '.' }
        return if (looksLikeScheme) candidate.lowercase() else null
    }

    /** True when the value names a scheme this app will never fetch. */
    private fun hasUnsupportedScheme(ref: String): Boolean {
        val scheme = schemeOf(ref) ?: return false
        return scheme != "http" && scheme != "https"
    }

    /**
     * The address a request may be made to, or null when it is not on the configured Worker.
     *
     * Exposed so a caller that only needs to know "can this be shown at all" does not have to
     * build a request to find out.
     */
    fun trustedUrlOrNull(ref: String): String? {
        if (hasUnsupportedScheme(ref)) return null
        val candidate = absolute(ref)
        if (candidate.isBlank()) return null
        val trusted = originOf(baseUrl) ?: return null
        val origin = originOf(candidate) ?: return null
        return if (origin == trusted) candidate else null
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

    /**
     * The only way to get an authenticated media request.
     *
     * Throws rather than returning null, so a caller cannot quietly treat a refused address as an
     * empty result and move on.
     *
     * The token is fetched **after** the origin check, so a foreign address never even causes the app
     * to ask for a credential. That ordering is the fix, not a detail.
     */
    suspend fun authorizedRequest(ref: String): MediaRequest {
        if (hasUnsupportedScheme(ref)) {
            throw MediaAuthException("That media address uses a scheme the app will not open")
        }
        val candidate = absolute(ref)
        if (candidate.isBlank()) throw MediaAuthException("Media is not configured in this build")
        val trusted = originOf(baseUrl)
            ?: throw MediaAuthException("Media is not configured in this build")
        val origin = originOf(candidate)
            ?: throw MediaAuthException("That media address is not a valid web address")
        if (origin != trusted) {
            throw MediaAuthException("That media is not hosted by the SkyPlus server")
        }
        return MediaRequest(candidate, mapOf("Authorization" to "Bearer " + requireToken()))
    }

    /**
     * Opens an authenticated stream for [ref].
     *
     * The caller owns the stream and must close it. Every non-2xx answer becomes a
     * [MediaAuthException], because from the UI's point of view all of them mean the same thing:
     * this media cannot be shown right now.
     */
    suspend fun openStream(ref: String): InputStream {
        val request = authorizedRequest(ref)
        return withContext(Dispatchers.IO) {
            val connection = URL(request.url).openConnection() as HttpURLConnection
            connection.connectTimeout = CONNECT_TIMEOUT_MILLIS
            connection.readTimeout = READ_TIMEOUT_MILLIS
            // No redirect is followed. HttpURLConnection's automatic redirect handling would
            // re-issue the request - header included - to whatever host the Location header names,
            // and this header is a credential. A Worker serving /media/ never redirects, so a 3xx
            // here is either a misconfiguration or an attempt, and both are refused below.
            connection.instanceFollowRedirects = false
            request.headers.forEach { (name, value) -> connection.setRequestProperty(name, value) }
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
