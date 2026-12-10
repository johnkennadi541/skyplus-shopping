package com.skyplus.shopping.data.media

/**
 * Builds the multipart body an upload endpoint receives.
 *
 * Pure, so the exact bytes can be tested without a server. The shape is the contract with whoever
 * runs the endpoint, and a contract nobody can read in a test is a contract that drifts.
 *
 * What it produces, for a file called `photo-1.jpg` of type `image/jpeg`:
 *
 * ```
 * --<boundary>
 * Content-Disposition: form-data; name="file"; filename="photo-1.jpg"
 * Content-Type: image/jpeg
 *
 * <the bytes>
 * --<boundary>--
 * ```
 *
 * One field, named **`file`**. No extra fields: an endpoint that needs a household or a token gets
 * it from the `Authorization` header instead, which keeps the body the same for every media type.
 */
object MultipartBody {

    /** The form field name the endpoint must read. */
    const val FIELD_NAME = "file"

    /** Writes the body into [sink], reporting progress after each chunk. */
    fun write(
        boundary: String,
        fileName: String,
        mimeType: String,
        bytes: ByteArray,
        chunkSize: Int = 16 * 1024,
        sink: (ByteArray) -> Unit,
        onProgress: (Float) -> Unit = {},
    ) {
        sink("--$boundary\r\n".toByteArray(Charsets.UTF_8))
        sink(
            ("Content-Disposition: form-data; name=\"" + FIELD_NAME + "\"; filename=\"" +
                fileName + "\"\r\n").toByteArray(Charsets.UTF_8)
        )
        sink("Content-Type: $mimeType\r\n\r\n".toByteArray(Charsets.UTF_8))

        var written = 0
        while (written < bytes.size) {
            val end = minOf(written + chunkSize, bytes.size)
            sink(bytes.copyOfRange(written, end))
            written = end
            onProgress(written.toFloat() / bytes.size.toFloat())
        }

        sink("\r\n--$boundary--\r\n".toByteArray(Charsets.UTF_8))
    }

    /** The same body as one array, for tests and for anything that prefers it that way. */
    fun build(
        boundary: String,
        fileName: String,
        mimeType: String,
        bytes: ByteArray,
    ): ByteArray {
        val parts = mutableListOf<ByteArray>()
        write(boundary, fileName, mimeType, bytes, sink = { parts.add(it) })
        val total = parts.sumOf { it.size }
        val out = ByteArray(total)
        var offset = 0
        parts.forEach { part ->
            part.copyInto(out, offset)
            offset += part.size
        }
        return out
    }

    /** The Content-Type header value that names the boundary. */
    fun contentType(boundary: String): String = "multipart/form-data; boundary=$boundary"

    /**
     * Reads the reference out of an endpoint's reply.
     *
     * The Worker answers `{"id": "hh-4f2a/9f1c....jpg", "url": "https://.../media/hh-4f2a/..."}`.
     * The `id` is what a message should store: it is stable, opaque and household-scoped, whereas
     * the `url` embeds a hostname that may change.
     */
    fun parseId(body: String): String? = parseField(body, "id")

    /**
     * Reads the url out of an endpoint's reply.
     *
     * The endpoint answers `{"url": "https://..."}`. Anything else is reported as a contract
     * mismatch rather than stored as a message pointing nowhere.
     */
    fun parseUrl(body: String): String? = parseField(body, "url")

    private fun parseField(body: String, name: String): String? {
        // Deliberately not org.json: in a JVM unit test that class is an Android stub that throws,
        // so a parser built on it cannot be tested at all. The reply is a handful of keys, and a
        // regex reads one without pretending to be a full JSON parser.
        val match = Regex("\"$name\"\\s*:\\s*\"([^\"]+)\"").find(body) ?: return null
        return match.groupValues.getOrNull(1)?.takeIf { it.isNotBlank() }
    }
}
