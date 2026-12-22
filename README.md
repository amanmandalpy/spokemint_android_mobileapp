# Spokemint — Native Kotlin + Jetpack Compose Android App

Open this folder directly in **Android Studio** (`File -> Open -> E:\ai_website\spokemint_android_mobileapp`).

## Architecture
- **UI:** Jetpack Compose Material 3 (`Deep Navy` + `Light` themes, 13 languages including Arabic RTL)
- **Networking:** OkHttp REST client (`X-Anonymous-Token` + Bearer JWT auto-refresh) & WebSocket client (`ws-ticket` handshake + `recovery=1`)
- **Real-Time Audio/Video:** `io.getstream:stream-webrtc-android` (`PeerConnectionFactory`, `Camera2Enumerator` front/back switching, adaptive ICE restart, explicit `RECORD_AUDIO` / `CAMERA` runtime permission gate)
- **Backend Sync:** Connects directly to `E:\ai_website\spokemint` Django Channels backend (`http://10.0.2.2:8080` default on Emulator, editable in **Settings -> Backend Server Connection** for LAN or HTTPS tunnel testing)

## CLI Verification Commands
```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
.\gradlew.bat testDebugUnitTest assembleDebug
```
