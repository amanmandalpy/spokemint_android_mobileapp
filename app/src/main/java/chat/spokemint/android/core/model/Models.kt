package chat.spokemint.android.core.model

import org.json.JSONArray
import org.json.JSONObject

data class PresenceStats(
    val onlineTotal: Int = 0,
    val textActive: Int = 0,
    val voiceActive: Int = 0,
    val videoActive: Int = 0
)

data class LanguageOption(
    val code: String,
    val name: String,
    val nativeName: String,
    val isRtl: Boolean
)

data class CountryOption(
    val code: String,
    val name: String,
    val region: String
)

data class OptionItem(
    val code: String,
    val label: String
)

data class BootstrapData(
    val brand: String = "Spokemint",
    val presence: PresenceStats = PresenceStats(),
    val languages: List<LanguageOption> = emptyList(),
    val countries: List<CountryOption> = emptyList(),
    val interests: List<OptionItem> = emptyList(),
    val regions: List<OptionItem> = emptyList(),
    val translationEnabled: Boolean = true,
    val razorpayEnabled: Boolean = false
)

data class UserProfileModel(
    val displayName: String = "Guest",
    val bio: String = "",
    val avatarKey: String = "mint",
    val declaredGender: String = "unspecified",
    val countryCode: String = "US",
    val languageCode: String = "en",
    val interests: List<String> = emptyList(),
    val countryVisibility: String = "public",
    val profileVisibility: String = "everyone"
)

data class UserPreferencesModel(
    val preferredMode: String = "video",
    val discoveryMode: String = "random",
    val preferredGender: String = "anyone",
    val preferredCountryCode: String = "any",
    val preferredRegion: String = "any",
    val preferredLanguageCode: String = "en",
    val safeVideoBlur: Boolean = true,
    val autoTranslate: Boolean = false,
    val allowFriendRequests: Boolean = true,
    val allowReconnection: Boolean = true
)

data class PremiumEntitlementModel(
    val canFilterGender: Boolean = false,
    val canFilterCountry: Boolean = false,
    val canFilterRegion: Boolean = false,
    val hasPriorityMatching: Boolean = false,
    val isAdFree: Boolean = false,
    val hasPremiumBadge: Boolean = false,
    val validUntil: String? = null
)

data class ActorSnapshot(
    val actorType: String = "anonymous",
    val publicId: String = "",
    val email: String? = null,
    val isVerified: Boolean = false,
    val ageEligible: Boolean = false,
    val isBanned: Boolean = false,
    val isPremium: Boolean = false,
    val notificationUnreadCount: Int = 0,
    val profile: UserProfileModel = UserProfileModel(),
    val preferences: UserPreferencesModel = UserPreferencesModel(),
    val entitlement: PremiumEntitlementModel = PremiumEntitlementModel()
)

data class IceServerEntry(
    val urls: List<String>,
    val username: String? = null,
    val credential: String? = null
)

data class PeerInfo(
    val alias: String = "Stranger",
    val avatarKey: String = "mint",
    val bio: String = "",
    val country: String = "US",
    val language: String = "en",
    val isPremium: Boolean = false,
    val verifiedContact: Boolean = false,
    val allowsFriendRequests: Boolean = false,
    val sharedInterests: List<String> = emptyList()
)

data class RtcSessionInfo(
    val provider: String = "webrtc_p2p",
    val roomId: String = "",
    val role: String = "caller",
    val iceServers: List<IceServerEntry> = emptyList()
)

data class MatchFoundEvent(
    val sessionId: String,
    val mode: String,
    val discoveryMode: String,
    val peer: PeerInfo,
    val rtc: RtcSessionInfo,
    val icebreakers: List<String>
)

data class ChatMessageItem(
    val id: String,
    val sender: String, // "me" | "peer" | "system"
    val body: String,
    val sentAtMs: Long = System.currentTimeMillis(),
    val delivered: Boolean = false,
    val translatedText: String? = null,
    val detectedSourceLang: String? = null,
    val reactions: List<String> = emptyList()
)

