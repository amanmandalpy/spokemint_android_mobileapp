package chat.spokemint.android.data.realtime

import chat.spokemint.android.core.config.ServerConfig
import chat.spokemint.android.core.storage.SessionStore
import chat.spokemint.android.data.remote.SpokemintApiClient
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject

class ChatWebSocketManager(
    private val apiClient: SpokemintApiClient,
    private val store: SessionStore
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var webSocket: WebSocket? = null
    private var heartbeatJob: Job? = null
    @Volatile
    private var pendingConnectDeferred: CompletableDeferred<Boolean>? = null

    private val _connectionState = MutableStateFlow("disconnected")
    val connectionState: StateFlow<String> = _connectionState.asStateFlow()

    private val _events = MutableSharedFlow<JSONObject>(extraBufferCapacity = 128)
    val events: SharedFlow<JSONObject> = _events.asSharedFlow()

    suspend fun connectChat(onReadySessionCheck: (suspend () -> Unit)? = null): Boolean {
        disconnect()
        _connectionState.value = "connecting"
        val deferred = CompletableDeferred<Boolean>()
        pendingConnectDeferred = deferred

        val ticket = runCatching { apiClient.requestWebSocketTicket() }.getOrElse { err ->
            _connectionState.value = "error"
            deferred.complete(false)
            throw err
        }
        onReadySessionCheck?.invoke()

        val url = ServerConfig.buildChatWebSocketUrl(store.baseUrl, ticket)
        val req = Request.Builder().url(url).build()
        webSocket = apiClient.okHttpClient.newWebSocket(
            req,
            object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: Response) {
                    _connectionState.value = "connected"
                    deferred.complete(true)
                    sendJson(JSONObject().put("type", "presence.ping"))
                    heartbeatJob?.cancel()
                    heartbeatJob = scope.launch {
                        while (isActive) {
                            delay(25_000)
                            sendJson(JSONObject().put("type", "presence.ping"))
                        }
                    }
                }

                override fun onMessage(webSocket: WebSocket, text: String) {
                    runCatching { JSONObject(text) }.onSuccess { payload ->
                        _events.tryEmit(payload)
                    }
                }

                override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                    webSocket.close(code, reason)
                    _connectionState.value = "disconnected"
                    deferred.complete(false)
                }

                override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                    heartbeatJob?.cancel()
                    _connectionState.value = "disconnected"
                    deferred.complete(false)
                }

                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                    heartbeatJob?.cancel()
                    _connectionState.value = "error"
                    deferred.complete(false)
                    _events.tryEmit(
                        JSONObject()
                            .put("type", "ws.error")
                            .put("message", t.message ?: "WebSocket connection failed")
                    )
                }
            }
        )
        return withTimeoutOrNull(8_000L) { deferred.await() } ?: false
    }

    suspend fun ensureConnected(timeoutMs: Long = 8_000L): Boolean {
        if (_connectionState.value == "connected" && webSocket != null) return true
        val existing = pendingConnectDeferred
        if (existing != null && !existing.isCompleted) {
            return withTimeoutOrNull(timeoutMs) { existing.await() } ?: false
        }
        return runCatching { connectChat() }.getOrDefault(false)
    }

    fun sendJson(payload: JSONObject): Boolean {
        return webSocket?.send(payload.toString()) == true
    }

    fun joinQueue(
        mode: String,
        discoveryMode: String,
        preferredLanguage: String,
        preferredCountry: String,
        preferredRegion: String,
        preferredGender: String,
        interests: List<String>
    ): Boolean {
        val obj = buildQueuePayload(
            eventType = "queue.join",
            mode = mode,
            discoveryMode = discoveryMode,
            preferredLanguage = preferredLanguage,
            preferredCountry = preferredCountry,
            preferredRegion = preferredRegion,
            preferredGender = preferredGender,
            interests = interests,
            forceFresh = true
        )
        return sendJson(obj)
    }

    fun leaveQueue(): Boolean = sendJson(JSONObject().put("type", "queue.leave"))

    fun nextPartner(
        mode: String,
        discoveryMode: String,
        preferredLanguage: String,
        preferredCountry: String,
        preferredRegion: String,
        preferredGender: String,
        interests: List<String>
    ): Boolean {
        val obj = buildQueuePayload(
            eventType = "chat.next",
            mode = mode,
            discoveryMode = discoveryMode,
            preferredLanguage = preferredLanguage,
            preferredCountry = preferredCountry,
            preferredRegion = preferredRegion,
            preferredGender = preferredGender,
            interests = interests,
            autoRequeue = true
        )
        return sendJson(obj)
    }

    fun endChat(
        autoRequeue: Boolean,
        mode: String,
        discoveryMode: String,
        preferredLanguage: String,
        preferredCountry: String,
        preferredRegion: String,
        preferredGender: String,
        interests: List<String>
    ): Boolean {
        val obj = if (autoRequeue) {
            buildQueuePayload(
                eventType = "chat.end",
                mode = mode,
                discoveryMode = discoveryMode,
                preferredLanguage = preferredLanguage,
                preferredCountry = preferredCountry,
                preferredRegion = preferredRegion,
                preferredGender = preferredGender,
                interests = interests,
                autoRequeue = true
            )
        } else {
            JSONObject()
                .put("type", "chat.end")
                .put("auto_requeue", false)
        }
        return sendJson(obj)
    }

    companion object {
        fun buildQueuePayload(
            eventType: String,
            mode: String,
            discoveryMode: String,
            preferredLanguage: String,
            preferredCountry: String,
            preferredRegion: String,
            preferredGender: String,
            interests: List<String>,
            forceFresh: Boolean = false,
            autoRequeue: Boolean = false
        ): JSONObject {
            val obj = JSONObject()
                .put("type", eventType)
                .put("mode", mode)
                .put("discovery_mode", discoveryMode)
                .put("language", preferredLanguage)
                .put("country", preferredCountry)
                .put("region", preferredRegion)
                .put("gender_filter", preferredGender)
                .put("interests", JSONArray(interests))
            if (forceFresh) obj.put("force_fresh", true)
            if (autoRequeue) obj.put("auto_requeue", true)
            return obj
        }
    }

    fun sendTextMessage(body: String, clientMsgId: String): Boolean =
        sendJson(
            JSONObject()
                .put("type", "chat.message")
                .put("body", body)
                .put("client_msg_id", clientMsgId)
        )

    fun sendTyping(isTyping: Boolean): Boolean =
        sendJson(JSONObject().put("type", "chat.typing").put("is_typing", isTyping))

    fun sendReaction(targetMsgId: String, emoji: String): Boolean =
        sendJson(
            JSONObject()
                .put("type", "chat.reaction")
                .put("target_msg_id", targetMsgId)
                .put("emoji", emoji)
        )

    fun disconnect() {
        heartbeatJob?.cancel()
        heartbeatJob = null
        webSocket?.close(1000, "Client closing")
        webSocket = null
        _connectionState.value = "disconnected"
    }
}
