package com.skyplus.shopping.data.media

/**
 * What a video must satisfy before it is worth uploading.
 *
 * The limits are deliberately low. A shopping chat carries a clip of a shelf or a label, not a
 * birthday video, and a 200 MB upload on an Indian mobile connection fails in the middle and costs
 * the user real money.
 */
object VideoRules {

    /** 25 MB. Roughly 60 seconds of phone video at 1080p, compressed. */
    const val MAX_BYTES = 25 * 1024 * 1024L

    /** 3 minutes. Long enough for a walk down an aisle, short enough to still be a message. */
    const val MAX_DURATION_MS = 3 * 60 * 1000L

    /** Anything shorter is a mis-tap. */
    const val MIN_DURATION_MS = 500L

    /** The thumbnail's longest side. A preview never needs more. */
    const val THUMBNAIL_DIMENSION = 720

    sealed interface Check {
        data object Ok : Check

        /** @param message written for a person, not a log. */
        data class Rejected(val message: String) : Check
    }

    /** Checks size first: it is the one that costs money if it slips through. */
    fun check(bytes: Long, durationMs: Long): Check =
        when {
            bytes <= 0 -> Check.Rejected("That video could not be read")
            bytes > MAX_BYTES ->
                Check.Rejected(
                    "That video is " + humanSize(bytes) + " - the limit is " + humanSize(MAX_BYTES)
                )
            durationMs in 1..MIN_DURATION_MS -> Check.Rejected("That video is too short")
            durationMs > MAX_DURATION_MS ->
                Check.Rejected(
                    "That video is " + duration(durationMs) +
                        " - the limit is " + duration(MAX_DURATION_MS)
                )
            else -> Check.Ok
        }

    /** "1:04", "12:30". Minutes and seconds, because a video is never hours long here. */
    fun duration(millis: Long): String {
        if (millis <= 0) return "0:00"
        val totalSeconds = millis / 1000
        val minutes = totalSeconds / 60
        val seconds = totalSeconds % 60
        return minutes.toString() + ":" + seconds.toString().padStart(2, '0')
    }

    /** "820 KB", "12.4 MB". One decimal above a megabyte, none below. */
    fun humanSize(bytes: Long): String =
        when {
            bytes < 1024 -> "$bytes B"
            bytes < 1024 * 1024 -> (bytes / 1024).toString() + " KB"
            else -> {
                val mb = bytes.toDouble() / (1024.0 * 1024.0)
                String.format(java.util.Locale.US, "%.1f MB", mb)
            }
        }
}