data class PlanItem(
    val code: String,
    val name: String,
    val durationDays: Int,
    val displayPriceInr: String,
    val displayPriceUsd: String,
    val badge: String?,
    val features: List<String>
)

data class CommunityRoomItem(
    val id: String,
    val slug: String,
    val name: String,
    val category: String,
    val description: String,
    val languageCode: String,
    val activeMembers: Int,
    val maxCapacity: Int
)

data class FriendSummary(
    val friendshipId: String,
    val peerAlias: String,
    val isOnline: Boolean,
    val connectedSince: String
)

data class IncomingFriendRequest(
    val id: String,
    val fromAlias: String,
    val createdAt: String
)

data class RecentConnectionItem(
    val sessionId: String,
    val peerAlias: String,
    val mode: String,
    val canAddFriend: Boolean
)

data class BlockedUserItem(
    val id: String,
    val reason: String,
    val createdAt: String
)

data class SupportTicketItem(
    val id: String,
    val category: String,
    val subject: String,
    val status: String,
    val createdAt: String
)

object SpokemintJsonParser {

    fun parseBootstrap(json: JSONObject): BootstrapData {
        val pJson = json.optJSONObject("presence") ?: JSONObject()
        val presence = PresenceStats(
            onlineTotal = pJson.optInt("online_total", 0),
            textActive = pJson.optInt("text_active", 0),
            voiceActive = pJson.optInt("voice_active", 0),
            videoActive = pJson.optInt("video_active", 0)
        )
        val langs = buildList {
            val arr = json.optJSONArray("languages") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                add(
                    LanguageOption(
                        code = o.optString("code", "en"),
                        name = o.optString("name", "English"),
                        nativeName = o.optString("native_name", "English"),
                        isRtl = o.optBoolean("is_rtl", false)
                    )
                )
            }
        }
        val countries = buildList {
            val arr = json.optJSONArray("countries") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                add(
                    CountryOption(
                        code = o.optString("code", "US"),
                        name = o.optString("name", "United States"),
                        region = o.optString("region", "")
                    )
                )
            }
        }
        val interests = parseOptionList(json.optJSONArray("interests"))
        val regions = parseOptionList(json.optJSONArray("regions"))
        val integrations = json.optJSONObject("integrations") ?: JSONObject()

        return BootstrapData(
            brand = json.optString("brand", "Spokemint"),
            presence = presence,
            languages = langs,
            countries = countries,
            interests = interests,
            regions = regions,
            translationEnabled = integrations.optBoolean("translation_enabled", true),
            razorpayEnabled = integrations.optBoolean("razorpay_enabled", false)
        )
    }

    private fun parseOptionList(arr: JSONArray?): List<OptionItem> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                add(OptionItem(o.optString("code", ""), o.optString("label", "")))
            }
        }
    }

    fun parseActor(json: JSONObject): ActorSnapshot {
        val profJson = json.optJSONObject("profile") ?: JSONObject()
        val prefsJson = json.optJSONObject("preferences") ?: JSONObject()
        val entJson = json.optJSONObject("entitlement") ?: JSONObject()

        return ActorSnapshot(
            actorType = json.optString("actor_type", "anonymous"),
            publicId = json.optString("public_id", ""),
            email = json.optString("email", "").takeIf { it.isNotBlank() && it != "null" },
            isVerified = json.optBoolean("is_verified", false),
            ageEligible = json.optBoolean("age_eligible", false),
            isBanned = json.optBoolean("is_banned", false),
            isPremium = json.optBoolean("is_premium", false),
            notificationUnreadCount = json.optInt("notification_unread_count", 0),
            profile = UserProfileModel(
                displayName = profJson.optString("display_name", "Guest"),
                bio = profJson.optString("bio", ""),
                avatarKey = profJson.optString("avatar_key", "mint"),
                declaredGender = profJson.optString("declared_gender", "unspecified"),
                countryCode = profJson.optString("country_code", "US"),
                languageCode = profJson.optString("language_code", "en"),
                interests = jsonArrayToStringList(profJson.optJSONArray("interests")),
                countryVisibility = profJson.optString("country_visibility", "public").ifBlank { "public" },
                profileVisibility = profJson.optString("profile_visibility", "everyone")
            ),
            preferences = UserPreferencesModel(
                preferredMode = prefsJson.optString("preferred_mode", "video"),
                discoveryMode = prefsJson.optString("discovery_mode", "random"),
                preferredGender = prefsJson.optString("preferred_gender", "anyone"),
                preferredCountryCode = prefsJson.optString("preferred_country_code", "any"),
                preferredRegion = prefsJson.optString("preferred_region", "any"),
                preferredLanguageCode = prefsJson.optString("preferred_language_code", "en"),
                safeVideoBlur = prefsJson.optBoolean("safe_video_blur", true),
                autoTranslate = prefsJson.optBoolean("auto_translate", false),
                allowFriendRequests = prefsJson.optBoolean("allow_friend_requests", true),
                allowReconnection = prefsJson.optBoolean("allow_reconnection", true)
            ),
            entitlement = PremiumEntitlementModel(
                canFilterGender = entJson.optBoolean("can_filter_gender", false),
                canFilterCountry = entJson.optBoolean("can_filter_country", false),
                canFilterRegion = entJson.optBoolean("can_filter_region", false),
                hasPriorityMatching = entJson.optBoolean("has_priority_matching", false),
                isAdFree = entJson.optBoolean("is_ad_free", false),
                hasPremiumBadge = entJson.optBoolean("has_premium_badge", false),
                validUntil = entJson.optString("valid_until", "").takeIf { it.isNotBlank() && it != "null" }
            )
        )
    }

    fun parseMatchFound(json: JSONObject): MatchFoundEvent {
        val peerJson = json.optJSONObject("peer") ?: JSONObject()
        val rtcJson = json.optJSONObject("rtc") ?: JSONObject()

        val iceServers = buildList {
            val iceArr = rtcJson.optJSONArray("ice_servers") ?: JSONArray()
            for (i in 0 until iceArr.length()) {
                val item = iceArr.optJSONObject(i) ?: continue
                val urlsRaw: Any? = item.opt("urls")
                val urlList = when (urlsRaw) {
                    is JSONArray -> jsonArrayToStringList(urlsRaw)
                    is String -> urlsRaw.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                    null -> emptyList()
                    else -> emptyList()
                }
                if (urlList.isNotEmpty()) {
                    add(
                        IceServerEntry(
                            urls = urlList,
                            username = item.optString("username", "").takeIf { it.isNotBlank() },
                            credential = item.optString("credential", "").takeIf { it.isNotBlank() }
                        )
                    )
                }
            }
        }

        return MatchFoundEvent(
            sessionId = json.optString("session_id", ""),
            mode = json.optString("mode", "video").lowercase(),
            discoveryMode = json.optString("discovery_mode", "random"),
            peer = PeerInfo(
                alias = peerJson.optString("alias", "Stranger"),
                avatarKey = peerJson.optString("avatar_key", "mint"),
                bio = peerJson.optString("bio", ""),
                country = peerJson.optString("country", "US"),
                language = peerJson.optString("language", "en"),
                isPremium = peerJson.optBoolean("is_premium", false),
                verifiedContact = peerJson.optBoolean("verified_contact", false),
                allowsFriendRequests = peerJson.optBoolean("allows_friend_requests", false),
                sharedInterests = jsonArrayToStringList(peerJson.optJSONArray("shared_interests"))
            ),
            rtc = RtcSessionInfo(
                provider = rtcJson.optString("provider", "webrtc_p2p"),
                roomId = rtcJson.optString("room_id", ""),
                role = rtcJson.optString("role", "caller"),
                iceServers = iceServers
            ),
            icebreakers = jsonArrayToStringList(json.optJSONArray("icebreakers"))
        )
    }

    fun jsonArrayToStringList(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val item = arr.optString(i, "")
                if (item.isNotBlank()) add(item)
            }
        }
    }
}
