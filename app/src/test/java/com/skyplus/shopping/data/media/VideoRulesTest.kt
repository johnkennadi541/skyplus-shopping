package com.skyplus.shopping.data.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The video limits are what stop a 200 MB upload on a mobile connection, so they are tested directly.
 */
class VideoRulesTest {

    private val tenMb = 10L * 1024 * 1024
    private val oneMinute = 60_000L

    @Test
    fun `a normal clip is accepted`() {
        assertEquals(VideoRules.Check.Ok, VideoRules.check(tenMb, oneMinute))
    }

    @Test
    fun `a clip over the size limit is refused with its own size in the message`() {
        val result = VideoRules.check(VideoRules.MAX_BYTES + 1, oneMinute)
        assertTrue(result is VideoRules.Check.Rejected)
        assertTrue((result as VideoRules.Check.Rejected).message.contains("MB"))
    }

    @Test
    fun `a clip over the duration limit is refused with its own length`() {
        val result = VideoRules.check(tenMb, VideoRules.MAX_DURATION_MS + 1)
        assertTrue(result is VideoRules.Check.Rejected)
        assertTrue((result as VideoRules.Check.Rejected).message.contains("3:00"))
    }

    @Test
    fun `a clip that is too short is refused`() {
        val result = VideoRules.check(tenMb, 200)
        assertTrue(result is VideoRules.Check.Rejected)
    }

    @Test
    fun `an unreadable file is refused before anything else is considered`() {
        assertTrue(VideoRules.check(0, oneMinute) is VideoRules.Check.Rejected)
    }

    @Test
    fun `size is checked before duration, because it is the one that costs money`() {
        val result = VideoRules.check(VideoRules.MAX_BYTES + 1, VideoRules.MAX_DURATION_MS + 1)
        assertTrue((result as VideoRules.Check.Rejected).message.contains("MB"))
    }

    @Test
    fun `a clip exactly at the limit is accepted`() {
        assertEquals(VideoRules.Check.Ok, VideoRules.check(VideoRules.MAX_BYTES, VideoRules.MAX_DURATION_MS))
    }

    @Test
    fun `duration reads as minutes and seconds`() {
        assertEquals("0:00", VideoRules.duration(0))
        assertEquals("0:05", VideoRules.duration(5_000))
        assertEquals("1:04", VideoRules.duration(64_000))
        assertEquals("3:00", VideoRules.duration(180_000))
    }

    @Test
    fun `sizes read the way a person says them`() {
        assertEquals("900 B", VideoRules.humanSize(900))
        assertEquals("1 KB", VideoRules.humanSize(1024))
        assertEquals("820 KB", VideoRules.humanSize(820 * 1024))
        assertEquals("12.5 MB", VideoRules.humanSize((12.5 * 1024 * 1024).toLong()))
    }
}
