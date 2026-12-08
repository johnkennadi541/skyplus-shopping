package com.skyplus.shopping.data.media

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

/**
 * Reads what a picked video is, and grabs one frame from it.
 *
 * The frame is taken at one second rather than at zero: the first frame of a phone video is very
 * often black, and a black square in a chat bubble tells nobody anything.
 */
object VideoInspector {

    data class Metadata(
        val durationMs: Long,
        val sizeBytes: Long,
        val mimeType: String,
        val displayName: String,
    )

    suspend fun inspect(context: Context, uri: Uri): Metadata? = withContext(Dispatchers.IO) {
        runCatching {
            val size = context.contentResolver.openAssetFileDescriptor(uri, "r")
                ?.use { it.length }
                ?: 0L
            val mime = context.contentResolver.getType(uri) ?: "video/mp4"
            val name = queryName(context, uri) ?: ("video-" + System.currentTimeMillis() + ".mp4")

            val retriever = MediaMetadataRetriever()
            val duration = try {
                retriever.setDataSource(context, uri)
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull() ?: 0L
            } finally {
                runCatching { retriever.release() }
            }

            Metadata(durationMs = duration, sizeBytes = size, mimeType = mime, displayName = name)
        }.getOrNull()
    }

    /** One frame, as JPEG bytes, already small enough to upload as a preview. */
    suspend fun thumbnail(context: Context, uri: Uri): ByteArray? = withContext(Dispatchers.IO) {
        runCatching {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, uri)
                // One second in, or the midpoint of a very short clip.
                val duration = retriever
                    .extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull() ?: 0L
                val atMs = if (duration > 2_000) 1_000L else duration / 2
                val frame: Bitmap = retriever.getFrameAtTime(
                    atMs * 1_000,
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC
                ) ?: return@runCatching null

                val (w, h) = ImageCompression.targetSize(
                    frame.width, frame.height, VideoRules.THUMBNAIL_DIMENSION
                )
                val scaled = if (frame.width == w && frame.height == h) frame
                else Bitmap.createScaledBitmap(frame, w, h, true)

                val bytes = ByteArrayOutputStream().use { out ->
                    scaled.compress(Bitmap.CompressFormat.JPEG, 75, out)
                    out.toByteArray()
                }
                if (scaled !== frame) frame.recycle()
                scaled.recycle()
                bytes
            } finally {
                runCatching { retriever.release() }
            }
        }.getOrNull()
    }

    private fun queryName(context: Context, uri: Uri): String? =
        runCatching {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (!cursor.moveToFirst()) return@use null
                val index = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                if (index >= 0) cursor.getString(index) else null
            }
        }.getOrNull()
}
