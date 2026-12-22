package chat.spokemint.android.data.remote

import chat.spokemint.android.core.config.ServerConfig
import chat.spokemint.android.core.model.ActorSnapshot
import chat.spokemint.android.core.model.BlockedUserItem
import chat.spokemint.android.core.model.BootstrapData
import chat.spokemint.android.core.model.CommunityRoomItem
import chat.spokemint.android.core.model.FriendSummary
import chat.spokemint.android.core.model.IncomingFriendRequest
import chat.spokemint.android.core.model.PlanItem
import chat.spokemint.android.core.model.RecentConnectionItem
import chat.spokemint.android.core.model.SpokemintJsonParser
import chat.spokemint.android.core.model.SupportTicketItem
import chat.spokemint.android.core.storage.SessionStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

class ApiException(val statusCode: Int, override val message: String) : Exception(message)

data class TranslationApiResult(
    val available: Boolean,
    val translatedText: String,
    val detectedSourceLang: String,
    val provider: String
)

data class FriendsDashboardData(
    val requiresAccountForFriends: Boolean,
    val friends: List<FriendSummary>,
    val incomingRequests: List<IncomingFriendRequest>,
    val recentConnections: List<RecentConnectionItem>
)

class SpokemintApiClient(private val store: SessionStore) {
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    private fun buildRequest(path: String, method: String, body: JSONObject? = null): Request {
        val url = "${ServerConfig.apiBaseUrl(store.baseUrl)}$path"
        val builder = Request.Builder()
            .url(url)
            .header("Accept", "application/json")

        store.accessToken?.let {
            builder.header("Authorization", "Bearer $it")
        } ?: store.anonymousToken?.let {
            builder.header("X-Anonymous-Token", it)
        }

        val reqBody = body?.toString()?.toRequestBody(jsonMedia)
        return when (method.uppercase()) {
            "GET" -> builder.get().build()
            "POST" -> builder.post(reqBody ?: "{}".toRequestBody(jsonMedia)).build()
            "PATCH" -> builder.patch(reqBody ?: "{}".toRequestBody(jsonMedia)).build()
            "DELETE" -> builder.delete(reqBody).build()
            else -> builder.method(method, reqBody).build()
        }
    }

