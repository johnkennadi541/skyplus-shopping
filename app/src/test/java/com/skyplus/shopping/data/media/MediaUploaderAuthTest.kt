package com.skyplus.shopping.data.media

import com.skyplus.shopping.data.sync.SyncException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Requirement 17: a missing token must prevent the upload.
 *
 * The endpoint is deliberately unroutable (`127.0.0.1:1`). If the uploader ever got as far as
 * opening a connection, the failure would be a `ConnectException` with a socket message - so the
 * assertion on the message proves the refusal happened *before* any network work, which is the
 * whole point of failing closed.
 */
class MediaUploaderAuthTest {

    private fun uploader(
        endpoint: String = "http://127.0.0.1:1/",
        token: String? = null,
        householdId: String? = "hh-4f2a",
    ) = HttpMediaUploader(
        endpoint = endpoint,
        authTokenProvider = { token },
        householdIdProvider = { householdId },
    )

    @Test
    fun `a missing token refuses the upload and names the fix`() = runBlocking {
        val error = runCatching {
            uploader(token = null).upload(byteArrayOf(1, 2, 3), "photo.jpg", "image/jpeg")
        }.exceptionOrNull()

        assertTrue("expected a SyncException, got $error", error is SyncException)
        assertTrue(
            "the message must tell the user to sign in, not report a network failure: ${error?.message}",
            error?.message?.contains("Sign in", ignoreCase = true) == true
        )
    }

    @Test
    fun `a blank token is treated as a missing token`() = runBlocking {
        val error = runCatching {
            uploader(token = "   ").upload(byteArrayOf(1), "photo.jpg", "image/jpeg")
        }.exceptionOrNull()
        assertTrue(error is SyncException)
        assertTrue(error?.message?.contains("Sign in", ignoreCase = true) == true)
    }

    @Test
    fun `a missing household refuses the upload`() = runBlocking {
        val error = runCatching {
            uploader(token = "abc.def.ghi", householdId = null)
                .upload(byteArrayOf(1), "photo.jpg", "image/jpeg")
        }.exceptionOrNull()

        assertTrue(error is SyncException)
        assertTrue(
            "a household is needed because the Worker verifies membership: ${error?.message}",
            error?.message?.contains("household", ignoreCase = true) == true
        )
    }

    @Test
    fun `an unconfigured uploader refuses rather than pretending`() = runBlocking {
        val error = runCatching {
            uploader(endpoint = "", token = "abc").upload(byteArrayOf(1), "photo.jpg", "image/jpeg")
        }.exceptionOrNull()
        assertTrue(error is SyncException)
        assertTrue(error?.message?.contains("not configured", ignoreCase = true) == true)
    }

    @Test
    fun `a not-configured uploader is reported as unconfigured so the UI can hide the action`() {
        assertTrue(!NotConfiguredUploader().isConfigured)
    }
}
