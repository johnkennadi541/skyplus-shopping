package com.skyplus.shopping.data.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

/**
 * Turns a picked photo into bytes small enough to upload.
 *
 * Two passes, and the second one exists because the first is a guess: JPEG quality does not map
 * linearly to size, so a photo full of detail can stay large at quality 80. Rather than compute the
 * exact quality - which would need several encodes to find - it drops once to 60 and accepts.
 */
object PhotoCompressor {

    data class Result(
        val bytes: ByteArray,
        val mimeType: String = "image/jpeg",
        val width: Int,
        val height: Int,
    ) {
        // A data class holding a ByteArray needs these by hand, or two results with the same bytes
        // compare as different objects.
        override fun equals(other: Any?): Boolean =
            other is Result && bytes.contentEquals(other.bytes) && width == other.width

        override fun hashCode(): Int = bytes.contentHashCode() * 31 + width
    }

    suspend fun compress(context: Context, uri: Uri): Result? = withContext(Dispatchers.IO) {
        // Read the bounds first: decoding a 12 MP photo at full size just to scale it down would
        // cost more memory than most phones want to give.
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, bounds)
        } ?: return@withContext null

        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext null

        val (targetW, targetH) = ImageCompression.targetSize(bounds.outWidth, bounds.outHeight)

        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSizeFor(bounds.outWidth, bounds.outHeight, targetW, targetH)
        }
        val decoded = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, options)
        } ?: return@withContext null

        val scaled = if (decoded.width == targetW && decoded.height == targetH) {
            decoded
        } else {
            Bitmap.createScaledBitmap(decoded, targetW, targetH, true)
        }

        var bytes = encode(scaled, ImageCompression.QUALITY)
        if (ImageCompression.needsSecondPass(bytes.size)) {
            bytes = encode(scaled, ImageCompression.RETRY_QUALITY)
        }

        if (scaled !== decoded) decoded.recycle()
        scaled.recycle()

        Result(bytes = bytes, width = targetW, height = targetH)
    }

    private fun encode(bitmap: Bitmap, quality: Int): ByteArray =
        ByteArrayOutputStream().use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
            out.toByteArray()
        }

    /**
     * The power-of-two subsample that gets closest to the target without going under it.
     *
     * Decoding at 1/4 and scaling up to the target is much cheaper in memory than decoding at full
     * size and scaling down, and at these sizes the difference is invisible.
     */
    private fun sampleSizeFor(
        sourceWidth: Int,
        sourceHeight: Int,
        targetWidth: Int,
        targetHeight: Int,
    ): Int {
        var sample = 1
        var w = sourceWidth
        var h = sourceHeight
        while (w / 2 >= targetWidth && h / 2 >= targetHeight) {
            w /= 2
            h /= 2
            sample *= 2
        }
        return sample
    }
}
