package com.example.livewatchlist.data.remote

import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.callbackFlow
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import javax.inject.Inject

sealed interface SocketEvent {
    data object Opened : SocketEvent
    data class Message(val text: String) : SocketEvent
}

interface WebSocketDataSource {
    fun connect(url: String): Flow<SocketEvent>
}

class OkHttpWebSocketDataSource @Inject constructor(
    private val client: OkHttpClient,
) : WebSocketDataSource {

    override fun connect(url: String): Flow<SocketEvent> = callbackFlow {
        val listener = object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                trySend(SocketEvent.Opened)
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                trySend(SocketEvent.Message(text))
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(NORMAL_CLOSURE, null)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                close()
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                close(t)
            }
        }

        val socket = client.newWebSocket(Request.Builder().url(url).build(), listener)
        awaitClose { socket.cancel() }
    }.buffer(capacity = BUFFER_CAPACITY, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    private companion object {
        const val NORMAL_CLOSURE = 1000
        // Drop oldest rather than block OkHttp's reader — stale prices aren't useful.
        const val BUFFER_CAPACITY = 512
    }
}
