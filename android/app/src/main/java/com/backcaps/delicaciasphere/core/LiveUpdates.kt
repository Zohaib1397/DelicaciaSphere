package com.backcaps.delicaciasphere.core

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener

/** A small Pusher-protocol client. Events only say that something changed; whoever listens loads it again. Main thread only. */
class LiveUpdates(private val api: Api, private val scope: CoroutineScope) {
    private var config: AppConfig.Live? = null
    private var socket: WebSocket? = null
    private var socketId: String? = null
    private var retry: Job? = null
    private var wait = 1_000L
    private val handlers = mutableMapOf<String, MutableSet<() -> Unit>>()

    fun start(live: AppConfig.Live?) {
        stop()
        if (live == null || api.token == null) return
        config = live
        open()
    }

    fun stop() {
        retry?.cancel()
        config = null
        socketId = null
        socket?.close(1000, null)
        socket = null
    }

    /** Listens until the coroutine is cancelled. */
    suspend fun listen(channel: String, onEvent: () -> Unit): Nothing {
        val isNew = channel !in handlers
        handlers.getOrPut(channel) { mutableSetOf() }.add(onEvent)
        if (isNew) scope.launch { subscribe(channel) }
        try { awaitCancellation() } finally {
            handlers[channel]?.remove(onEvent)
            if (handlers[channel]?.isEmpty() == true) {
                handlers.remove(channel)
                send(mapOf("event" to "pusher:unsubscribe", "data" to mapOf("channel" to channel)))
            }
        }
    }

    private fun open() {
        val c = config ?: return
        val url = "${if (c.useTls) "https" else "http"}://${c.host}:${c.port}/app/${c.key}?protocol=7&client=kotlin&version=1.0"
        socket = api.http.newWebSocket(Request.Builder().url(url).build(), object : WebSocketListener() {
            override fun onMessage(webSocket: WebSocket, text: String) { scope.launch { if (webSocket === socket) receive(text) } }
            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) { scope.launch { lost(webSocket) } }
            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) { webSocket.close(1000, null) }
            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) { scope.launch { lost(webSocket) } }
        })
    }

    private fun lost(old: WebSocket) {
        if (old !== socket || config == null) return
        socketId = null
        retry?.cancel()
        retry = scope.launch { delay(wait); wait = (wait * 2).coerceAtMost(60_000); open() }
    }

    private suspend fun receive(text: String) {
        val message = runCatching { Json.parseToJsonElement(text).jsonObject }.getOrNull() ?: return
        val event = message["event"]?.jsonPrimitive?.content ?: return
        when {
            event == "pusher:connection_established" -> {
                val data = Json.parseToJsonElement(message["data"]!!.jsonPrimitive.content).jsonObject
                socketId = data["socket_id"]?.jsonPrimitive?.content
                wait = 1_000
                handlers.keys.toList().forEach { subscribe(it) }
            }
            event == "pusher:ping" -> send(mapOf("event" to "pusher:pong", "data" to emptyMap<String, String>()))
            !event.startsWith("pusher") -> message["channel"]?.jsonPrimitive?.content?.let { handlers[it]?.toList()?.forEach { handler -> handler() } }
        }
    }

    private suspend fun subscribe(channel: String) {
        val id = socketId ?: return
        val auth = runCatching { api.post<SocketAuth>("broadcasting/auth", mapOf("socket_id" to id, "channel_name" to channel)) }.getOrNull() ?: return
        if (id == socketId && channel in handlers) send(mapOf("event" to "pusher:subscribe", "data" to mapOf("channel" to channel, "auth" to auth.auth)))
    }

    private fun send(message: Map<String, Any>) { socket?.send(message.toJson().toString()) }
}
