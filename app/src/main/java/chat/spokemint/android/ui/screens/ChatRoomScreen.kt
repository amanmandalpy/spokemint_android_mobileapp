package chat.spokemint.android.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import chat.spokemint.android.core.i18n.AppCopy
import chat.spokemint.android.core.i18n.AppStrings
import chat.spokemint.android.core.model.ChatMessageItem
import chat.spokemint.android.ui.ChatPhase
import chat.spokemint.android.ui.MainUiState
import chat.spokemint.android.ui.SpokemintViewModel
import chat.spokemint.android.ui.components.ReportPartnerDialog
import chat.spokemint.android.ui.theme.CoralAlert
import chat.spokemint.android.ui.theme.ElectricBlue
import chat.spokemint.android.ui.theme.NavySurface
import chat.spokemint.android.ui.theme.SpokemintEmerald
import chat.spokemint.android.ui.theme.SpokemintViolet
import org.webrtc.RendererCommon
import org.webrtc.SurfaceViewRenderer

@Composable
fun ChatRoomScreen(
    copy: AppCopy,
    state: MainUiState,
    viewModel: SpokemintViewModel
) {
    val context = LocalContext.current
    val iceState by viewModel.rtcManager.iceState.collectAsState()
    val remoteVideoReady by viewModel.rtcManager.remoteVideoAvailable.collectAsState()
    val micMuted by viewModel.rtcManager.micMuted.collectAsState()
    val cameraOff by viewModel.rtcManager.cameraOff.collectAsState()
    val speakerOn by viewModel.rtcManager.speakerOn.collectAsState()

    var inputText by remember { mutableStateOf("") }
    var showReportDialog by remember { mutableStateOf(false) }
    var permissionError by remember { mutableStateOf<String?>(null) }
    var langMenuOpen by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()

    // Automatically scroll to latest incoming/outgoing message
    LaunchedEffect(state.messages.size, state.peerTyping) {
        if (state.messages.isNotEmpty()) {
            listState.animateScrollToItem(state.messages.size - 1)
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val needed = when (state.activeMode) {
            "video" -> listOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
            "voice" -> listOf(Manifest.permission.RECORD_AUDIO)
            else -> emptyList()
        }
        val missing = needed.filter { results[it] != true }
        if (missing.isEmpty()) {
            permissionError = null
            viewModel.startMatchmaking()
        } else {
            permissionError = if (state.activeMode == "video") {
                "Camera & Microphone permissions are required for Video calls. You can switch to Text mode anytime."
            } else {
                "Microphone permission is required for Voice calls."
            }
        }
    }

    fun launchWithPermissionCheck() {
        permissionError = null
        val required = when (state.activeMode) {
            "video" -> listOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
            "voice" -> listOf(Manifest.permission.RECORD_AUDIO)
            else -> emptyList()
        }
        val missing = required.filter {
            ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isEmpty()) {
            viewModel.startMatchmaking()
        } else {
            permissionLauncher.launch(missing.toTypedArray())
        }
    }

    val primaryIdleLabel = when (state.activeMode) {
        "text" -> copy.startText
        "voice" -> copy.startVoice
        else -> copy.startVideo
    }
    val endButtonLabel = when (state.activeMode) {
        "text" -> copy.endText
        "voice" -> copy.endVoice
        else -> copy.endVideo
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        // Control Toolbar: Mode chips + Auto-Next + Main CTA / Next / End
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf("text" to "Text", "voice" to "Voice", "video" to "Video").forEach { (mode, label) ->
                FilterChip(
                    selected = state.activeMode == mode,
                    enabled = state.chatPhase == ChatPhase.IDLE || state.chatPhase == ChatPhase.ENDED,
                    onClick = { viewModel.setMode(mode) },
                    label = { Text(label, fontSize = 12.sp) }
                )
            }

            FilterChip(
                selected = state.autoNext,
                onClick = { viewModel.toggleAutoNext() },
                label = {
                    Text(
                        if (state.autoNext) "Auto-Next: ON" else "Auto-Next: OFF",
                        fontSize = 11.sp
                    )
                }
            )

            Box {
                FilterChip(
                    selected = state.translateEnabled,
                    onClick = { viewModel.toggleTranslate() },
                    leadingIcon = { Icon(Icons.Default.Translate, contentDescription = null, modifier = Modifier.size(14.dp)) },
                    label = { Text(state.translateTargetLang.uppercase(), fontSize = 11.sp) }
                )
                DropdownMenu(expanded = langMenuOpen, onDismissRequest = { langMenuOpen = false }) {
                    AppStrings.supportedLanguages.forEach { (code, name) ->
                        DropdownMenuItem(
                            text = { Text("$name (${code.uppercase()})") },
                            onClick = {
                                viewModel.setTranslateTargetLang(code)
                                langMenuOpen = false
                            }
                        )
                    }
                }
            }
            if (state.translateEnabled) {
                Text(
                    "Lang ▾",
                    fontSize = 11.sp,
                    color = ElectricBlue,
                    modifier = Modifier
                        .clickable { langMenuOpen = true }
                        .padding(horizontal = 4.dp)
                )
            }
        }

        // Action Bar (Start / Cancel / Next / End Text|Voice|Video)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(
                            if (state.wsConnectionState == "connected") SpokemintEmerald else Color(0xFFF59E0B)
                        )
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = when {
                        state.chatPhase == ChatPhase.MATCHED && state.currentMatch != null ->
                            "${state.currentMatch.peer.alias} (${state.currentMatch.peer.country})"
                        state.chatPhase == ChatPhase.SEARCHING -> "Searching..."
                        else -> "${state.wsConnectionState} • ${state.presence.onlineTotal} online"
                    },
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                when (state.chatPhase) {
                    ChatPhase.IDLE, ChatPhase.ENDED -> {
                        Button(
                            onClick = { launchWithPermissionCheck() },
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Text(primaryIdleLabel, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    ChatPhase.SEARCHING -> {
                        OutlinedButton(
                            onClick = { viewModel.cancelSearching() },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text("Cancel", fontSize = 12.sp)
                        }
                    }

                    ChatPhase.MATCHED -> {
                        OutlinedButton(
                            onClick = { viewModel.nextPartner() },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Default.SkipNext, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(copy.nextUser, fontSize = 12.sp)
                        }
                        Button(
                            colors = ButtonDefaults.buttonColors(containerColor = CoralAlert),
                            onClick = { viewModel.endConversation() },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Default.CallEnd, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(endButtonLabel, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        val shownError = permissionError ?: state.mediaError
        if (!shownError.isNullOrBlank()) {
            Surface(
                color = CoralAlert.copy(alpha = 0.16f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
            ) {
                Text(
                    shownError,
                    color = CoralAlert,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }

        // Video or Voice Media Stage
        if (state.activeMode == "video" && state.chatPhase == ChatPhase.MATCHED) {
            VideoCallStage(
                viewModel = viewModel,
                iceState = iceState,
                remoteVideoReady = remoteVideoReady,
                safeBlur = state.safeBlur,
                micMuted = micMuted,
                cameraOff = cameraOff,
                peerReconnecting = state.peerReconnecting
            )
            Spacer(Modifier.height(6.dp))
        } else if (state.activeMode == "voice" && state.chatPhase == ChatPhase.MATCHED) {
            VoiceCallStage(
                peerAlias = state.currentMatch?.peer?.alias ?: "Partner",
                iceState = iceState,
                micMuted = micMuted,
                speakerOn = speakerOn,
                peerReconnecting = state.peerReconnecting,
                onToggleMic = { viewModel.rtcManager.toggleMic() },
                onToggleSpeaker = { viewModel.rtcManager.toggleSpeakerphone() }
            )
            Spacer(Modifier.height(6.dp))
        } else if (state.chatPhase == ChatPhase.SEARCHING) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier.padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                    Spacer(Modifier.width(12.dp))
                    Text(copy.searchingPeer, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                }
            }
        }

        // Partner Safety & Friend Action Strip when matched
        if (state.chatPhase == ChatPhase.MATCHED && state.currentMatch != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = { showReportDialog = true },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Default.Flag, contentDescription = null, tint = CoralAlert, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Report", fontSize = 11.sp, color = CoralAlert)
                    }
                    OutlinedButton(
                        onClick = { viewModel.blockCurrentPeer() },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Default.Block, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Block", fontSize = 11.sp)
                    }
                }
                if (state.currentMatch.peer.allowsFriendRequests && !state.actor.actorType.equals("anonymous")) {
                    OutlinedButton(
                        onClick = { viewModel.sendFriendRequestForSession(state.currentMatch.sessionId) },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add Friend", fontSize = 11.sp)
                    }
                }
            }
        }

        // AI Icebreakers bar
        if (state.chatPhase == ChatPhase.MATCHED && state.icebreakers.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Default.Lightbulb, contentDescription = null, tint = Color(0xFFFBBF24), modifier = Modifier.size(16.dp))
                state.icebreakers.take(3).forEach { prompt ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = SpokemintViolet.copy(alpha = 0.16f),
                        modifier = Modifier.clickable { inputText = prompt }
                    ) {
                        Text(
                            prompt,
                            fontSize = 11.sp,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
                IconButton(onClick = { viewModel.refreshIcebreakers() }, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Default.Refresh, contentDescription = "Refresh prompts", modifier = Modifier.size(15.dp))
                }
            }
        }

        // Text Messages List (Auto-scrolls on new messages)
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surface)
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (state.messages.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            if (state.chatPhase == ChatPhase.IDLE) {
                                "Select Text, Voice, or Video above and tap Start."
                            } else {
                                "Ephemeral session: messages are never saved on servers."
                            },
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            items(state.messages, key = { it.id }) { msg ->
                MessageBubble(
                    msg = msg,
                    onReact = { emoji -> viewModel.sendReaction(msg.id, emoji) },
                    onTranslate = {
                        viewModel.translateChatItem(msg.id, msg.body, state.translateTargetLang)
                    }
                )
            }
            if (state.peerTyping) {
                item {
                    Text(
                        "Partner is typing...",
                        fontSize = 11.sp,
                        color = ElectricBlue,
                        modifier = Modifier.padding(start = 6.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        // Composer Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = inputText,
                onValueChange = {
                    inputText = it
                    if (state.chatPhase == ChatPhase.MATCHED) {
                        viewModel.sendTyping(it.isNotBlank())
                    }
                },
                enabled = state.chatPhase == ChatPhase.MATCHED,
                placeholder = { Text(copy.typeMessageHint, fontSize = 13.sp) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.weight(1f)
            )
            Button(
                enabled = state.chatPhase == ChatPhase.MATCHED && inputText.isNotBlank(),
                shape = CircleShape,
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier.size(48.dp),
                onClick = {
                    viewModel.sendChatMessage(inputText)
                    inputText = ""
                    viewModel.sendTyping(false)
                }
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send", modifier = Modifier.size(20.dp))
            }
        }
    }

    if (showReportDialog) {
        ReportPartnerDialog(
            onSubmit = { cat, exp ->
                showReportDialog = false
                viewModel.submitReport(cat, exp)
            },
            onDismiss = { showReportDialog = false }
        )
    }
}

@Composable
private fun VideoCallStage(
    viewModel: SpokemintViewModel,
    iceState: String,
    remoteVideoReady: Boolean,
    safeBlur: Boolean,
    micMuted: Boolean,
    cameraOff: Boolean,
    peerReconnecting: Boolean
) {
    val context = LocalContext.current
    val remoteRenderer = remember {
        SurfaceViewRenderer(context).apply {
            init(viewModel.rtcManager.eglBase.eglBaseContext, null)
            setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FILL)
            setEnableHardwareScaler(true)
        }
    }
    val localRenderer = remember {
        SurfaceViewRenderer(context).apply {
            init(viewModel.rtcManager.eglBase.eglBaseContext, null)
            setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FILL)
            setMirror(true)
            setZOrderMediaOverlay(true)
            setEnableHardwareScaler(true)
        }
    }

    DisposableEffect(Unit) {
        viewModel.rtcManager.bindRenderers(localRenderer, remoteRenderer)
        onDispose {
            viewModel.rtcManager.bindRenderers(null, null)
            runCatching { localRenderer.release() }
            runCatching { remoteRenderer.release() }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(240.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(NavySurface)
    ) {
        AndroidView(
            factory = { remoteRenderer },
            modifier = Modifier
                .fillMaxSize()
                .then(if (safeBlur) Modifier.blur(20.dp) else Modifier)
        )

        if (!remoteVideoReady) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    if (peerReconnecting) "Reconnecting peer media..." else "Connecting WebRTC video ($iceState)...",
                    color = Color.White,
                    fontSize = 13.sp
                )
            }
        }

        // Floating Local Camera PiP
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(10.dp)
                .size(width = 86.dp, height = 114.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color.Black)
        ) {
            if (!cameraOff) {
                AndroidView(factory = { localRenderer }, modifier = Modifier.fillMaxSize())
            } else {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.VideocamOff, contentDescription = null, tint = Color.White)
                }
            }
        }

        // Top Left ICE badge
        Surface(
            color = Color.Black.copy(alpha = 0.55f),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp)
        ) {
            Text(
                "ICE: $iceState",
                color = if (iceState == "connected") SpokemintEmerald else Color.White,
                fontSize = 11.sp,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }

        // Bottom Controls Overlay
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Color.Black.copy(alpha = 0.48f))
                .padding(vertical = 4.dp, horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            IconButton(onClick = { viewModel.rtcManager.toggleMic() }) {
                Icon(
                    if (micMuted) Icons.Default.MicOff else Icons.Default.Mic,
                    contentDescription = "Mute",
                    tint = if (micMuted) CoralAlert else Color.White
                )
            }
            IconButton(onClick = { viewModel.rtcManager.toggleCamera() }) {
                Icon(
                    if (cameraOff) Icons.Default.VideocamOff else Icons.Default.Videocam,
                    contentDescription = "Camera",
                    tint = if (cameraOff) CoralAlert else Color.White
                )
            }
            IconButton(onClick = { viewModel.rtcManager.switchCamera() }) {
                Icon(Icons.Default.Cameraswitch, contentDescription = "Switch camera", tint = Color.White)
            }
            IconButton(onClick = { viewModel.toggleSafeBlur() }) {
                Icon(
                    if (safeBlur) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                    contentDescription = "Safe Blur",
                    tint = if (safeBlur) Color(0xFFFBBF24) else SpokemintEmerald
                )
            }
        }
    }
}

