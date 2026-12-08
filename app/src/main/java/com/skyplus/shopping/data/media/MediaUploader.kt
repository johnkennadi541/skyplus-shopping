package com.skyplus.shopping.data.media

import com.skyplus.shopping.data.sync.SyncException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.DataOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

/**
 * Where a photo goes before it is referenced in a message.
 *
 * An interface rather than a direct S3 call, because the bucket does not exist yet and the app should
 * not have to wait for it. Until a URL is configured, [NotConfiguredUploader] answers honestly and
 * the message is not created - better than a message pointing at a URL that was never written.
 */
interface MediaUploader {
    val isConfigured: Boolean

    /**
     * Uploads [bytes] and returns the URL the message should store.
     *
     * @param onProgress 0.0 to 1.0, called on the caller's dispatcher as the body is written.
     */
    suspend fun upload(
        bytes: ByteArray,
        fileName: String,
        mimeType: String,
        onProgress: (Float) -> Unit = {},
    ): String
}

/** Answers honestly instead of pretending: no upload URL means no media message. */
class NotConfiguredUploader : MediaUploader {
    override val isConfigured: Boolean = false

    override suspend fun upload(
        bytes: ByteArray,
        fileName: String,
        mimeType: String,
        onProgress: (Float) -> Unit,
    ): String = throw SyncException(
        "Photo upload is not set up yet - add a media upload URL to enable it"
    )
}

/**
 * Posts the bytes to a configured endpoint and expects a JSON body with a `url` field.
 *
 * Deliberately dumb: one POST, one field. An S3 bucket, a Worker, or a presigned-URL broker can all
 * sit behind it, and swapping between them does not touch the app.
 */
class HttpMediaUploader(
    private val endpoint: String,
    private val authTokenProvider: suspend () -> String? = { null },
    private val connectTimeoutMillis: Int = 15_000,
    private val readTimeoutMillis: Int = 60_000,
) : MediaUploader {

    override val isConfigured: Boolean get() = endpoint.isNotBlank()

    override suspend fun upload(
        bytes: ByteArray,
        fileName: String,
        mimeType: String,
        onProgress: (Float) -> Unit,
    ): String = withContext(Dispatchers.IO) {
        if (!isConfigured) throw SyncException("Photo upload is not configured")

        val boundary = "----skyplus" + UUID.randomUUID().toString().replace("-", "")
        val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = connectTimeoutMillis
            readTimeout = readTimeoutMillis
            setRequestProperty("Content-Type", MultipartBody.contentType(boundary))
            runCatching { authTokenProvider() }.getOrNull()?.let {
                setRequestProperty("Authorization", it)
            }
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
            val url = MultipartBody.parseUrl(body)
                ?: throw SyncException("Upload succeeded but returned no url")
            url
        } catch (error: SyncException) {
            throw error
        } catch (error: Exception) {
            throw SyncException(error.message ?: "Upload failed")
        } finally {
            connection.disconnect()
        }
    }
}
