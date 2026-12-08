package com.skyplus.shopping.data.media

/** What the composer shows while a voice note is being recorded or after it failed. */
sealed interface RecordingState {
    data object Idle : RecordingState

    data class Recording(val elapsedMs: Long) : RecordingState

    data class Failed(val message: String) : RecordingState
}