@Composable
private fun VoiceCallStage(
    peerAlias: String,
    iceState: String,
    micMuted: Boolean,
    speakerOn: Boolean,
    peerReconnecting: Boolean,
    onToggleMic: () -> Unit,
    onToggleSpeaker: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = NavySurface,
        border = BorderStroke(1.dp, SpokemintViolet.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .clip(CircleShape)
                    .background(ElectricBlue.copy(alpha = 0.25f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Mic, contentDescription = null, tint = SpokemintEmerald, modifier = Modifier.size(30.dp))
            }
            Spacer(Modifier.height(8.dp))
            Text(peerAlias, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Text(
                if (peerReconnecting) "Reconnecting voice..." else "HD Voice • ICE: $iceState",
                color = if (iceState == "connected") SpokemintEmerald else Color(0xFFCBD5E1),
                fontSize = 12.sp
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                OutlinedButton(onClick = onToggleMic) {
                    Icon(if (micMuted) Icons.Default.MicOff else Icons.Default.Mic, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (micMuted) "Unmute" else "Mute", fontSize = 12.sp)
                }
                OutlinedButton(onClick = onToggleSpeaker) {
                    Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (speakerOn) "Speaker" else "Earpiece", fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun MessageBubble(
    msg: ChatMessageItem,
    onReact: (String) -> Unit,
    onTranslate: () -> Unit
) {
    if (msg.sender == "system") {
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Text(
                msg.body,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 2.dp)
            )
        }
        return
    }
    val isMe = msg.sender == "me"
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isMe) Alignment.End else Alignment.Start
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = if (isMe) ElectricBlue else MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.clickable { if (!isMe) onTranslate() }
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                Text(
                    msg.body,
                    color = if (isMe) Color.White else MaterialTheme.colorScheme.onSurface,
                    fontSize = 14.sp
                )
                if (!msg.translatedText.isNullOrBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Translated (${msg.detectedSourceLang ?: "auto"}): ${msg.translatedText}",
                        color = if (isMe) Color(0xFFDBEAFE) else SpokemintEmerald,
                        fontSize = 12.sp
                    )
                }
                if (msg.reactions.isNotEmpty() || (isMe && msg.delivered)) {
                    Spacer(Modifier.height(3.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        msg.reactions.forEach { r -> Text(r, fontSize = 12.sp) }
                        if (isMe && msg.delivered) {
                            Icon(Icons.Default.DoneAll, contentDescription = "Delivered", tint = Color(0xFFD1FAE5), modifier = Modifier.size(13.dp))
                        }
                    }
                }
            }
        }
        if (!isMe) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 2.dp)) {
                listOf("👋", "😂", "👍").forEach { emoji ->
                    Text(
                        emoji,
                        fontSize = 12.sp,
                        modifier = Modifier.clickable { onReact(emoji) }
                    )
                }
            }
        }
    }
}