    private suspend fun tryRefreshToken(): Boolean = withContext(Dispatchers.IO) {
        val refresh = store.refreshToken ?: return@withContext false
        val body = JSONObject().put("refresh", refresh).toString().toRequestBody(jsonMedia)
        val req = Request.Builder()
            .url("${ServerConfig.apiBaseUrl(store.baseUrl)}/auth/refresh/")
            .post(body)
            .build()
        try {
            okHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext false
                val obj = JSONObject(resp.body?.string().orEmpty())
                val newAccess = obj.optString("access", "")
                val newRefresh = obj.optString("refresh", refresh)
                if (newAccess.isNotBlank()) {
                    store.saveJwtTokens(newAccess, newRefresh)
                    true
                } else {
                    false
                }
            }
        } catch (_: Exception) {
            false
        }
    }

    suspend fun requestJson(
        path: String,
        method: String = "GET",
        body: JSONObject? = null,
        requiresAuthRetry: Boolean = true
    ): JSONObject = withContext(Dispatchers.IO) {
        var response = okHttpClient.newCall(buildRequest(path, method, body)).execute()
        if (response.code == 401 && requiresAuthRetry) {
            response.close()
            if (tryRefreshToken()) {
                response = okHttpClient.newCall(buildRequest(path, method, body)).execute()
            } else if (store.accessToken == null) {
                ensureAnonymousSessionInternal()
                response = okHttpClient.newCall(buildRequest(path, method, body)).execute()
            }
        }
        response.use { resp ->
            val raw = resp.body?.string().orEmpty()
            val parsed = runCatching { JSONObject(raw) }.getOrElse { JSONObject() }
            if (!resp.isSuccessful) {
                val detail = extractErrorMessage(parsed, resp.code)
                throw ApiException(resp.code, detail)
            }
            parsed
        }
    }

    private fun extractErrorMessage(obj: JSONObject, statusCode: Int): String {
        val direct = obj.optString("detail", "").takeIf { it.isNotBlank() }
        if (direct != null) return direct
        val keys = obj.keys()
        if (keys.hasNext()) {
            val k = keys.next()
            val v = obj.opt(k)
            if (v is JSONArray && v.length() > 0) return v.optString(0)
            if (v is String && v.isNotBlank()) return v
        }
        return "Request failed (HTTP $statusCode)"
    }

    private fun ensureAnonymousSessionInternal(): ActorSnapshot {
        val body = JSONObject()
            .put("country_code", "US")
            .put("language_code", store.languageCode)
            .put("device_fingerprint", "android-native")
        val req = Request.Builder()
            .url("${ServerConfig.apiBaseUrl(store.baseUrl)}/auth/anonymous/")
            .post(body.toString().toRequestBody(jsonMedia))
            .build()
        okHttpClient.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            val obj = runCatching { JSONObject(raw) }.getOrElse { JSONObject() }
            if (!resp.isSuccessful) {
                throw ApiException(resp.code, extractErrorMessage(obj, resp.code))
            }
            val token = obj.optString("anonymous_token", "")
            if (token.isNotBlank()) store.anonymousToken = token
            return SpokemintJsonParser.parseActor(obj.optJSONObject("actor") ?: JSONObject())
        }
    }

    suspend fun ensureSessionAndFetchActor(): ActorSnapshot {
        if (store.accessToken == null && store.anonymousToken == null) {
            return withContext(Dispatchers.IO) { ensureAnonymousSessionInternal() }
        }
        return try {
            SpokemintJsonParser.parseActor(requestJson("/auth/me/", "GET"))
        } catch (ex: ApiException) {
            if (ex.statusCode == 401) {
                store.clearAllAuth()
                withContext(Dispatchers.IO) { ensureAnonymousSessionInternal() }
            } else {
                throw ex
            }
        }
    }

    suspend fun fetchBootstrap(lang: String): BootstrapData =
        SpokemintJsonParser.parseBootstrap(requestJson("/core/bootstrap/?lang=$lang", "GET", requiresAuthRetry = false))

    suspend fun checkServerHealth(): JSONObject =
        requestJson("/core/health/", "GET", requiresAuthRetry = false)

    suspend fun fetchSystemStatus(): JSONObject =
        requestJson("/core/status/", "GET", requiresAuthRetry = false)

    suspend fun submitAgeConsent(birthYear: Int): ActorSnapshot {
        val body = JSONObject()
            .put("birth_year", birthYear)
            .put("accepted_terms", true)
            .put("accepted_privacy", true)
            .put("dpdp_consent", true)
        val res = requestJson("/auth/age-consent/", "POST", body)
        return SpokemintJsonParser.parseActor(res.optJSONObject("actor") ?: JSONObject())
    }

    suspend fun register(email: String, password: String, handle: String): ActorSnapshot {
        val body = JSONObject()
            .put("email", email)
            .put("password", password)
            .put("display_handle", handle)
            .put("language_code", store.languageCode)
        val res = requestJson("/auth/register/", "POST", body, requiresAuthRetry = false)
        val tokens = res.optJSONObject("tokens") ?: JSONObject()
        store.saveJwtTokens(tokens.optString("access"), tokens.optString("refresh"))
        return SpokemintJsonParser.parseActor(res.optJSONObject("actor") ?: JSONObject())
    }

    suspend fun login(email: String, password: String): ActorSnapshot {
        val body = JSONObject()
            .put("email", email)
            .put("password", password)
        val res = requestJson("/auth/login/", "POST", body, requiresAuthRetry = false)
        val tokens = res.optJSONObject("tokens") ?: JSONObject()
        store.saveJwtTokens(tokens.optString("access"), tokens.optString("refresh"))
        return SpokemintJsonParser.parseActor(res.optJSONObject("actor") ?: JSONObject())
    }

    suspend fun logout() {
        runCatching {
            val body = JSONObject()
            store.refreshToken?.let { body.put("refresh", it) }
            requestJson("/auth/logout/", "POST", body, requiresAuthRetry = false)
        }
        store.clearAllAuth()
    }

    suspend fun deleteRegisteredAccount(): String {
        val res = requestJson("/auth/me/delete/", "DELETE", requiresAuthRetry = false)
        store.clearAllAuth()
        return res.optString("message", "Account deleted.")
    }

    suspend fun updateProfile(
        displayName: String,
        bio: String,
        declaredGender: String,
        interests: List<String>,
        countryVisibility: String
    ): ActorSnapshot {
        val body = JSONObject()
            .put("display_name", displayName)
            .put("bio", bio)
            .put("declared_gender", declaredGender)
            .put("interests", JSONArray(interests))
            .put("country_visibility", countryVisibility)
            .put("language_code", store.languageCode)
        return SpokemintJsonParser.parseActor(requestJson("/auth/me/", "PATCH", body))
    }

    suspend fun updatePreferences(fields: Map<String, Any>): ActorSnapshot {
        val body = JSONObject()
        fields.forEach { (k, v) ->
            when (v) {
                is List<*> -> body.put(k, JSONArray(v))
                else -> body.put(k, v)
            }
        }
        return SpokemintJsonParser.parseActor(requestJson("/auth/preferences/", "PATCH", body))
    }

    suspend fun requestWebSocketTicket(): String {
        val res = requestJson("/auth/ws-ticket/", "POST", JSONObject())
        return res.optString("ticket").ifBlank { throw IOException("Missing WebSocket ticket") }
    }

    suspend fun translateMessage(bodyText: String, targetLang: String): TranslationApiResult {
        val payload = JSONObject()
            .put("body", bodyText)
            .put("target_lang", targetLang)
            .put("source_lang", "auto")
        val res = requestJson("/chat/translate/", "POST", payload)
        return TranslationApiResult(
            available = res.optBoolean("available", false),
            translatedText = res.optString("translated_text", bodyText),
            detectedSourceLang = res.optString("detected_language", res.optString("detected_source_lang", "en")),
            provider = res.optString("provider", "none")
        )
    }

    suspend fun fetchIcebreakers(category: String, interests: List<String>, refresh: Boolean = false): List<String> {
        val interestParam = interests.joinToString(",")
        val q = "/chat/icebreakers/?category=$category&lang=${store.languageCode}&interests=$interestParam&refresh=$refresh"
        val res = requestJson(q, "GET")
        return SpokemintJsonParser.jsonArrayToStringList(res.optJSONArray("suggestions"))
    }

    suspend fun postCallQualityMetric(
        sessionId: String?,
        rttMs: Int?,
        packetLossPct: Double,
        statusLabel: String
    ) {
        runCatching {
            val body = JSONObject()
                .put("packet_loss_pct", packetLossPct)
                .put("connection_status", statusLabel)
                .put("video_quality_tier", "auto")
            if (!sessionId.isNullOrBlank()) body.put("session_id", sessionId)
            if (rttMs != null) body.put("rtt_ms", rttMs)
            requestJson("/chat/quality-metrics/", "POST", body)
        }
    }

    suspend fun submitFeedback(
        sessionId: String,
        connectionRating: Int,
        relevanceRating: Int,
        safetyRating: Int,
        comment: String
    ) {
        val body = JSONObject()
            .put("session_id", sessionId)
            .put("connection_rating", connectionRating)
            .put("relevance_rating", relevanceRating)
            .put("ease_rating", 5)
            .put("safety_rating", safetyRating)
            .put("comment", comment)
        requestJson("/chat/feedback/", "POST", body)
    }

    suspend fun reportPeer(sessionId: String, category: String, explanation: String): JSONObject {
        val body = JSONObject()
            .put("session_id", sessionId)
            .put("category", category)
            .put("explanation", explanation)
        return requestJson("/moderation/report/", "POST", body)
    }

    suspend fun blockPeer(sessionId: String, reason: String = "user_blocked"): JSONObject {
        val body = JSONObject()
            .put("session_id", sessionId)
            .put("reason", reason)
        return requestJson("/moderation/block/", "POST", body)
    }

    suspend fun fetchBlockedUsers(): List<BlockedUserItem> {
        val res = requestJson("/moderation/blocks/", "GET")
        val arr = res.optJSONArray("blocks") ?: JSONArray()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                add(
                    BlockedUserItem(
                        id = o.optString("id", ""),
                        reason = o.optString("reason", "Blocked peer"),
                        createdAt = o.optString("created_at", "")
                    )
                )
            }
        }
    }

    suspend fun unblockUser(blockId: String) {
        requestJson("/moderation/blocks/$blockId/", "DELETE")
    }

    suspend fun fetchPlans(): List<PlanItem> {
        val res = requestJson("/subscriptions/plans/", "GET", requiresAuthRetry = false)
        val arr = res.optJSONArray("plans") ?: JSONArray()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                add(
                    PlanItem(
                        code = o.optString("code", "free"),
                        name = o.optString("name", "Plan"),
                        durationDays = o.optInt("duration_days", 0),
                        displayPriceInr = o.optString("display_price_inr", "₹0"),
                        displayPriceUsd = o.optString("display_price_usd", "$0"),
                        badge = o.optString("badge", "").takeIf { it.isNotBlank() && it != "null" },
                        features = SpokemintJsonParser.jsonArrayToStringList(o.optJSONArray("features"))
                    )
                )
            }
        }
    }

    suspend fun createRazorpayOrder(planCode: String): JSONObject =
        requestJson(
            "/payments/razorpay/order/",
            "POST",
            JSONObject().put("plan_code", planCode).put("confirmed", true)
        )

    suspend fun restorePurchases(): JSONObject =
        requestJson("/payments/restore/", "POST", JSONObject())

    suspend fun fetchRooms(): List<CommunityRoomItem> {
        val res = requestJson("/community/rooms/", "GET")
        val arr = res.optJSONArray("rooms") ?: JSONArray()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                add(
                    CommunityRoomItem(
                        id = o.optString("id", ""),
                        slug = o.optString("slug", ""),
                        name = o.optString("name", "Room"),
                        category = o.optString("category", ""),
                        description = o.optString("description", ""),
                        languageCode = o.optString("language_code", "en"),
                        activeMembers = o.optInt("online_count", o.optInt("active_members", 0)),
                        maxCapacity = o.optInt("max_capacity", 25)
                    )
                )
            }
        }
    }

    suspend fun fetchFriendsDashboard(): FriendsDashboardData {
        val res = requestJson("/community/friends/", "GET")
        val friendsArr = res.optJSONArray("friends") ?: JSONArray()
        val reqArr = res.optJSONArray("incoming_requests") ?: JSONArray()
        val recentArr = res.optJSONArray("recent_connections") ?: JSONArray()

        val friends = buildList {
            for (i in 0 until friendsArr.length()) {
                val o = friendsArr.getJSONObject(i)
                add(
                    FriendSummary(
                        friendshipId = o.optString("friendship_id", ""),
                        peerAlias = o.optString("peer_alias", "Friend"),
                        isOnline = o.optBoolean("is_online", false),
                        connectedSince = o.optString("connected_since", "")
                    )
                )
            }
        }
        val incoming = buildList {
            for (i in 0 until reqArr.length()) {
                val o = reqArr.getJSONObject(i)
                add(
                    IncomingFriendRequest(
                        id = o.optString("id", ""),
                        fromAlias = o.optString("from_alias", "User"),
                        createdAt = o.optString("created_at", "")
                    )
                )
            }
        }
        val recent = buildList {
            for (i in 0 until recentArr.length()) {
                val o = recentArr.getJSONObject(i)
                add(
                    RecentConnectionItem(
                        sessionId = o.optString("session_id", ""),
                        peerAlias = o.optString("peer_alias", "Partner"),
                        mode = o.optString("mode", "text"),
                        canAddFriend = o.optBoolean("can_add_friend", false)
                    )
                )
            }
        }
        return FriendsDashboardData(
            requiresAccountForFriends = res.optBoolean("requires_account_for_friends", true),
            friends = friends,
            incomingRequests = incoming,
            recentConnections = recent
        )
    }

    suspend fun sendFriendRequest(sessionId: String): JSONObject =
        requestJson("/community/friends/request/", "POST", JSONObject().put("session_id", sessionId))

    suspend fun respondFriendRequest(requestId: String, action: String): JSONObject =
        requestJson(
            "/community/friends/requests/$requestId/respond/",
            "POST",
            JSONObject().put("action", action)
        )

    suspend fun fetchSupportTickets(): List<SupportTicketItem> {
        val res = requestJson("/core/support-tickets/", "GET")
        val arr = res.optJSONArray("tickets") ?: JSONArray()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                add(
                    SupportTicketItem(
                        id = o.optString("id", ""),
                        category = o.optString("category", "general"),
                        subject = o.optString("subject", ""),
                        status = o.optString("status", "open"),
                        createdAt = o.optString("created_at", "")
                    )
                )
            }
        }
    }

    suspend fun submitSupportTicket(category: String, subject: String, message: String): JSONObject =
        requestJson(
            "/core/support-tickets/",
            "POST",
            JSONObject().put("category", category).put("subject", subject).put("message", message)
        )
}
