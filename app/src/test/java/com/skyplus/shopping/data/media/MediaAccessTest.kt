package com.skyplus.shopping.data.media

import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Requirement 17, and the reference rules the whole private-media change rests on.
 *
 * The app now stores an opaque reference and resolves it at read time, so the resolver has to be
 * right about three things: a reference becomes the Worker's `/media/...` address, a legacy absolute
 * URL is left exactly as it is, and **nothing is requested at all when there is no token**.
 */
class MediaAccessTest {

    private val origin = "https://skyplus-media.example.workers.dev"

    @Before
    fun setUp() {
        MediaAccess.reset()
    }

    @After
    fun tearDown() {
        MediaAccess.reset()
    }

    @Test
    fun `a reference is resolved against the worker origin`() {
        MediaAccess.install(origin, { "token" })
        assertEquals(
            "$origin/media/hh-4f2a/9f1c.jpg",
            MediaAccess.absolute("hh-4f2a/9f1c.jpg")
        )
    }

    @Test
    fun `a trailing slash on the origin does not double up`() {
        MediaAccess.install("$origin/", { "token" })
        assertEquals("$origin/media/a.jpg", MediaAccess.absolute("a.jpg"))
    }

    @Test
    fun `a legacy absolute url is used unchanged`() {
        MediaAccess.install(origin, { "token" })
        val legacy = "$origin/media/1699999999-ab12cd34-photo.jpg"
        assertTrue(MediaAccess.isLegacy(legacy))
        assertEquals(legacy, MediaAccess.absolute(legacy))
    }

    @Test
    fun `a reference is not mistaken for a url`() {
        MediaAccess.install(origin, { "token" })
        assertFalse(MediaAccess.isLegacy("hh-4f2a/9f1c.jpg"))
    }

    @Test
    fun `a reference with no configured origin resolves to nothing rather than a broken url`() {
        MediaAccess.install("", { "token" })
        assertEquals("", MediaAccess.absolute("hh-4f2a/9f1c.jpg"))
        assertFalse(MediaAccess.isConfigured())
    }

    @Test
    fun `a blank reference stays blank`() {
        MediaAccess.install(origin, { "token" })
        assertEquals("", MediaAccess.absolute(""))
    }

    @Test
    fun `no token means no request is attempted`() = runBlocking {
        MediaAccess.install(origin, { null })
        val error = runCatching { MediaAccess.openStream("hh-4f2a/9f1c.jpg") }.exceptionOrNull()
        assertTrue("expected a MediaAuthException, got $error", error is MediaAuthException)
        assertTrue(
            "the message must tell the user what to do",
            error?.message?.contains("Sign in", ignoreCase = true) == true
        )
    }

    @Test
    fun `a blank token is treated as no token`() = runBlocking {
        MediaAccess.install(origin, { "   " })
        val error = runCatching { MediaAccess.requireToken() }.exceptionOrNull()
        assertTrue(error is MediaAuthException)
    }

    @Test
    fun `the trusted worker receives the bearer token`() = runBlocking {
        MediaAccess.install(origin, { "abc.def.ghi" })
        val request = MediaAccess.authorizedRequest("$origin/media/hh-4f2a/9f1c.jpg")
        assertEquals("$origin/media/hh-4f2a/9f1c.jpg", request.url)
        assertEquals("Bearer abc.def.ghi", request.headers["Authorization"])
    }

    /**
     * The A-01 HIGH finding, in one test.
     *
     * A chat row's mediaUrl is server data, so it can name any host. If the token provider is
     * consulted even once for a foreign address, the credential has been minted for an attacker.
     */
    @Test
    fun `a foreign https host is refused and the token is never even asked for`() = runBlocking {
        var asked = 0
        MediaAccess.install(origin, { asked += 1; "secret-token" })
        val error = runCatching {
            MediaAccess.authorizedRequest("https://evil.example/collect")
        }.exceptionOrNull()
        assertTrue("expected a MediaAuthException, got $error", error is MediaAuthException)
        assertTrue("the token must not be fetched for a foreign host", asked == 0)
    }

