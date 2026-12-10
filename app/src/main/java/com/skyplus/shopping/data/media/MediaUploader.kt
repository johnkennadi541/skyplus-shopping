package com.skyplus.shopping.data.media

import com.skyplus.shopping.data.sync.SyncException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.DataOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

/**
 * What an upload produced.
 *
 * Two values, because a message needs the first and an old server needed the second:
 *
 *  - [id] is the **reference** - `hh-4f2a/9f1c....jpg` - opaque, household-scoped, and the only
 *    thing worth storing. It does not expire, it cannot be shared usefully with a stranger, and it
 *    keeps working if the Worker is ever moved to a custom domain.
 *  - [url] is the absolute address of the same object, returned so a client that only understands a
 *    URL still works.
 */
data class MediaUpload(
    val id: String,
    val url: String,
) {
    /** What a chat row stores: the reference when there is one, the URL otherwise. */
    val reference: String
        get() = id.ifBlank { url }
}

/**
 * Where a photo goes before it is referenced in a message.
 *
 * An interface rather than a direct S3 call, because the app should not have to care whether a
 * Worker, a bucket or a presigned-URL broker sits behind it.
 */
interface MediaUploader {
    val isConfigured: Boolean

    /**
     * Uploads [bytes] and returns the reference the message should store.
     *
     * @param onProgress 0.0 to 1.0, called on the caller's dispatcher as the body is written.
     */
    suspend fun upload(
        bytes: ByteArray,
        fileName: String,
        mimeType: String,
        onProgress: (Float) -> Unit = {},
    ): MediaUpload
}

/** Answers honestly instead of pretending: no upload URL means no media message. */
class NotConfiguredUploader : MediaUploader {
    override val isConfigured: Boolean = false

    override suspend fun upload(
        bytes: ByteArray,
        fileName: String,
        mimeType: String,
        onProgress: (Float) -> Unit,
    ): MediaUpload = throw SyncException(
        "Photo upload is not set up yet - add a media upload URL to enable it"
    )
}

/**
 * Posts the bytes to the configured Worker and expects a JSON body with an `id` (and a `url`).
 *
 * ## Fail closed
 *
 * The old version attached `Authorization` only *if* a token happened to be available
 * (`runCatching { authTokenProvider() }.getOrNull()?.let { ... }`). A signed-out user then uploaded
 * anonymously, and the deployed Worker - which only refused when `REQUIRE_AUTH` was `"true"` -
 * accepted it. Now a missing token is a refusal here, before the connection is opened, and the
 * household the upload belongs to travels in a header the Worker verifies against Cognito.
 *
 * ## Why the household is a header
 *
 * The ID token proves *who* the caller is; it does not say which household they are looking at. The
 * client has to name it, and the Worker checks that the token's `sub` really belongs to that
 * household before it stores anything. A header is used rather than a form field so the multipart
 * body stays exactly one field, `file`, which is the contract [MultipartBody] documents.
 */
class HttpMediaUploader(
    private val endpoint: String,
    private val authTokenProvider: suspend () -> String? = { null },
    private val householdIdProvider: suspend () -> String? = { null },
    private val connectTimeoutMillis: Int = 15_000,
    private val readTimeoutMillis: Int = 60_000,
) : MediaUploader {

    override val isConfigured: Boolean get() = endpoint.isNotBlank()

    override suspend fun upload(
        bytes: ByteArray,
        fileName: String,
        mimeType: String,
        onProgress: (Float) -> Unit,
    ): MediaUpload {
        if (!isConfigured) throw SyncException("Photo upload is not configured")

        // Both of these are checked before a socket is opened: an unauthorised upload should cost
        // nothing, and should never appear on the network at all.
        val token = authTokenProvider()?.takeIf { it.isNotBlank() }
            ?: throw SyncException("Sign in again to send photos, videos and voice notes")
        val householdId = householdIdProvider()?.takeIf { it.isNotBlank() }
            ?: throw SyncException("No household is open, so media cannot be sent")

        return withContext(Dispatchers.IO) {
            val boundary = "----skyplus" + UUID.randomUUID().toString().replace("-", "")
            val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = connectTimeoutMillis
                readTimeout = readTimeoutMillis
                setRequestProperty("Content-Type", MultipartBody.contentType(boundary))
                setRequestProperty("Authorization", "Bearer $token")
                setRequestProperty("X-Household-Id", householdId)
            }

            try {
                DataOutputStream(connection.outputStream).use { out ->
                    // The body shape lives in MultipartBody so it can be tested without a server.
                    MultipartBody.write(
                        boundary = boundary,
                        fileName = fileName,
                        mimeType = mimeType,
                        bytes = bytes,
                        sink = { part -> out.write(part) },
                        onProgress = onProgress
                    )
                    out.flush()
                }

                val code = connection.responseCode
                if (code !in 200..299) {
                    val body = connection.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                    throw SyncException("Upload failed ($code) ${body.take(200)}")
                }

                val body = connection.inputStream.bufferedReader().use { it.readText() }
                val id = MultipartBody.parseId(body).orEmpty()
                val url = MultipartBody.parseUrl(body).orEmpty()
                if (id.isBlank() && url.isBlank()) {
                    throw SyncException("Upload succeeded but returned no reference")
                }
                MediaUpload(id = id, url = url)
            } catch (error: SyncException) {
                throw error
            } catch (error: Exception) {
                throw SyncException(error.message ?: "Upload failed")
            } finally {
                connection.disconnect()
            }
        }
    }
}
