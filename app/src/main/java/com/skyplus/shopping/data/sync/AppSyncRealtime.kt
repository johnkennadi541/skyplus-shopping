package com.skyplus.shopping.data.sync

import android.util.Base64
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * The live connection to AppSync, so a change reaches this phone instead of being asked for.
 *
 * WhatsApp behaves the way it does because the server pushes; this is the same idea, at the size
 * this app needs. AppSync speaks a small protocol over a WebSocket:
 *
 *   1. open wss://<api>.appsync-realtime-api.<region>.amazonaws.com/graphql with the auth header
 *      and an empty payload, both base64-encoded in the query string;
 *   2. send `connection_init`;
 *   3. on `connection_ack`, send one `start` per subscription field — AppSync allows exactly one
 *      root field per subscription, so the chat and the list are two starts, not one;
 *   4. every `data` message is a change, and all this class does with it is call [onChange].
 *
 * That last point is deliberate. The event is treated as a nudge to run the sync that already
 * exists, not as the data itself: the merge rules, the conflict handling and the local write all
 * stay in one place instead of being duplicated per subscription. A second of latency, no second
 * source of truth.
 *
 * Failure is not fatal. If the socket cannot be opened, or the schema has no subscriptions yet, the
 * app falls back to the poll it already had — a live connection is an improvement, not a
 * dependency.
 */
class AppSyncRealtime(
    private val endpoint: String,
    private val tokenProvider: suspend () -> String?,
    private val onChange: () -> Unit,
) {

    private val client = OkHttpClient.Builder()
        .pingInterval(30, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    private val running = AtomicBoolean(false)
    private var socket: WebSocket? = null
    private var household: String? = null
    private var attempt = 0
    private var lastStartAt = 0L

    /** Why the last attempt failed, for the diagnostics screen. */
    @Volatile
    var lastError: String? = null
        private set

    val isConnected: Boolean get() = socket != null

    /** Opens the socket for one household, replacing any previous one. */
    suspend fun connect(householdId: String) {
        if (householdId.isBlank() || endpoint.isBlank()) return
        if (running.get() && household == householdId && socket != null) return

        close()
        household = householdId
        running.set(true)
        open()
    }

    fun close() {
        running.set(false)
        runCatching { socket?.close(1000, "bye") }
        socket = null
    }

    private suspend fun open() {
        val token = runCatching { tokenProvider() }.getOrNull()
        if (token.isNullOrBlank()) {
            lastError = "No signed-in token, so no live connection"
            return
        }
        val url = runCatching { realtimeUrl(token) }.getOrNull()
        if (url == null) {
            lastError = "The sync endpoint is not a usable URL"
            return
        }

        lastStartAt = System.currentTimeMillis()
        val request = Request.Builder().url(url).build()
        socket = client.newWebSocket(request, Listener(token))
    }

    /**
     * wss://<api>.appsync-realtime-api.<region>.amazonaws.com/graphql
     *
     * Built from the one endpoint the build already knows, so a new region needs no new setting.
     * The header carries the Cognito ID token; this API has no API-key auth, so the token is the
     * only thing it will accept.
     */
    private fun realtimeUrl(token: String): String {
        val host = endpoint.substringAfter("://").substringBefore("/")
        val realtimeHost = host.replace("appsync-api", "appsync-realtime-api")
        val header = base64("""{"host":"$host","Authorization":"$token"}""")
        val payload = base64("{}")
        return "wss://$realtimeHost/graphql?header=$header&payload=$payload"
    }

    private fun base64(json: String): String =
        URLEncoder.encode(
            Base64.encodeToString(json.toByteArray(), Base64.NO_WRAP),
            "UTF-8"
        )

    private fun subscriptionQuery(field: String, idArgument: Boolean): String {
        val args = if (idArgument) "(householdId: \"$household\")" else ""
        return "subscription { $field$args { id } }"
    }

    private inner class Listener(private val token: String) : WebSocketListener() {

        override fun onOpen(webSocket: WebSocket, response: Response) {
            attempt = 0
            webSocket.send("""{"type":"connection_init"}""")
        }

        override fun onMessage(webSocket: WebSocket, text: String) {
            val type = runCatching { JSONObject(text).optString("type") }.getOrNull() ?: return
            when (type) {
                "connection_ack" -> startSubscriptions(webSocket, token)
                "data" -> onChange()
                "ka" -> Unit
                "error" -> {
                    // A missing subscription field lands here. It is not worth crashing over: the
                    // poll still runs, so the app keeps working while the schema catches up.
                    lastError = text.take(300)
                }
                "complete" -> Unit
            }
        }

        override fun onFailure(webSocket: WebSocket, error: Throwable, response: Response?) {
            lastError = error.message ?: "The live connection failed"
            socket = null
            reschedule()
        }

        override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
            socket = null
            if (running.get() && code != 1000) reschedule()
        }
    }

    private fun startSubscriptions(webSocket: WebSocket, token: String) {
        val host = endpoint.substringAfter("://").substringBefore("/")
        val auth = """{"host":"$host","Authorization":"$token"}"""
        listOf(
            "1" to subscriptionQuery("onChatMessage", true),
            "2" to subscriptionQuery("onShoppingItem", true)
        ).forEach { (id, query) ->
            val start = """{"id":"$id","type":"start","payload":{"data":${JSONObject.quote(query)},"extensions":{"authorization":$auth}}}"""
            webSocket.send(start)
        }
    }

    /**
     * Tries again, further apart each time, up to a minute.
     *
     * A phone loses signal in a lift and on a train, and a socket that gives up for good turns a
     * thirty-second tunnel into a chat that never updates again.
     */
    private fun reschedule() {
        if (!running.get()) return
        val delayMs = (1_000L shl attempt.coerceAtMost(6)).coerceAtMost(60_000L)
        attempt++
        if (System.currentTimeMillis() - lastStartAt < 1_000L) return
        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
            if (running.get() && socket == null) {
                kotlinx.coroutines.runBlocking { open() }
            }
        }, delayMs)
    }
}
