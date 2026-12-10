package com.skyplus.shopping.data.media

import android.content.Context
import android.media.MediaPlayer
import android.net.Uri
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Plays one voice note at a time, and says which one.
 *
 * One player for the whole screen on purpose: two clips playing over each other is the kind of thing
 * that happens when each bubble owns a player, and the fix afterwards is always a singleton.
 */
class VoicePlayer(private val context: Context, private val scope: CoroutineScope) {

    data class State(
        /** The message id currently loaded, or null. */
        val messageId: String? = null,
        val isPlaying: Boolean = false,
        val positionMs: Long = 0L,
        val durationMs: Long = 0L,
        /** 0.0 to 1.0, for the progress bar. */
        val progress: Float = 0f,
    )

    private val state = MutableStateFlow(State())
    val playback: StateFlow<State> = state.asStateFlow()

    private var player: MediaPlayer? = null
    private var ticker: Job? = null

    /**
     * Plays [url] for [messageId]. Tapping the one that is playing pauses it; tapping another stops
     * the first, because two notes playing at once is never what anyone wanted.
     */
    fun toggle(messageId: String, url: String, headers: Map<String, String> = emptyMap()) {
        val current = state.value
        if (current.messageId == messageId) {
            val active = player
            if (active != null) {
                if (active.isPlaying) {
                    active.pause()
                    stopTicker()
                    state.value = current.copy(isPlaying = false)
                } else {
                    active.start()
                    startTicker(messageId)
                    state.value = current.copy(isPlaying = true)
                }
                return
            }
        }
        play(messageId, url, headers)
    }

    /**
     * @param headers sent with the request. Media is private now, so a voice note is only playable
     *   with the listener's ID token attached. `MediaPlayer.setDataSource(Context, Uri, headers)` is
     *   the overload that carries them; the plain `setDataSource(String)` sends none.
     *
     *   [context] must be the application context. It is only used to open the stream, but a
     *   player that outlives the screen would hold an Activity alive if it kept one.
     */
    private fun play(messageId: String, url: String, headers: Map<String, String>) {
        release()
        val created = MediaPlayer()
        player = created
        state.value = State(messageId = messageId, isPlaying = false)

        runCatching {
            created.setDataSource(context, Uri.parse(url), headers)
            created.setOnPreparedListener {
                it.start()
                state.value = state.value.copy(
                    isPlaying = true,
                    durationMs = it.duration.toLong()
                )
                startTicker(messageId)
            }
            created.setOnCompletionListener {
                stopTicker()
                // Back to the start rather than stopping mid-bar, so it can be replayed with one tap.
                state.value = State(messageId = messageId)
            }
            created.setOnErrorListener { _, _, _ ->
                stopTicker()
                state.value = State()
                true
            }
            created.prepareAsync()
        }.onFailure {
            release()
            state.value = State()
        }
    }

    private fun startTicker(messageId: String) {
        stopTicker()
        ticker = scope.launch {
            while (true) {
                val active = player ?: break
                val position = runCatching { active.currentPosition.toLong() }.getOrDefault(0L)
                val duration = runCatching { active.duration.toLong() }.getOrDefault(0L)
                val current = state.value
                if (current.messageId == messageId) {
                    state.value = current.copy(
                        positionMs = position,
                        durationMs = if (duration > 0) duration else current.durationMs,
                        progress = if (duration > 0) {
                            (position.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
                        } else {
                            0f
                        }
                    )
                }
                delay(200)
            }
        }
    }

    private fun stopTicker() {
        ticker?.cancel()
        ticker = null
    }

    /** Called when the screen goes away: the sound must stop with it. */
    fun release() {
        stopTicker()
        runCatching { player?.stop() }
        runCatching { player?.release() }
        player = null
        state.value = State()
    }
}
