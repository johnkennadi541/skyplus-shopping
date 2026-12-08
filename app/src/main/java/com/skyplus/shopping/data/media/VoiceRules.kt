package com.skyplus.shopping.data.media

/**
 * What counts as a voice note worth sending.
 *
 * The minimum matters more than the maximum: a tap that starts and stops the recorder produces a
 * file of a few milliseconds, and a message with an unplayable blip in it is worse than no message.
 */
object VoiceRules {

    /** 3 minutes. A shopping note is a sentence, not a podcast. */
    const val MAX_DURATION_MS = 3 * 60 * 1000L

    /** Below this it was a mis-tap, not a recording. */
    const val MIN_DURATION_MS = 800L

    sealed interface Check {
        data object Ok : Check

        data class Rejected(val message: String) : Check
    }

    /**
     * @param durationMs how long the recording ran
     * @param sizeBytes the file on disk, which can be 0 if the encoder never started
     */
    fun check(durationMs: Long, sizeBytes: Long): Check =
        when {
            sizeBytes <= 0L -> Check.Rejected("Nothing was recorded")
            durationMs < MIN_DURATION_MS -> Check.Rejected("Hold the mic a little longer to record")
            durationMs > MAX_DURATION_MS ->
                Check.Rejected(
                    "That note is " + duration(durationMs) +
                        " - the limit is " + duration(MAX_DURATION_MS)
                )
            else -> Check.Ok
        }

    /** "0:07", "1:32". Voice notes are seconds and minutes, never hours. */
    fun duration(millis: Long): String {
        if (millis <= 0) return "0:00"
        val totalSeconds = millis / 1000
        return (totalSeconds / 60).toString() + ":" +
            (totalSeconds % 60).toString().padStart(2, '0')
    }

    /** The timer shown while recording, which counts up in tenths under ten seconds. */
    fun recordingLabel(millis: Long): String {
        if (millis < 10_000) {
            val seconds = millis / 1000
            val tenths = (millis % 1000) / 100
            return "$seconds.$tenths"
        }
        return duration(millis)
    }
}
