package com.skyplus.shopping.data.media

import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
    fun `headers carry the token as a bearer credential`() = runBlocking {
        MediaAccess.install(origin, { "abc.def.ghi" })
        assertEquals("Bearer abc.def.ghi", MediaAccess.headers()["Authorization"])
    }

    @Test
    fun `a reference with no origin fails before the token is even asked for`() = runBlocking {
        MediaAccess.install("", { null })
        val error = runCatching { MediaAccess.openStream("a.jpg") }.exceptionOrNull()
        assertTrue(error is MediaAuthException)
        assertTrue(error?.message?.contains("not configured", ignoreCase = true) == true)
    }
}
