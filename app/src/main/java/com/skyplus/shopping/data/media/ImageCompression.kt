package com.skyplus.shopping.data.media

/**
 * How much to shrink a photo before it is uploaded.
 *
 * The arithmetic is separated from the Android calls on purpose: it is the part that decides whether
 * a 12 MP camera photo becomes 200 KB or 4 MB, and it can be tested without a phone.
 */
object ImageCompression {

    /** Longest side, in pixels. Enough to read a receipt or a shelf label; not enough to hurt. */
    const val MAX_DIMENSION = 1600

    /** JPEG quality. 80 is the point where a photo still looks like the photo. */
    const val QUALITY = 80

    /** Hard ceiling on the uploaded bytes. A shopping photo has no business being larger. */
    const val MAX_BYTES = 600 * 1024

    /**
     * The scale factor to apply, never above 1.
     *
     * A small photo is left alone rather than upscaled: enlarging it would cost bytes and add no
     * detail, which is the worst of both.
     */
    fun scaleFor(width: Int, height: Int, maxDimension: Int = MAX_DIMENSION): Float {
        if (width <= 0 || height <= 0) return 1f
        val longest = maxOf(width, height)
        if (longest <= maxDimension) return 1f
        return maxDimension.toFloat() / longest.toFloat()
    }

    /** The size after scaling, rounded and never below one pixel. */
    fun targetSize(width: Int, height: Int, maxDimension: Int = MAX_DIMENSION): Pair<Int, Int> {
        val scale = scaleFor(width, height, maxDimension)
        val w = (width * scale).toInt().coerceAtLeast(1)
        val h = (height * scale).toInt().coerceAtLeast(1)
        return w to h
    }

    /** Whether the result is still too large and needs a second pass at lower quality. */
    fun needsSecondPass(bytes: Int): Boolean = bytes > MAX_BYTES

    /** The lower quality used by that second pass. Still readable, roughly a third smaller. */
    const val RETRY_QUALITY = 60
}
