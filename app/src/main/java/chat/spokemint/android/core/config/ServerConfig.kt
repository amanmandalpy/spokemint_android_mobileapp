package chat.spokemint.android.core.config

/**
 * Normalizes HTTP/HTTPS base URLs (emulator 10.0.2.2, local LAN IP, or Cloudflare HTTPS tunnel)
 * and derives the corresponding WebSocket URL without trailing slashes or duplicate /api/v1 prefixes.
 */
object ServerConfig {
    const val DEFAULT_EMULATOR_BASE_URL = "http://10.0.2.2:8080"

    fun normalizeBaseUrl(rawInput: String?): String {
        val raw = (rawInput ?: "").trim().ifEmpty { DEFAULT_EMULATOR_BASE_URL }
        var normalized = if (raw.startsWith("http://") || raw.startsWith("https://")) {
            raw
        } else {
            "https://$raw"
        }
        normalized = normalized.trimEnd('/')
        if (normalized.endsWith("/api/v1")) {
            normalized = normalized.removeSuffix("/api/v1").trimEnd('/')
        }
        return normalized
    }

    fun apiBaseUrl(baseUrl: String): String = "${normalizeBaseUrl(baseUrl)}/api/v1"

    fun wsBaseUrl(baseUrl: String): String {
        val clean = normalizeBaseUrl(baseUrl)
        return when {
            clean.startsWith("https://") -> "wss://${clean.removePrefix("https://")}/ws"
            clean.startsWith("http://") -> "ws://${clean.removePrefix("http://")}/ws"
            else -> "wss://$clean/ws"
        }
    }

    fun buildChatWebSocketUrl(baseUrl: String, ticket: String): String =
        "${wsBaseUrl(baseUrl)}/chat/?ticket=$ticket&recovery=1"

    fun buildRoomWebSocketUrl(baseUrl: String, slug: String, ticket: String): String =
        "${wsBaseUrl(baseUrl)}/room/$slug/?ticket=$ticket"
}
