package chat.spokemint.android

import chat.spokemint.android.core.config.ServerConfig
import chat.spokemint.android.core.i18n.AppStrings
import chat.spokemint.android.core.model.SpokemintJsonParser
import chat.spokemint.android.data.realtime.ChatWebSocketManager
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpokemintUnitTest {

    @Test
    fun serverConfigNormalizesHttpAndHttpsToWebSockets() {
        assertEquals(
            "http://10.0.2.2:8080/api/v1",
            ServerConfig.apiBaseUrl("http://10.0.2.2:8080/api/v1/")
        )
        assertEquals(
            "ws://10.0.2.2:8080/ws/chat/?ticket=wst_abc&recovery=1",
            ServerConfig.buildChatWebSocketUrl("http://10.0.2.2:8080", "wst_abc")
        )
        assertEquals(
            "wss://spokemint.trycloudflare.com/ws/room/english-learning/?ticket=wst_99",
            ServerConfig.buildRoomWebSocketUrl(
                "https://spokemint.trycloudflare.com/",
                "english-learning",
                "wst_99"
            )
        )
    }

    @Test
    fun localizationSupportsRtlForArabicAndAllThirteenLanguages() {
        assertEquals(13, AppStrings.supportedLanguages.size)
        assertTrue(AppStrings.isRtl("ar"))
        assertFalse(AppStrings.isRtl("en"))
        assertEquals("Start Voice Call", AppStrings.forLanguage("en").startVoice)
        assertTrue(AppStrings.forLanguage("hi").heroTitle.contains("दुनिया"))
    }

    @Test
    fun parserExtractsMatchFoundPayloadAndIceServers() {
        val raw = JSONObject()
            .put("type", "match.found")
            .put("session_id", "sess-uuid-1")
            .put("mode", "voice")
            .put("discovery_mode", "interests")
            .put(
                "peer",
                JSONObject()
                    .put("alias", "Guest-7A1B")
                    .put("country", "IN")
                    .put("language", "hi")
                    .put("is_premium", false)
                    .put("allows_friend_requests", true)
                    .put("shared_interests", JSONArray(listOf("music", "travel")))
            )
            .put(
                "rtc",
                JSONObject()
                    .put("provider", "webrtc_p2p")
                    .put("room_id", "room-99")
                    .put("role", "caller")
                    .put(
                        "ice_servers",
                        JSONArray().put(
                            JSONObject()
                                .put("urls", "stun:stun.l.google.com:19302")
                        )
                    )
            )
            .put("icebreakers", JSONArray(listOf("Favorite city?")))

        val parsed = SpokemintJsonParser.parseMatchFound(raw)
        assertEquals("sess-uuid-1", parsed.sessionId)
        assertEquals("voice", parsed.mode)
        assertEquals("Guest-7A1B", parsed.peer.alias)
        assertEquals("IN", parsed.peer.country)
        assertEquals(listOf("music", "travel"), parsed.peer.sharedInterests)
        assertEquals("caller", parsed.rtc.role)
        assertEquals(1, parsed.rtc.iceServers.size)
        assertEquals("stun:stun.l.google.com:19302", parsed.rtc.iceServers[0].urls[0])
        assertEquals(listOf("Favorite city?"), parsed.icebreakers)
    }

    @Test
    fun queuePayloadMatchesBackendSchemaAndParsesActorProfileVisibility() {
        val queueJson = ChatWebSocketManager.buildQueuePayload(
            eventType = "queue.join",
            mode = "voice",
            discoveryMode = "shared_interests",
            preferredLanguage = "hi",
            preferredCountry = "IN",
            preferredRegion = "asia",
            preferredGender = "anyone",
            interests = listOf("music", "technology"),
            forceFresh = true
        )
        assertEquals("queue.join", queueJson.getString("type"))
        assertEquals("shared_interests", queueJson.getString("discovery_mode"))
        assertEquals("hi", queueJson.getString("language"))
        assertEquals("IN", queueJson.getString("country"))
        assertEquals("asia", queueJson.getString("region"))
        assertEquals("anyone", queueJson.getString("gender_filter"))
        assertTrue(queueJson.getBoolean("force_fresh"))

        val actorJson = JSONObject()
            .put("actor_type", "anonymous")
            .put("public_id", "gst_123")
            .put("age_eligible", true)
            .put("profile", JSONObject().put("country_visibility", "region_only"))
        val actor = SpokemintJsonParser.parseActor(actorJson)
        assertEquals("region_only", actor.profile.countryVisibility)
        assertTrue(actor.ageEligible)
    }
}
