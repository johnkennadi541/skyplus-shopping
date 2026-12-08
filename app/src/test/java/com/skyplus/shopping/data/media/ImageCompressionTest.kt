package com.skyplus.shopping.data.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The compression arithmetic decides whether a photo uploads in a second or fails at the limit, so it
 * is tested directly rather than by looking at a picture.
 */
class ImageCompressionTest {

    @Test
    fun `a large landscape photo is scaled to the longest side`() {
        val (w, h) = ImageCompression.targetSize(4000, 3000)
        assertEquals(1600, w)
        assertEquals(1200, h)
    }

    @Test
    fun `a large portrait photo keeps its shape`() {
        val (w, h) = ImageCompression.targetSize(3000, 4000)
        assertEquals(1200, w)
        assertEquals(1600, h)
    }

    @Test
    fun `a small photo is left alone rather than upscaled`() {
        val (w, h) = ImageCompression.targetSize(800, 600)
        assertEquals(800, w)
        assertEquals(600, h)
        assertEquals(1f, ImageCompression.scaleFor(800, 600), 0.0001f)
    }

    @Test
    fun `an already square photo stays square`() {
        val (w, h) = ImageCompression.targetSize(3200, 3200)
        assertEquals(w, h)
        assertEquals(1600, w)
    }

    @Test
    fun `a nonsense size does not divide by zero`() {
        val (w, h) = ImageCompression.targetSize(0, 0)
        assertEquals(1, w)
        assertEquals(1, h)
    }

    @Test
    fun `a target is never zero pixels`() {
        val (w, h) = ImageCompression.targetSize(4000, 1)
        assertTrue(w >= 1)
        assertTrue(h >= 1)
    }

    @Test
    fun `a second pass is asked for only above the ceiling`() {
        assertFalse(ImageCompression.needsSecondPass(200 * 1024))
        assertFalse(ImageCompression.needsSecondPass(ImageCompression.MAX_BYTES))
        assertTrue(ImageCompression.needsSecondPass(ImageCompression.MAX_BYTES + 1))
    }

    @Test
    fun `the retry quality is lower than the first pass`() {
        assertTrue(ImageCompression.RETRY_QUALITY < ImageCompression.QUALITY)
    }
}
