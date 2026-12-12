package com.skyplus.shopping

import android.app.Application
import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Debug-only crash recorder.
 *
 * This file lives in the debug source set, so it is not compiled into a release build at all — there
 * is nothing to remember to delete later.
 *
 * It does three things when the app throws:
 * 1. writes the full stack trace to the phone's Downloads folder, where any file manager can open it
 *    and share it, with no permission and no computer needed;
 * 2. falls back to the app's own files directory if Downloads is unavailable;
 * 3. posts a notification with the exception's name, in case the person would rather read that.
 *
 * It then hands the exception to whatever handler was there before, so the app still crashes the way
 * it would have. This records the crash; it does not swallow it.
 */
object CrashCatcher {

    private const val CHANNEL_ID = "debug-crash"
    private const val FILE_PREFIX = "skyplus-crash"

    fun install(app: Application) {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching { record(app, error) }
            if (previous != null) {
                previous.uncaughtException(thread, error)
            } else {
                android.os.Process.killProcess(android.os.Process.myPid())
            }
        }
    }

    private fun record(app: Application, error: Throwable) {
        val stamp = SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.US).format(Date())
        val body = buildString {
            appendLine("SkyPlus debug crash report")
            appendLine("time: " + SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date()))
            appendLine("package: " + app.packageName)
            appendLine("android: " + Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ")")
            appendLine("device: " + Build.MANUFACTURER + " " + Build.MODEL)
            appendLine()
            appendLine(Log.getStackTraceString(error))
        }

        val saved = writeToDownloads(app, FILE_PREFIX + "-" + stamp + ".txt", body)
            ?: writeToAppFiles(app, FILE_PREFIX + "-" + stamp + ".txt", body)

        notify(app, error, saved)
    }

    /** The Downloads folder, which a file manager can open. No permission needed on API 29+. */
    private fun writeToDownloads(app: Application, name: String, body: String): String? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        return runCatching {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, name)
                put(MediaStore.Downloads.MIME_TYPE, "text/plain")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val resolver = app.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: return null
            resolver.openOutputStream(uri)?.use { it.write(body.toByteArray()) }
            values.clear()
            values.put(MediaStore.Downloads.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            "Downloads/" + name
        }.getOrNull()
    }

    private fun writeToAppFiles(app: Application, name: String, body: String): String? =
        runCatching {
            val dir = app.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS)
                ?: File(app.filesDir, "crashes")
            if (!dir.exists()) dir.mkdirs()
            val file = File(dir, name)
            file.writeText(body)
            file.absolutePath
        }.getOrNull()

    private fun notify(app: Application, error: Throwable, savedAt: String?) {
        runCatching {
            val manager = NotificationManagerCompat.from(app)
            manager.createNotificationChannel(
                NotificationChannelCompat.Builder(CHANNEL_ID, NotificationManagerCompat.IMPORTANCE_HIGH)
                    .setName("Debug crash reports")
                    .setDescription("Debug builds only: records why the app stopped.")
                    .build()
            )

            val firstLine = (error.message ?: "").lineSequence().firstOrNull().orEmpty()
            val text = buildString {
                append(error.javaClass.name)
                if (firstLine.isNotBlank()) append(": ").append(firstLine.take(120))
                if (savedAt != null) append("\nSaved to ").append(savedAt)
            }

            val notification = NotificationCompat.Builder(app, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.stat_notify_error)
                .setContentTitle("SkyPlus stopped")
                .setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setAutoCancel(true)
                .build()

            // If the notification permission was never granted this throws nothing; the file above
            // is the fallback that always works.
            manager.notify(9_001, notification)
        }
    }
}
