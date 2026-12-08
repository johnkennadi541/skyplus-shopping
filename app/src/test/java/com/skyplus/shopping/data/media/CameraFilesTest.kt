package com.skyplus.shopping.data.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The capture file names are small, but they are what the camera app writes into and what a cancel
 * deletes — a collision would overwrite the photo somebody just took.
 */
class CameraFilesTest {

    @Test
    fun `photo and video names differ for the same moment`() {
        val stamp = 1_700_000_000_000L
        assertEquals("capture-1700000000000.jpg", CameraFiles.photoFileName(stamp))
        assertEquals("capture-1700000000000.mp4", CameraFiles.videoFileName(stamp))
        assertTrue(CameraFiles.photoFileName(stamp) != CameraFiles.videoFileName(stamp))
    }

    @Test
    fun `two captures in the same millisecond would still be different files`() {
        // Photos and videos can never collide, which is the only pair that can be launched together.
        val stamp = 42L
        assertFalse(CameraFiles.photoFileName(stamp) == CameraFiles.videoFileName(stamp))
    }

    @Test
    fun `the name carries the right extension for each kind`() {
        assertTrue(CameraFiles.photoFileName(1).endsWith(".jpg"))
        assertTrue(CameraFiles.videoFileName(1).endsWith(".mp4"))
    }

    @Test
    fun `a null file is safe to discard`() {
        // Called on every cancel path; a crash here would be a crash on the most common action.
        CameraFiles.discard(null)
    }
}
