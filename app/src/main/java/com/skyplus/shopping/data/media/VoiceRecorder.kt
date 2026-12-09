package com.skyplus.shopping.data.media

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import java.io.File

/**
 * Records a voice note into a cache file.
 *
 * AAC in an M4A container: every Android phone can record it and every phone can play it, which is
 * not true of the alternatives.
 */
class VoiceRecorder(private val context: Context) {

    private var recorder: MediaRecorder? = null
    private var file: File? = null
    private var startedAt: Long = 0L

    /** Why the last start failed, so the screen can say something specific instead of "failed". */
    var lastError: String? = null
        private set

    val isRecording: Boolean get() = recorder != null

    /** @return the file being written, or null if the microphone could not be opened. */
    fun start(): File? {
        stopQuietly()

        val dir = File(context.cacheDir, "voice").apply { mkdirs() }
        val target = File(dir, "voice-" + System.currentTimeMillis() + ".m4a")

        val created = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }

        return runCatching {
            android.util.Log.d("SkyPlusChat", "Recorder: configuring output to " + target.absolutePath)
            created.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(64_000)
                setAudioSamplingRate(44_100)
                setOutputFile(target.absolutePath)
                prepare()
                start()
            }
            recorder = created
            file = target
            startedAt = System.currentTimeMillis()
            android.util.Log.d("SkyPlusChat", "Recorder: started")
            target
        }.getOrElse { error ->
            // A recorder left half-prepared holds the microphone until it is released, and then the
            // next attempt fails too.
            android.util.Log.e("SkyPlusChat", "Recorder: could not start", error)
            runCatching { created.release() }
            target.delete()
            lastError = error.message ?: "The microphone could not be opened"
            null
        }
    }

    /** Stops and returns the file with how long it ran. */
    fun stop(): Pair<File, Long>? {
        val current = recorder ?: return null
        val duration = System.currentTimeMillis() - startedAt
        recorder = null
        // stop() throws when nothing was captured - a recording shorter than the encoder's first
        // frame. That is a real case, not an error to crash on.
        val stopped = runCatching { current.stop() }
        if (stopped.isFailure) {
            android.util.Log.w("SkyPlusChat", "Recorder: stop failed", stopped.exceptionOrNull())
        }
        runCatching { current.release() }
        val target = file ?: return null
        file = null
        return if (target.exists()) target to duration else null
    }

    /** Throws away the recording in progress. No file, no message. */
    fun cancel() {
        val current = recorder
        recorder = null
        runCatching { current?.stop() }
        runCatching { current?.release() }
        file?.delete()
        file = null
    }

    private fun stopQuietly() {
        runCatching { recorder?.release() }
        recorder = null
    }

    /** The elapsed time, for the live timer. */
    fun elapsed(): Long = if (startedAt == 0L) 0L else System.currentTimeMillis() - startedAt
}
