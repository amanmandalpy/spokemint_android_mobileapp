package chat.spokemint.android

import android.app.Application
import chat.spokemint.android.core.storage.SessionStore
import chat.spokemint.android.data.realtime.ChatWebSocketManager
import chat.spokemint.android.data.remote.SpokemintApiClient

class SpokemintApp : Application() {
    lateinit var sessionStore: SessionStore
        private set
    lateinit var apiClient: SpokemintApiClient
        private set
    lateinit var webSocketManager: ChatWebSocketManager
        private set

    override fun onCreate() {
        super.onCreate()
        sessionStore = SessionStore(this)
        apiClient = SpokemintApiClient(sessionStore)
        webSocketManager = ChatWebSocketManager(apiClient, sessionStore)
    }
}
