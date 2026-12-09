package com.skyplus.shopping.data.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

/**
 * Turns any picked or captured photo into bytes small enough to upload.
 *
 * The rules, in the order they matter:
 *
 * 1. **Never reject a photo before trying.** A camera photo is 4–12 MB and that is normal, not an
 *    error. The size that matters is the size after compression.
 * 2. **Never decode at full size.** A 108 MP photo decoded whole is 400 MB of bitmap and the system
 *    kills the app with no message. Bounds are read first, then the image is subsampled on the way
 *    in.
 * 3. **Never send a sideways photo.** Most Android cameras write landscape pixels plus an EXIF
 *    rotation tag. Ignore the tag and a portrait photo arrives rotated.
 * 4. **Fall back rather than fail.** Some formats cannot be decoded by BitmapFactory on every
 *    device; API 28+ has ImageDecoder, which can.
 */
object PhotoCompressor {

    data class Result(
        val bytes: ByteArray,
        val mimeType: String = "image/jpeg",
        val width: Int,
        val height: Int,
        /** Degrees the image had to be turned, for the diagnostic log. */
        val rotationDegrees: Int = 0,
    ) {
        // A data class holding a ByteArray needs these by hand, or two results with the same bytes
        // compare as different objects.
        override fun equals(other: Any?): Boolean =
            other is Result && bytes.contentEquals(other.bytes) && width == other.width

        override fun hashCode(): Int = bytes.contentHashCode() * 31 + width
    }

    /** Returns null only when the image genuinely cannot be read. Never because it was large. */
    suspend fun compress(context: Context, uri: Uri): Result? = withContext(Dispatchers.IO) {
        runCatching { compressOrNull(context, uri) }.getOrNull()
    }

    private fun compressOrNull(context: Context, uri: Uri): Result? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        runCatching {
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
        }

        val sourceWidth = bounds.outWidth
        val sourceHeight = bounds.outHeight

        // Some formats report nothing to BitmapFactory - HEIC on older devices is the usual one.
        // That is not a reason to refuse the photo; ImageDecoder can often read it.
        if (sourceWidth <= 0 || sourceHeight <= 0) {
            return decodeWithImageDecoder(context, uri)
        }

        val (targetW, targetH) = ImageCompression.targetSize(sourceWidth, sourceHeight)

        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSizeFor(sourceWidth, sourceHeight, targetW, targetH)
        }
        val decoded = runCatching {
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, options)
            }
        }.getOrNull() ?: return decodeWithImageDecoder(context, uri)

        return runCatching {
            val scaled = if (decoded.width == targetW && decoded.height == targetH) {
                decoded
            } else {
                Bitmap.createScaledBitmap(decoded, targetW, targetH, true)
            }
            val rotation = readRotation(context, uri)
            val upright = applyRotation(scaled, rotation)
            val bytes = encodeWithinLimit(upright)

            val result = Result(
                bytes = bytes,
                width = upright.width,
                height = upright.height,
                rotationDegrees = rotation
            )

            if (upright !== scaled) upright.recycle()
            if (scaled !== decoded) scaled.recycle()
            decoded.recycle()

            result
        }.getOrElse {
            decoded.recycle()
            // A decode that failed after reporting a size is the one case worth a second route.
            decodeWithImageDecoder(context, uri)
        }
    }

    /**
     * The fallback for a format BitmapFactory could not size or decode.
     *
     * ImageDecoder is API 28+, handles HEIC and wide-gamut JPEG, and can be told a target size
     * directly - which is better than subsampling, because it decodes straight to the size wanted
     * instead of decoding large and shrinking.
     */
    private fun decodeWithImageDecoder(context: Context, uri: Uri): Result? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return null

        return runCatching {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            val decoded = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                val (w, h) = ImageCompression.targetSize(info.size.width, info.size.height)
                decoder.setTargetSize(w, h)
                // Software bitmap: the encoder needs pixels it can read, not a hardware handle.
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.isMutableRequired = false
            }

            val (targetW, targetH) = ImageCompression.targetSize(decoded.width, decoded.height)
            val scaled = if (decoded.width == targetW && decoded.height == targetH) {
                decoded
            } else {
                Bitmap.createScaledBitmap(decoded, targetW, targetH, true)
            }

            // ImageDecoder applies the EXIF rotation itself, so this is normally a no-op here.
            val rotation = readRotation(context, uri)
            val upright = applyRotation(scaled, rotation)
            val bytes = encodeWithinLimit(upright)

            val result = Result(
                bytes = bytes,
                width = upright.width,
                height = upright.height,
                rotationDegrees = rotation
            )

            if (upright !== scaled) upright.recycle()
            if (scaled !== decoded) scaled.recycle()
            decoded.recycle()

            result
        }.getOrNull()
    }

    /** JPEG at 80, dropping once to 60 if the result is still over the ceiling. */
    private fun encodeWithinLimit(bitmap: Bitmap): ByteArray {
        var bytes = encode(bitmap, ImageCompression.QUALITY)
        if (ImageCompression.needsSecondPass(bytes.size)) {
            bytes = encode(bitmap, ImageCompression.RETRY_QUALITY)
        }
        return bytes
    }

    /** EXIF rotation in degrees: 0, 90, 180 or 270. Unreadable tags mean zero, not a failure. */
    private fun readRotation(context: Context, uri: Uri): Int = runCatching {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            val exif = ExifInterface(stream)
            when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90
                ExifInterface.ORIENTATION_ROTATE_180 -> 180
                ExifInterface.ORIENTATION_ROTATE_270 -> 270
                // Mirrored orientations are rare; turning them is still better than leaving them
                // upside down, and a full flip matrix is not worth the extra code path here.
                else -> 0
            }
        } ?: 0
    }.getOrDefault(0)

    private fun applyRotation(bitmap: Bitmap, degrees: Int): Bitmap {
        if (degrees == 0) return bitmap
        val matrix = Matrix().apply { postRotate(degrees.toFloat()) }
        return runCatching {
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        }.getOrDefault(bitmap)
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
