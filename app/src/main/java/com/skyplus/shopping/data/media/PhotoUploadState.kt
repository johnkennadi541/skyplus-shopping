package com.skyplus.shopping.data.media

/** What the composer shows while a photo is being sent. */
sealed interface PhotoUploadState {
    data object Idle : PhotoUploadState

    /** @param progress 0.0 to 1.0. */
    data class Uploading(val progress: Float) : PhotoUploadState

    data class Failed(val message: String) : PhotoUploadState
}

/** The media types a message can carry. */
object MediaType {
    const val IMAGE = "IMAGE"
    const val VIDEO = "VIDEO"
    const val AUDIO = "AUDIO"
}
