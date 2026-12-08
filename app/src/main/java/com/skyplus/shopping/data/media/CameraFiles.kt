package com.skyplus.shopping.data.media

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File

/**
 * The file the camera app writes into, and the uri it is handed.
 *
 * Kept out of the screen so the naming and the folder rules can be read in one place. The folder is
 * a cache folder on purpose: a capture that is never sent is the system's to clean up, not something
 * that quietly fills the phone.
 */
object CameraFiles {

    /** The folder declared in `res/xml/file_paths.xml`. Changing one without the other breaks it. */
    private const val FOLDER = "captures"

    fun photoFileName(timestamp: Long): String = "capture-$timestamp.jpg"

    fun videoFileName(timestamp: Long): String = "capture-$timestamp.mp4"

    /**
     * A new file plus the content uri to hand the camera app.
     *
     * `FileProvider.getUriForFile` is what makes this survive Android 7 and later; a `file://` uri
     * throws `FileUriExposedException` there.
     */
    fun newCapture(context: Context, fileName: String): Pair<File, Uri>? {
        val dir = File(context.cacheDir, FOLDER).apply { mkdirs() }
        val file = File(dir, fileName)
        val uri = runCatching {
            FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
        }.getOrNull() ?: return null
        return file to uri
    }

    /** Removes a capture that was cancelled or refused, so it does not sit in the cache forever. */
    fun discard(file: File?) {
        runCatching { file?.takeIf { it.exists() }?.delete() }
    }
}