    @Test
    fun `a foreign http host is refused`() = runBlocking {
        MediaAccess.install(origin, { "secret-token" })
        val error = runCatching {
            MediaAccess.authorizedRequest("http://evil.example/x.jpg")
        }.exceptionOrNull()
        assertTrue(error is MediaAuthException)
    }

    @Test
    fun `a host that merely starts with the trusted host is refused`() = runBlocking {
        MediaAccess.install(origin, { "secret-token" })
        val tricks = listOf(
            "$origin.evil.example/x.jpg",
            "$origin@evil.example/x.jpg",
            "https://evil.example$origin/x.jpg",
            "https://evil.example/skyplus-media.example.workers.dev/x.jpg",
        )
        for (trick in tricks) {
            val error = runCatching { MediaAccess.authorizedRequest(trick) }.exceptionOrNull()
            assertTrue("$trick must be refused, got $error", error is MediaAuthException)
        }
    }

    @Test
    fun `a different port on the trusted host is refused`() = runBlocking {
        MediaAccess.install(origin, { "secret-token" })
        val error = runCatching {
            MediaAccess.authorizedRequest("$origin:8443/media/a.jpg")
        }.exceptionOrNull()
        assertTrue(error is MediaAuthException)
    }

    @Test
    fun `an explicit default port on the trusted host is still trusted`() = runBlocking {
        MediaAccess.install(origin, { "secret-token" })
        val request = MediaAccess.authorizedRequest(
            "https://skyplus-media.example.workers.dev:443/media/a.jpg"
        )
        assertTrue(request.url.endsWith("/media/a.jpg"))
        assertTrue(request.headers.containsKey("Authorization"))
    }

    @Test
    fun `user info in the address is refused`() = runBlocking {
        MediaAccess.install(origin, { "secret-token" })
        val error = runCatching {
            MediaAccess.authorizedRequest("https://user:pass@skyplus-media.example.workers.dev/media/a.jpg")
        }.exceptionOrNull()
        assertTrue(error is MediaAuthException)
    }

    @Test
    fun `a scheme that is not http or https is refused`() = runBlocking {
        MediaAccess.install(origin, { "secret-token" })
        val bad = listOf(
            "ftp://skyplus-media.example.workers.dev/a.jpg",
            "file:///data/local/tmp/a.jpg",
            "content://media/external/images/1",
            "javascript:alert(1)",
        )
        for (value in bad) {
            val error = runCatching { MediaAccess.authorizedRequest(value) }.exceptionOrNull()
            assertTrue("$value must be refused, got $error", error is MediaAuthException)
        }
    }

    @Test
    fun `a malformed address is refused`() = runBlocking {
        MediaAccess.install(origin, { "secret-token" })
        val bad = listOf("https://", "http://[bad", "https:///path-only")
        for (value in bad) {
            val error = runCatching { MediaAccess.authorizedRequest(value) }.exceptionOrNull()
            assertTrue("$value must be refused, got $error", error is MediaAuthException)
        }
    }

    @Test
    fun `a legacy absolute url on the trusted origin still works`() = runBlocking {
        MediaAccess.install(origin, { "secret-token" })
        val legacy = "$origin/media/1699999999-ab12cd34-photo.jpg"
        val request = MediaAccess.authorizedRequest(legacy)
        assertEquals(legacy, request.url)
        assertEquals("Bearer secret-token", request.headers["Authorization"])
    }

    @Test
    fun `trustedUrlOrNull answers without needing a token`() {
        MediaAccess.install(origin, { null })
        assertEquals("$origin/media/a.jpg", MediaAccess.trustedUrlOrNull("a.jpg"))
        assertNull(MediaAccess.trustedUrlOrNull("https://evil.example/a.jpg"))
        assertNull(MediaAccess.trustedUrlOrNull(""))
    }

    @Test
    fun `a reference with no origin fails before the token is even asked for`() = runBlocking {
        MediaAccess.install("", { null })
        val error = runCatching { MediaAccess.openStream("a.jpg") }.exceptionOrNull()
        assertTrue(error is MediaAuthException)
        assertTrue(error?.message?.contains("not configured", ignoreCase = true) == true)
    }
}
