package chat.spokemint.android.core.storage

import android.content.Context
import chat.spokemint.android.core.config.ServerConfig

class SessionStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(
        "spokemint_session_store",
        Context.MODE_PRIVATE
    )

    var baseUrl: String
        get() = ServerConfig.normalizeBaseUrl(prefs.getString(KEY_BASE_URL, null))
        set(value) = prefs.edit().putString(KEY_BASE_URL, ServerConfig.normalizeBaseUrl(value)).apply()

    var anonymousToken: String?
        get() = prefs.getString(KEY_ANON_TOKEN, null)?.takeIf { it.isNotBlank() }
        set(value) = prefs.edit().putString(KEY_ANON_TOKEN, value).apply()

    var accessToken: String?
        get() = prefs.getString(KEY_ACCESS_TOKEN, null)?.takeIf { it.isNotBlank() }
        set(value) = prefs.edit().putString(KEY_ACCESS_TOKEN, value).apply()

    var refreshToken: String?
        get() = prefs.getString(KEY_REFRESH_TOKEN, null)?.takeIf { it.isNotBlank() }
        set(value) = prefs.edit().putString(KEY_REFRESH_TOKEN, value).apply()

    var darkMode: Boolean
        get() = prefs.getBoolean(KEY_DARK_MODE, true)
        set(value) = prefs.edit().putBoolean(KEY_DARK_MODE, value).apply()

    var onboardingSeen: Boolean
        get() = prefs.getBoolean(KEY_ONBOARDING_SEEN, false)
        set(value) = prefs.edit().putBoolean(KEY_ONBOARDING_SEEN, value).apply()

    var languageCode: String
        get() = prefs.getString(KEY_LANGUAGE_CODE, "en") ?: "en"
        set(value) = prefs.edit().putString(KEY_LANGUAGE_CODE, value.lowercase()).apply()

    var autoMatchNext: Boolean
        get() = prefs.getBoolean(KEY_AUTO_NEXT, true)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_NEXT, value).apply()

    var safeVideoBlur: Boolean
        get() = prefs.getBoolean(KEY_SAFE_BLUR, true)
        set(value) = prefs.edit().putBoolean(KEY_SAFE_BLUR, value).apply()

    var preferredMode: String
        get() = prefs.getString(KEY_PREFERRED_MODE, "video") ?: "video"
        set(value) = prefs.edit().putString(KEY_PREFERRED_MODE, value.lowercase()).apply()

    var discoveryMode: String
        get() = prefs.getString(KEY_DISCOVERY_MODE, "random") ?: "random"
        set(value) = prefs.edit().putString(KEY_DISCOVERY_MODE, value.lowercase()).apply()

    fun saveJwtTokens(access: String, refresh: String) {
        prefs.edit()
            .putString(KEY_ACCESS_TOKEN, access)
            .putString(KEY_REFRESH_TOKEN, refresh)
            .apply()
    }

    fun clearJwtTokens() {
        prefs.edit()
            .remove(KEY_ACCESS_TOKEN)
            .remove(KEY_REFRESH_TOKEN)
            .apply()
    }

    fun clearAllAuth() {
        prefs.edit()
            .remove(KEY_ANON_TOKEN)
            .remove(KEY_ACCESS_TOKEN)
            .remove(KEY_REFRESH_TOKEN)
            .apply()
    }

    companion object {
        private const val KEY_BASE_URL = "server_base_url"
        private const val KEY_ANON_TOKEN = "anonymous_token"
        private const val KEY_ACCESS_TOKEN = "access_token"
        private const val KEY_REFRESH_TOKEN = "refresh_token"
        private const val KEY_DARK_MODE = "dark_mode"
        private const val KEY_ONBOARDING_SEEN = "onboarding_seen"
        private const val KEY_LANGUAGE_CODE = "language_code"
        private const val KEY_AUTO_NEXT = "auto_match_next"
        private const val KEY_SAFE_BLUR = "safe_video_blur"
        private const val KEY_PREFERRED_MODE = "preferred_mode"
        private const val KEY_DISCOVERY_MODE = "discovery_mode"
    }
}
