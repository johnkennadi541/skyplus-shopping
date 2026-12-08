package com.skyplus.shopping.data.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The voice limits decide whether a mis-tap becomes an unplayable message, so they are tested.
 */
class VoiceRulesTest {

    @Test
    fun `a normal note is accepted`() {
        assertEquals(VoiceRules.Check.Ok, VoiceRules.check(5_000, 40_000))
    }

    @Test
    fun `a mis-tap is refused with a sentence a person understands`() {
        val result = VoiceRules.check(200, 1_024)
        assertTrue(result is VoiceRules.Check.Rejected)
        assertTrue((result as VoiceRules.Check.Rejected).message.contains("Hold the mic"))
    }

    @Test
    fun `an empty file is refused even if the timer ran`() {
        val result = VoiceRules.check(5_000, 0)
        assertTrue(result is VoiceRules.Check.Rejected)
        assertTrue((result as VoiceRules.Check.Rejected).message.contains("Nothing was recorded"))
    }

    @Test
    fun `a note over the cap is refused with its own length`() {
        val result = VoiceRules.check(VoiceRules.MAX_DURATION_MS + 1, 40_000)
        assertTrue(result is VoiceRules.Check.Rejected)
        assertTrue((result as VoiceRules.Check.Rejected).message.contains("3:00"))
    }

    @Test
    fun `a note exactly at the minimum is accepted`() {
        assertEquals(VoiceRules.Check.Ok, VoiceRules.check(VoiceRules.MIN_DURATION_MS, 1_024))
    }

    @Test
    fun `a note exactly at the cap is accepted`() {
        assertEquals(
            VoiceRules.Check.Ok,
            VoiceRules.check(VoiceRules.MAX_DURATION_MS, 40_000)
        )
    }

    @Test
    fun `duration reads as minutes and seconds`() {
        assertEquals("0:00", VoiceRules.duration(0))
        assertEquals("0:07", VoiceRules.duration(7_000))
        assertEquals("1:32", VoiceRules.duration(92_000))
        assertEquals("3:00", VoiceRules.duration(180_000))
    }

    @Test
    fun `the recording timer shows tenths under ten seconds`() {
        assertEquals("0.0", VoiceRules.recordingLabel(0))
        assertEquals("1.5", VoiceRules.recordingLabel(1_500))
        assertEquals("9.9", VoiceRules.recordingLabel(9_900))
        // Past ten seconds the tenths stop, because nobody reads a recording timer to 0.1s.
        assertEquals("0:12", VoiceRules.recordingLabel(12_000))
    }
}
