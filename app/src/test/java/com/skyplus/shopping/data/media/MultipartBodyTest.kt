package com.skyplus.shopping.data.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The multipart body is the contract with whatever endpoint is configured, so the exact bytes are
 * tested. A server that expects a different field name fails every upload, and the app would report
 * it as a network error.
 */
class MultipartBodyTest {

    private val boundary = "----skyplustest"

    private fun body(fileName: String, mime: String, bytes: ByteArray) =
        MultipartBody.build(boundary, fileName, mime, bytes).toString(Charsets.UTF_8)

    @Test
    fun `the file is sent under the field name file`() {
        val text = body("photo-1.jpg", "image/jpeg", byteArrayOf(1, 2, 3))
        assertTrue(text.contains("Content-Disposition: form-data; name=\"file\"; filename=\"photo-1.jpg\""))
    }

    @Test
    fun `the declared type travels with the part`() {
        assertTrue(body("a.m4a", "audio/mp4", byteArrayOf(1)).contains("Content-Type: audio/mp4"))
        assertTrue(body("a.mp4", "video/mp4", byteArrayOf(1)).contains("Content-Type: video/mp4"))
        assertTrue(body("a.jpg", "image/jpeg", byteArrayOf(1)).contains("Content-Type: image/jpeg"))
    }

    @Test
    fun `the body opens and closes with the boundary`() {
        val text = body("a.jpg", "image/jpeg", byteArrayOf(1))
        assertTrue(text.startsWith("--$boundary\r\n"))
        assertTrue(text.endsWith("\r\n--$boundary--\r\n"))
    }

    @Test
    fun `the bytes survive exactly, including bytes that look like text`() {
        val payload = byteArrayOf(0x2D, 0x2D, 0x0A, 0x00, 0xFF.toByte())
        val built = MultipartBody.build(boundary, "a.jpg", "image/jpeg", payload)
        // The payload must appear unaltered somewhere in the body.
        assertTrue(String(built, Charsets.ISO_8859_1).contains(String(payload, Charsets.ISO_8859_1)))
    }

    @Test
    fun `an empty payload still produces a valid body`() {
        val text = body("a.jpg", "image/jpeg", ByteArray(0))
        assertTrue(text.contains("filename=\"a.jpg\""))
        assertTrue(text.endsWith("--$boundary--\r\n"))
    }

    @Test
    fun `progress is reported for every chunk and ends at one`() {
        val seen = mutableListOf<Float>()
        MultipartBody.write(
            boundary = boundary,
            fileName = "a.jpg",
            mimeType = "image/jpeg",
            bytes = ByteArray(40),
            chunkSize = 16,
            sink = {},
            onProgress = { seen.add(it) }
        )
        assertEquals(3, seen.size)
        assertEquals(1f, seen.last(), 0.0001f)
    }

    @Test
    fun `the content type header names the boundary`() {
        assertEquals(
            "multipart/form-data; boundary=$boundary",
            MultipartBody.contentType(boundary)
        )
    }

    @Test
    fun `a reply with a url is read`() {
        assertEquals(
            "https://cdn.example.com/a.jpg",
            MultipartBody.parseUrl("{\"url\":\"https://cdn.example.com/a.jpg\"}")
        )
    }

    @Test
    fun `a reply without a url is refused rather than stored as a broken message`() {
        assertNull(MultipartBody.parseUrl("{\"ok\":true}"))
        assertNull(MultipartBody.parseUrl("{\"url\":\"\"}"))
        assertNull(MultipartBody.parseUrl("not json at all"))
    }

    @Test
    fun `a reply with a reference is read, and it is preferred over the url`() {
        val reply =
            "{\"id\":\"hh-4f2a/9f1c.jpg\",\"url\":\"https://cdn.example.com/media/hh-4f2a/9f1c.jpg\",\"mimeType\":\"image/jpeg\",\"size\":1234}"
        assertEquals("hh-4f2a/9f1c.jpg", MultipartBody.parseId(reply))
        assertEquals("https://cdn.example.com/media/hh-4f2a/9f1c.jpg", MultipartBody.parseUrl(reply))
    }

    @Test
    fun `an older reply with only a url still works`() {
        val reply = "{\"url\":\"https://cdn.example.com/a.jpg\"}"
        assertNull(MultipartBody.parseId(reply))
        assertEquals("https://cdn.example.com/a.jpg", MultipartBody.parseUrl(reply))
    }

    @Test
    fun `a reference is never taken from an empty id field`() {
        assertNull(MultipartBody.parseId("{\"id\":\"\"}"))
        assertNull(MultipartBody.parseId("{\"id\":null}"))
    }
}
