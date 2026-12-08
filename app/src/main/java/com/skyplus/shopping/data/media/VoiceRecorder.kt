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
            target
        }.getOrElse {
            // A recorder left half-prepared holds the microphone until it is released, and then the
            // next attempt fails too.
            runCatching { created.release() }
            target.delete()
            null
        }
    }

    /** Stops and returns the file with how long it ran. */
    fun stop(): Pair<File, Long>? {
        val current = recorder ?: return null
        val duration = System.currentTimeMillis() - startedAt
        recorder = null
        runCatching { current.stop() }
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
