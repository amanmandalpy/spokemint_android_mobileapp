package chat.spokemint.android.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import chat.spokemint.android.SpokemintApp
import chat.spokemint.android.core.config.ServerConfig
import chat.spokemint.android.core.model.ActorSnapshot
import chat.spokemint.android.core.model.BlockedUserItem
import chat.spokemint.android.core.model.BootstrapData
import chat.spokemint.android.core.model.ChatMessageItem
import chat.spokemint.android.core.model.CommunityRoomItem
import chat.spokemint.android.core.model.MatchFoundEvent
import chat.spokemint.android.core.model.PlanItem
import chat.spokemint.android.core.model.PresenceStats
import chat.spokemint.android.core.model.SpokemintJsonParser
import chat.spokemint.android.core.model.SupportTicketItem
import chat.spokemint.android.data.remote.FriendsDashboardData
import chat.spokemint.android.data.rtc.WebRtcCallManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class ChatPhase { IDLE, SEARCHING, MATCHED, ENDED }

data class MainUiState(
    val initializing: Boolean = true,
    val initError: String? = null,
    val darkMode: Boolean = true,
    val languageCode: String = "en",
    val onboardingSeen: Boolean = false,
    val serverUrl: String = ServerConfig.DEFAULT_EMULATOR_BASE_URL,
    val showAgeGate: Boolean = false,
    val ageGateSubmitting: Boolean = false,
    val ageGateError: String? = null,
    val bootstrap: BootstrapData = BootstrapData(),
    val actor: ActorSnapshot = ActorSnapshot(),
    val presence: PresenceStats = PresenceStats(),
    val wsConnectionState: String = "disconnected",
    val activeMode: String = "video",
    val discoveryMode: String = "random",
    val selectedInterests: Set<String> = emptySet(),
    val preferredGender: String = "anyone",
    val preferredCountry: String = "any",
    val preferredLanguage: String = "any",
    val autoNext: Boolean = true,
    val safeBlur: Boolean = true,
    val translateEnabled: Boolean = false,
    val translateTargetLang: String = "en",
    val chatPhase: ChatPhase = ChatPhase.IDLE,
    val currentMatch: MatchFoundEvent? = null,
    val messages: List<ChatMessageItem> = emptyList(),
    val icebreakers: List<String> = emptyList(),
    val peerTyping: Boolean = false,
    val peerReconnecting: Boolean = false,
    val mediaError: String? = null,
    val feedbackSessionId: String? = null,
    val rooms: List<CommunityRoomItem> = emptyList(),
    val activeRoomSlug: String? = null,
    val roomMessages: List<ChatMessageItem> = emptyList(),
    val plans: List<PlanItem> = emptyList(),
    val friendsDashboard: FriendsDashboardData? = null,
    val blockedUsers: List<BlockedUserItem> = emptyList(),
    val supportTickets: List<SupportTicketItem> = emptyList(),
    val serverStatusSummary: String? = null,
    val bannerMessage: String? = null
)

class SpokemintViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as SpokemintApp
    private val store = app.sessionStore
    val apiClient = app.apiClient
    val wsManager = app.webSocketManager

    val rtcManager = WebRtcCallManager(application.applicationContext) { signal ->
        wsManager.sendJson(signal)
    }

    private val _ui = MutableStateFlow(
        MainUiState(
            darkMode = store.darkMode,
            languageCode = store.languageCode,
            onboardingSeen = store.onboardingSeen,
            serverUrl = store.baseUrl,
            activeMode = store.preferredMode,
            discoveryMode = store.discoveryMode,
            autoNext = store.autoMatchNext,
            safeBlur = store.safeVideoBlur,
            translateTargetLang = store.languageCode
        )
    )
    val ui: StateFlow<MainUiState> = _ui.asStateFlow()

    private var statsJob: Job? = null
    private var roomSocket: WebSocket? = null
    private var pendingAutoStartAfterAgeGate = false

    init {
        observeWebSocketEvents()
        bootstrapApp()
    }

    private fun observeWebSocketEvents() {
        viewModelScope.launch {
            wsManager.connectionState.collect { st ->
                _ui.update { it.copy(wsConnectionState = st) }
            }
        }
        viewModelScope.launch {
            wsManager.events.collect { event ->
                handleChatWsEvent(event)
            }
        }
    }

    fun bootstrapApp() {
        viewModelScope.launch {
            _ui.update { it.copy(initializing = true, initError = null) }
            runCatching {
                val boot = apiClient.fetchBootstrap(_ui.value.languageCode)
                val actor = apiClient.ensureSessionAndFetchActor()
                boot to actor
            }.onSuccess { (boot, actor) ->
                _ui.update {
                    it.copy(
                        initializing = false,
                        bootstrap = boot,
                        actor = actor,
                        presence = boot.presence,
                        selectedInterests = actor.profile.interests.toSet(),
                        showAgeGate = !actor.ageEligible && it.onboardingSeen
                    )
                }
                connectChatWebSocket()
            }.onFailure { err ->
                _ui.update {
                    it.copy(
                        initializing = false,
                        initError = err.message ?: "Unable to connect to ${_ui.value.serverUrl}"
                    )
                }
            }
        }
    }

    private fun connectChatWebSocket() {
        viewModelScope.launch {
            runCatching {
                wsManager.connectChat()
            }.onFailure { err ->
                _ui.update { it.copy(bannerMessage = err.message ?: "WebSocket connection failed") }
            }
        }
    }

    private fun handleChatWsEvent(event: JSONObject) {
        when (event.optString("type")) {
            "presence.stats" -> {
                _ui.update {
                    it.copy(
                        presence = PresenceStats(
                            onlineTotal = event.optInt("online_total", it.presence.onlineTotal),
                            textActive = event.optInt("text_active", 0),
                            voiceActive = event.optInt("voice_active", 0),
                            videoActive = event.optInt("video_active", 0)
                        )
                    )
                }
            }

            "queue.joined" -> {
                _ui.update {
                    it.copy(
                        chatPhase = ChatPhase.SEARCHING,
                        currentMatch = null,
                        messages = emptyList(),
                        peerTyping = false,
                        peerReconnecting = false
                    )
                }
            }

            "queue.left" -> {
                if (_ui.value.chatPhase == ChatPhase.SEARCHING) {
                    _ui.update { it.copy(chatPhase = ChatPhase.IDLE) }
                }
            }

            "match.found" -> {
                val match = SpokemintJsonParser.parseMatchFound(event)
                _ui.update {
                    it.copy(
                        chatPhase = ChatPhase.MATCHED,
                        activeMode = match.mode,
                        currentMatch = match,
                        messages = listOf(
                            ChatMessageItem(
                                id = UUID.randomUUID().toString(),
                                sender = "system",
                                body = "Connected with ${match.peer.alias} (${match.peer.country}). Ephemeral mode active."
                            )
                        ),
                        icebreakers = match.icebreakers,
                        peerTyping = false,
                        peerReconnecting = false,
                        mediaError = null
                    )
                }
                if (match.mode != "text") {
                    startMediaCallForMatch(match)
                } else {
                    rtcManager.cleanupSessionOnly()
                }
            }

            "chat.message" -> {
                val msgId = event.optString("message_id", UUID.randomUUID().toString())
                val body = event.optString("body", "")
                val sentAt = event.optLong("sent_at", System.currentTimeMillis())
                if (body.isNotBlank()) {
                    val item = ChatMessageItem(id = msgId, sender = "peer", body = body, sentAtMs = sentAt)
                    _ui.update {
                        it.copy(
                            messages = it.messages + item,
                            peerTyping = false
                        )
                    }
                    if (_ui.value.translateEnabled) {
                        translateChatItem(msgId, body, _ui.value.translateTargetLang)
                    }
                }
            }

            "chat.delivered" -> {
                val clientId = event.optString("client_msg_id", "")
                val msgId = event.optString("message_id", "")
                _ui.update { state ->
                    state.copy(
                        messages = state.messages.map { m ->
                            if (m.id == clientId || m.id == msgId) m.copy(id = msgId.ifBlank { m.id }, delivered = true) else m
                        }
                    )
                }
            }

            "chat.typing" -> {
                _ui.update { it.copy(peerTyping = event.optBoolean("is_typing", false)) }
            }

            "chat.reaction" -> {
                val targetId = event.optString("target_msg_id", "")
                val emoji = event.optString("emoji", "")
                if (targetId.isNotBlank() && emoji.isNotBlank()) {
                    _ui.update { state ->
                        state.copy(
                            messages = state.messages.map { m ->
                                if (m.id == targetId && emoji !in m.reactions) m.copy(reactions = m.reactions + emoji) else m
                            }
                        )
                    }
                }
            }

            "chat.moderation_warning" -> {
                val msg = event.optString("message", "Moderation warning")
                _ui.update {
                    it.copy(
                        messages = it.messages + ChatMessageItem(
                            id = UUID.randomUUID().toString(),
                            sender = "system",
                            body = "Safety notice: $msg"
                        )
                    )
                }
            }

            "rtc.offer", "rtc.answer", "rtc.ice_candidate", "rtc.reconnect" -> {
                rtcManager.handleSignal(event)
            }

            "session.peer_reconnecting" -> {
                _ui.update { it.copy(peerReconnecting = true) }
            }

            "session.resumed" -> {
                _ui.update { it.copy(peerReconnecting = false) }
            }

            "session.peer_left" -> {
                val endedSid = _ui.value.currentMatch?.sessionId
                val reason = event.optString("reason", "ended")
                statsJob?.cancel()
                rtcManager.cleanupSessionOnly()
                val autoNext = _ui.value.autoNext && reason != "moderation"
                _ui.update {
                    it.copy(
                        chatPhase = if (autoNext) ChatPhase.SEARCHING else ChatPhase.ENDED,
                        currentMatch = null,
                        peerTyping = false,
                        peerReconnecting = false,
                        feedbackSessionId = if (!autoNext) endedSid else null,
                        messages = it.messages + ChatMessageItem(
                            id = UUID.randomUUID().toString(),
                            sender = "system",
                            body = if (autoNext) "Partner disconnected — searching next user..." else "Partner left the session."
                        )
                    )
                }
                if (autoNext) {
                    joinMatchmakingQueue()
                }
            }

            "session.ended" -> {
                val endedSid = event.optString("session_id").takeIf { it.isNotBlank() } ?: _ui.value.currentMatch?.sessionId
                statsJob?.cancel()
                rtcManager.cleanupSessionOnly()
                val reason = event.optString("reason", "user_leave")
                if (reason != "next_skip" && !_ui.value.autoNext) {
                    _ui.update {
                        it.copy(
                            chatPhase = ChatPhase.ENDED,
                            currentMatch = null,
                            peerTyping = false,
                            feedbackSessionId = endedSid
                        )
                    }
                }
            }

            "error" -> {
                val errMsg = event.optString("message", "Server rejected request")
                _ui.update { state ->
                    state.copy(
                        bannerMessage = errMsg,
                        chatPhase = if (state.chatPhase == ChatPhase.SEARCHING) ChatPhase.IDLE else state.chatPhase
                    )
                }
            }
        }
    }

    private fun startMediaCallForMatch(match: MatchFoundEvent) {
        val result = rtcManager.startCall(match.mode, match.rtc.role, match.rtc.iceServers)
        if (result.isFailure) {
            _ui.update { it.copy(mediaError = result.exceptionOrNull()?.message ?: "Media initialization failed") }
            return
        }
        statsJob?.cancel()
        statsJob = viewModelScope.launch {
            while (isActive && _ui.value.chatPhase == ChatPhase.MATCHED) {
                delay(15_000)
                rtcManager.sampleStats { rtt, loss ->
                    val statusLabel = when {
                        loss > 5.0 || (rtt ?: 0) > 380 -> "weak"
                        (rtt ?: 0) > 150 -> "good"
                        else -> "excellent"
                    }
                    viewModelScope.launch {
                        apiClient.postCallQualityMetric(match.sessionId, rtt, loss, statusLabel)
                    }
                }
            }
        }
    }

    fun completeOnboarding() {
        store.onboardingSeen = true
        _ui.update {
            it.copy(
                onboardingSeen = true,
                showAgeGate = !it.actor.ageEligible
            )
        }
    }

    fun setMode(mode: String) {
        val clean = mode.lowercase()
        store.preferredMode = clean
        _ui.update { it.copy(activeMode = clean, mediaError = null) }
    }

    fun setDiscoveryMode(discovery: String) {
        store.discoveryMode = discovery
        _ui.update { it.copy(discoveryMode = discovery) }
    }

    fun toggleInterest(code: String) {
        _ui.update { state ->
            val updated = if (code in state.selectedInterests) {
                state.selectedInterests - code
            } else if (state.selectedInterests.size < 6) {
                state.selectedInterests + code
            } else {
                state.selectedInterests
            }
            state.copy(selectedInterests = updated)
        }
    }

    fun setPreferredGender(g: String) {
        if (g != "anyone" && !_ui.value.actor.entitlement.canFilterGender) {
            _ui.update { it.copy(bannerMessage = "Gender filters require Spokemint Premium.") }
            return
        }
        _ui.update { it.copy(preferredGender = g) }
    }

    fun setPreferredCountry(c: String) {
        if (c != "any" && !_ui.value.actor.entitlement.canFilterCountry) {
            _ui.update { it.copy(bannerMessage = "Country filters require Spokemint Premium.") }
            return
        }
        _ui.update { it.copy(preferredCountry = c) }
    }

    fun setPreferredLanguage(lang: String) {
        _ui.update { it.copy(preferredLanguage = lang) }
    }

    fun setDarkMode(enabled: Boolean) {
        store.darkMode = enabled
        _ui.update { it.copy(darkMode = enabled) }
    }

    fun setLanguage(langCode: String) {
        val clean = langCode.lowercase()
        store.languageCode = clean
        _ui.update { it.copy(languageCode = clean, translateTargetLang = clean) }
        viewModelScope.launch {
            runCatching { apiClient.fetchBootstrap(clean) }.onSuccess { boot ->
                _ui.update { it.copy(bootstrap = boot) }
            }
        }
    }

    fun toggleAutoNext() {
        val next = !_ui.value.autoNext
        store.autoMatchNext = next
        _ui.update { it.copy(autoNext = next) }
    }

    fun toggleSafeBlur() {
        val next = !_ui.value.safeBlur
        store.safeVideoBlur = next
        _ui.update { it.copy(safeBlur = next) }
    }

    fun toggleTranslate() {
        val next = !_ui.value.translateEnabled
        _ui.update { it.copy(translateEnabled = next) }
        if (next) {
            val targetLang = _ui.value.translateTargetLang
            _ui.value.messages
                .filter { it.sender == "peer" && it.translatedText.isNullOrBlank() }
                .takeLast(8)
                .forEach { m -> translateChatItem(m.id, m.body, targetLang) }
        }
    }

    fun setTranslateTargetLang(code: String) {
        _ui.update { it.copy(translateTargetLang = code) }
    }

    fun submitAgeConsent(birthYear: Int, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _ui.update { it.copy(ageGateSubmitting = true, ageGateError = null) }
            runCatching { apiClient.submitAgeConsent(birthYear) }
                .onSuccess { updatedActor ->
                    _ui.update {
                        it.copy(
                            actor = updatedActor,
                            ageGateSubmitting = false,
                            showAgeGate = false
                        )
                    }
                    onSuccess()
                    if (pendingAutoStartAfterAgeGate) {
                        pendingAutoStartAfterAgeGate = false
                        startMatchmaking()
                    }
                }
                .onFailure { err ->
                    _ui.update {
                        it.copy(
                            ageGateSubmitting = false,
                            ageGateError = err.message ?: "Age verification failed"
                        )
                    }
                }
        }
    }

    fun dismissAgeGate() {
        pendingAutoStartAfterAgeGate = false
        _ui.update { it.copy(showAgeGate = false) }
    }

    fun startMatchmaking(): Boolean {
        val s = _ui.value
        if (s.actor.isBanned) {
            _ui.update { it.copy(bannerMessage = "Account is currently restricted from matchmaking.") }
            return false
        }
        if (!s.actor.ageEligible) {
            pendingAutoStartAfterAgeGate = true
            _ui.update { it.copy(showAgeGate = true) }
            return false
        }
        viewModelScope.launch {
            _ui.update {
                it.copy(
                    chatPhase = ChatPhase.SEARCHING,
                    currentMatch = null,
                    messages = emptyList(),
                    mediaError = null,
                    feedbackSessionId = null
                )
            }
            val connected = wsManager.ensureConnected()
            if (!connected) {
                _ui.update {
                    it.copy(
                        chatPhase = ChatPhase.IDLE,
                        bannerMessage = "Could not connect to server WebSocket. Check Backend Server URL."
                    )
                }
                return@launch
            }
            joinMatchmakingQueue()
        }
        return true
    }

    private fun joinMatchmakingQueue() {
        val s = _ui.value
        _ui.update {
            it.copy(
                chatPhase = ChatPhase.SEARCHING,
                currentMatch = null,
                messages = emptyList(),
                mediaError = null,
                feedbackSessionId = null
            )
        }
        wsManager.joinQueue(
            mode = s.activeMode,
            discoveryMode = s.discoveryMode,
            preferredLanguage = s.preferredLanguage,
            preferredCountry = s.preferredCountry,
            preferredRegion = "any",
            preferredGender = s.preferredGender,
            interests = s.selectedInterests.toList()
        )
    }

    fun cancelSearching() {
        wsManager.leaveQueue()
        rtcManager.cleanupSessionOnly()
        _ui.update { it.copy(chatPhase = ChatPhase.IDLE) }
    }

    fun nextPartner() {
        val s = _ui.value
        statsJob?.cancel()
        rtcManager.cleanupSessionOnly()
        _ui.update {
            it.copy(
                chatPhase = ChatPhase.SEARCHING,
                currentMatch = null,
                messages = emptyList(),
                peerTyping = false
            )
        }
        wsManager.nextPartner(
            mode = s.activeMode,
            discoveryMode = s.discoveryMode,
            preferredLanguage = s.preferredLanguage,
            preferredCountry = s.preferredCountry,
            preferredRegion = "any",
            preferredGender = s.preferredGender,
            interests = s.selectedInterests.toList()
        )
    }

    fun endConversation() {
        val s = _ui.value
        val endedSid = s.currentMatch?.sessionId
        statsJob?.cancel()
        rtcManager.cleanupSessionOnly()
        wsManager.endChat(
            autoRequeue = s.autoNext,
            mode = s.activeMode,
            discoveryMode = s.discoveryMode,
            preferredLanguage = s.preferredLanguage,
            preferredCountry = s.preferredCountry,
            preferredRegion = "any",
            preferredGender = s.preferredGender,
            interests = s.selectedInterests.toList()
        )
        _ui.update {
            it.copy(
                chatPhase = if (s.autoNext) ChatPhase.SEARCHING else ChatPhase.ENDED,
                currentMatch = null,
                peerTyping = false,
                feedbackSessionId = if (!s.autoNext) endedSid else null
            )
        }
    }

    fun sendChatMessage(text: String) {
        val trimmed = text.trim()
        if (trimmed.isBlank()) return
        val clientId = UUID.randomUUID().toString()
        val msg = ChatMessageItem(id = clientId, sender = "me", body = trimmed)
        _ui.update { it.copy(messages = it.messages + msg) }
        wsManager.sendTextMessage(trimmed, clientId)
    }

    fun sendTyping(typing: Boolean) {
        wsManager.sendTyping(typing)
    }

    fun sendReaction(msgId: String, emoji: String) {
        wsManager.sendReaction(msgId, emoji)
        _ui.update { state ->
            state.copy(
                messages = state.messages.map { m ->
                    if (m.id == msgId && emoji !in m.reactions) m.copy(reactions = m.reactions + emoji) else m
                }
            )
        }
    }

    fun translateChatItem(msgId: String, body: String, targetLang: String) {
        viewModelScope.launch {
            runCatching { apiClient.translateMessage(body, targetLang) }.onSuccess { res ->
                if (res.available && res.translatedText.isNotBlank()) {
                    _ui.update { state ->
                        state.copy(
                            messages = state.messages.map { m ->
                                if (m.id == msgId) {
                                    m.copy(
                                        translatedText = res.translatedText,
                                        detectedSourceLang = res.detectedSourceLang
                                    )
                                } else {
                                    m
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    fun refreshIcebreakers() {
        val match = _ui.value.currentMatch
        viewModelScope.launch {
            runCatching {
                apiClient.fetchIcebreakers(
                    category = "opening",
                    interests = match?.peer?.sharedInterests ?: _ui.value.selectedInterests.toList(),
                    refresh = true
                )
            }.onSuccess { list ->
                _ui.update { it.copy(icebreakers = list) }
            }
        }
    }

    fun submitReport(category: String, explanation: String) {
        val sid = _ui.value.currentMatch?.sessionId ?: return
        statsJob?.cancel()
        rtcManager.cleanupSessionOnly()
        viewModelScope.launch {
            runCatching { apiClient.reportPeer(sid, category, explanation) }
                .onSuccess {
                    _ui.update {
                        it.copy(
                            chatPhase = ChatPhase.ENDED,
                            currentMatch = null,
                            bannerMessage = "Report submitted. Partner blocked & session ended."
                        )
                    }
                }
                .onFailure { err ->
                    _ui.update { it.copy(bannerMessage = err.message ?: "Report failed") }
                }
        }
    }

    fun blockCurrentPeer() {
        val sid = _ui.value.currentMatch?.sessionId ?: return
        statsJob?.cancel()
        rtcManager.cleanupSessionOnly()
        viewModelScope.launch {
            runCatching { apiClient.blockPeer(sid) }
                .onSuccess {
                    _ui.update {
                        it.copy(
                            chatPhase = ChatPhase.ENDED,
                            currentMatch = null,
                            bannerMessage = "User blocked permanently from matching with you."
                        )
                    }
                }
                .onFailure { err ->
                    _ui.update { it.copy(bannerMessage = err.message ?: "Block failed") }
                }
        }
    }

    fun submitFeedback(conn: Int, rel: Int, safety: Int, comment: String) {
        val sid = _ui.value.feedbackSessionId ?: return
        _ui.update { it.copy(feedbackSessionId = null) }
        viewModelScope.launch {
            runCatching { apiClient.submitFeedback(sid, conn, rel, safety, comment) }
                .onSuccess { _ui.update { it.copy(bannerMessage = "Thank you for rating your experience!") } }
        }
    }

    fun dismissFeedback() {
        _ui.update { it.copy(feedbackSessionId = null) }
    }

    fun loadRooms() {
        viewModelScope.launch {
            runCatching { apiClient.fetchRooms() }.onSuccess { rooms ->
                _ui.update { it.copy(rooms = rooms) }
            }
        }
    }

    fun joinRoom(slug: String) {
        leaveRoom()
        viewModelScope.launch {
            _ui.update { it.copy(activeRoomSlug = slug, roomMessages = emptyList()) }
            runCatching {
                val ticket = apiClient.requestWebSocketTicket()
                val wsUrl = ServerConfig.buildRoomWebSocketUrl(store.baseUrl, slug, ticket)
                val req = Request.Builder().url(wsUrl).build()
                roomSocket = apiClient.okHttpClient.newWebSocket(
                    req,
                    object : WebSocketListener() {
                        override fun onOpen(webSocket: WebSocket, response: Response) {
                            _ui.update { s ->
                                s.copy(
                                    roomMessages = s.roomMessages + ChatMessageItem(
                                        id = UUID.randomUUID().toString(),
                                        sender = "system",
                                        body = "Connected to #$slug"
                                    )
                                )
                            }
                        }

                        override fun onMessage(webSocket: WebSocket, text: String) {
                            runCatching { JSONObject(text) }.onSuccess { payload ->
                                if (payload.optString("type") == "room.message") {
                                    val msg = ChatMessageItem(
                                        id = payload.optString("message_id", UUID.randomUUID().toString()),
                                        sender = payload.optString("sender_alias", "Member"),
                                        body = payload.optString("body", "")
                                    )
                                    if (msg.body.isNotBlank()) {
                                        _ui.update { s -> s.copy(roomMessages = s.roomMessages + msg) }
                                    }
                                }
                            }
                        }
                    }
                )
            }
        }
    }

    fun sendRoomMessage(body: String) {
        val clean = body.trim()
        if (clean.isBlank()) return
        roomSocket?.send(JSONObject().put("type", "room.message").put("body", clean).toString())
    }

    fun leaveRoom() {
        roomSocket?.close(1000, "Leaving room")
        roomSocket = null
        _ui.update { it.copy(activeRoomSlug = null, roomMessages = emptyList()) }
    }

    fun loadFriends() {
        viewModelScope.launch {
            runCatching { apiClient.fetchFriendsDashboard() }.onSuccess { dash ->
                _ui.update { it.copy(friendsDashboard = dash) }
            }
        }
    }

    fun sendFriendRequestForSession(sessionId: String) {
        viewModelScope.launch {
            runCatching { apiClient.sendFriendRequest(sessionId) }
                .onSuccess {
                    _ui.update { it.copy(bannerMessage = "Friend request sent!") }
                    loadFriends()
                }
                .onFailure { err ->
                    _ui.update { it.copy(bannerMessage = err.message ?: "Unable to send friend request") }
                }
        }
    }

    fun respondFriendRequest(id: String, action: String) {
        viewModelScope.launch {
            runCatching { apiClient.respondFriendRequest(id, action) }.onSuccess {
                loadFriends()
            }
        }
    }

    fun loadPlans() {
        viewModelScope.launch {
            runCatching { apiClient.fetchPlans() }.onSuccess { plans ->
                _ui.update { it.copy(plans = plans) }
            }
        }
    }

    fun createPlanOrder(planCode: String) {
        viewModelScope.launch {
            runCatching { apiClient.createRazorpayOrder(planCode) }
                .onSuccess { order ->
                    val orderId = order.optString("order_id", "")
                    _ui.update { it.copy(bannerMessage = "Razorpay order created ($orderId). Complete payment via server checkout.") }
                }
                .onFailure { err ->
                    _ui.update { it.copy(bannerMessage = err.message ?: "Payment order failed") }
                }
        }
    }

    fun restorePurchases() {
        viewModelScope.launch {
            runCatching { apiClient.restorePurchases() }
                .onSuccess { _ui.update { it.copy(bannerMessage = "Subscription status checked with server.") }; bootstrapApp() }
                .onFailure { err -> _ui.update { it.copy(bannerMessage = err.message ?: "Restore failed") } }
        }
    }

    fun loginWithEmail(email: String, password: String) {
        viewModelScope.launch {
            runCatching { apiClient.login(email, password) }
                .onSuccess { actor ->
                    _ui.update { it.copy(actor = actor, bannerMessage = "Signed in as ${actor.profile.displayName}") }
                    connectChatWebSocket()
                    loadFriends()
                }
                .onFailure { err -> _ui.update { it.copy(bannerMessage = err.message ?: "Sign in failed") } }
        }
    }

    fun registerWithEmail(email: String, password: String, handle: String) {
        viewModelScope.launch {
            runCatching { apiClient.register(email, password, handle) }
                .onSuccess { actor ->
                    _ui.update { it.copy(actor = actor, bannerMessage = "Account created for ${actor.profile.displayName}") }
                    connectChatWebSocket()
                    loadFriends()
                }
                .onFailure { err -> _ui.update { it.copy(bannerMessage = err.message ?: "Registration failed") } }
        }
    }

    fun logoutAndResetGuest() {
        viewModelScope.launch {
            apiClient.logout()
            bootstrapApp()
        }
    }

    fun saveProfile(displayName: String, bio: String, countryVisibility: String) {
        viewModelScope.launch {
            runCatching {
                apiClient.updateProfile(
                    displayName = displayName,
                    bio = bio,
                    declaredGender = _ui.value.actor.profile.declaredGender,
                    interests = _ui.value.selectedInterests.toList(),
                    countryVisibility = countryVisibility
                )
            }.onSuccess { actor ->
                _ui.update { it.copy(actor = actor, bannerMessage = "Profile updated.") }
            }.onFailure { err ->
                _ui.update { it.copy(bannerMessage = err.message ?: "Update failed") }
            }
        }
    }

    fun loadBlockedAndTickets() {
        viewModelScope.launch {
            runCatching { apiClient.fetchBlockedUsers() }.onSuccess { blocks ->
                _ui.update { it.copy(blockedUsers = blocks) }
            }
            runCatching { apiClient.fetchSupportTickets() }.onSuccess { tickets ->
                _ui.update { it.copy(supportTickets = tickets) }
            }
            runCatching { apiClient.fetchSystemStatus() }.onSuccess { statusJson ->
                val overall = statusJson.optString("overall_status", "operational")
                _ui.update { it.copy(serverStatusSummary = "System status: $overall") }
            }
        }
    }

    fun unblockUser(blockId: String) {
        viewModelScope.launch {
            runCatching { apiClient.unblockUser(blockId) }.onSuccess {
                loadBlockedAndTickets()
                _ui.update { it.copy(bannerMessage = "User unblocked.") }
            }
        }
    }

    fun submitSupportTicket(subject: String, message: String) {
        viewModelScope.launch {
            runCatching { apiClient.submitSupportTicket("general", subject, message) }
                .onSuccess {
                    _ui.update { it.copy(bannerMessage = "Support ticket submitted.") }
                    loadBlockedAndTickets()
                }
                .onFailure { err ->
                    _ui.update { it.copy(bannerMessage = err.message ?: "Unable to submit ticket") }
                }
        }
    }

    fun deleteAccount() {
        viewModelScope.launch {
            runCatching { apiClient.deleteRegisteredAccount() }
                .onSuccess { msg ->
                    _ui.update { it.copy(bannerMessage = msg) }
                    bootstrapApp()
                }
                .onFailure { err ->
                    _ui.update { it.copy(bannerMessage = err.message ?: "Account deletion failed") }
                }
        }
    }

    fun updateServerUrl(newUrl: String) {
        val clean = ServerConfig.normalizeBaseUrl(newUrl)
        store.baseUrl = clean
        _ui.update { it.copy(serverUrl = clean, bannerMessage = "Server URL saved: $clean") }
        bootstrapApp()
    }

    fun showBanner(msg: String) {
        _ui.update { it.copy(bannerMessage = msg) }
    }

    fun clearBanner() {
        _ui.update { it.copy(bannerMessage = null) }
    }

    override fun onCleared() {
        super.onCleared()
        statsJob?.cancel()
        roomSocket?.close(1000, "ViewModel cleared")
        rtcManager.releaseAll()
        wsManager.disconnect()
    }
}
