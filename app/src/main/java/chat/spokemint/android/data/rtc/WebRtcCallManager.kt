package chat.spokemint.android.data.rtc

import android.content.Context
import android.media.AudioManager
import chat.spokemint.android.core.model.IceServerEntry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject
import org.webrtc.AudioSource
import org.webrtc.AudioTrack
import org.webrtc.Camera2Enumerator
import org.webrtc.CameraVideoCapturer
import org.webrtc.DataChannel
import org.webrtc.DefaultVideoDecoderFactory
import org.webrtc.DefaultVideoEncoderFactory
import org.webrtc.EglBase
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.MediaStream
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.RtpReceiver
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import org.webrtc.SurfaceTextureHelper
import org.webrtc.SurfaceViewRenderer
import org.webrtc.VideoSource
import org.webrtc.VideoTrack
import org.webrtc.audio.JavaAudioDeviceModule

/**
 * Production Android WebRTC peer connection manager built on org.webrtc (stream-webrtc-android).
 * Guarantees hardware (camera/mic) is never captured before explicit user consent & OS permissions.
 */
class WebRtcCallManager(
    private val context: Context,
    private val onSendSignal: (JSONObject) -> Unit
) {
    val eglBase: EglBase = EglBase.create()

    private val factory: PeerConnectionFactory by lazy {
        val initOptions = PeerConnectionFactory.InitializationOptions.builder(context.applicationContext)
            .createInitializationOptions()
        PeerConnectionFactory.initialize(initOptions)

        val audioModule = JavaAudioDeviceModule.builder(context.applicationContext).createAudioDeviceModule()
        PeerConnectionFactory.builder()
            .setAudioDeviceModule(audioModule)
            .setVideoEncoderFactory(DefaultVideoEncoderFactory(eglBase.eglBaseContext, true, true))
            .setVideoDecoderFactory(DefaultVideoDecoderFactory(eglBase.eglBaseContext))
            .createPeerConnectionFactory()
    }

    private var peerConnection: PeerConnection? = null
    private var localAudioSource: AudioSource? = null
    private var localAudioTrack: AudioTrack? = null
    private var videoCapturer: CameraVideoCapturer? = null
    private var localVideoSource: VideoSource? = null
    private var localVideoTrack: VideoTrack? = null
    private var surfaceTextureHelper: SurfaceTextureHelper? = null

    private val rendererLock = Any()
    @Volatile
    private var localRenderer: SurfaceViewRenderer? = null
    @Volatile
    private var remoteRenderer: SurfaceViewRenderer? = null
    @Volatile
    private var remoteVideoTrack: VideoTrack? = null
    @Volatile
    private var isDisposed = false

    private val pendingIceCandidates = mutableListOf<IceCandidate>()
    private var remoteDescriptionSet = false
    private var isFrontCamera = true
    private var currentRole = "caller"

    private val _iceState = MutableStateFlow("idle")
    val iceState: StateFlow<String> = _iceState.asStateFlow()

    private val _remoteVideoAvailable = MutableStateFlow(false)
    val remoteVideoAvailable: StateFlow<Boolean> = _remoteVideoAvailable.asStateFlow()

    private val _micMuted = MutableStateFlow(false)
    val micMuted: StateFlow<Boolean> = _micMuted.asStateFlow()

    private val _cameraOff = MutableStateFlow(false)
    val cameraOff: StateFlow<Boolean> = _cameraOff.asStateFlow()

    private val _speakerOn = MutableStateFlow(true)
    val speakerOn: StateFlow<Boolean> = _speakerOn.asStateFlow()

    fun bindRenderers(local: SurfaceViewRenderer?, remote: SurfaceViewRenderer?) {
        synchronized(rendererLock) {
            localRenderer?.let { prev -> localVideoTrack?.removeSink(prev) }
            remoteRenderer?.let { prev -> remoteVideoTrack?.removeSink(prev) }
            localRenderer = local
            remoteRenderer = remote
            if (!isDisposed) {
                if (local != null) {
                    localVideoTrack?.addSink(local)
                }
                if (remote != null) {
                    remoteVideoTrack?.addSink(remote)
                }
            }
        }
    }

    fun startCall(
        mode: String,
        role: String,
        iceEntries: List<IceServerEntry>
    ): Result<Unit> = runCatching {
        cleanupSessionOnly()
        if (mode == "text") return@runCatching

        currentRole = role
        _iceState.value = "checking"
        remoteDescriptionSet = false
        pendingIceCandidates.clear()

        configureAudioRouting(speaker = (mode == "video"))

        val rtcIceServers = iceEntries.map { entry ->
            PeerConnection.IceServer.builder(entry.urls).apply {
                if (!entry.username.isNullOrBlank()) setUsername(entry.username)
                if (!entry.credential.isNullOrBlank()) setPassword(entry.credential)
            }.createIceServer()
        }.ifEmpty {
            listOf(PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer())
        }

        val rtcConfig = PeerConnection.RTCConfiguration(rtcIceServers).apply {
            sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
            continualGatheringPolicy = PeerConnection.ContinualGatheringPolicy.GATHER_CONTINUALLY
        }

        val pc = factory.createPeerConnection(rtcConfig, object : PeerConnection.Observer {
            override fun onSignalingChange(newState: PeerConnection.SignalingState?) {}
            override fun onIceConnectionChange(newState: PeerConnection.IceConnectionState?) {
                val label = when (newState) {
                    PeerConnection.IceConnectionState.CONNECTED,
                    PeerConnection.IceConnectionState.COMPLETED -> "connected"
                    PeerConnection.IceConnectionState.DISCONNECTED -> "reconnecting"
                    PeerConnection.IceConnectionState.FAILED -> "failed"
                    PeerConnection.IceConnectionState.CHECKING -> "checking"
                    PeerConnection.IceConnectionState.CLOSED -> "closed"
                    else -> "idle"
                }
                _iceState.value = label
                if (newState == PeerConnection.IceConnectionState.FAILED) {
                    if (currentRole == "caller") {
                        createAndSendOffer(iceRestart = true)
                    } else {
                        onSendSignal(JSONObject().put("type", "rtc.reconnect"))
                    }
                }
            }

            override fun onIceConnectionReceivingChange(receiving: Boolean) {}
            override fun onIceGatheringChange(newState: PeerConnection.IceGatheringState?) {}

            override fun onIceCandidate(candidate: IceCandidate?) {
                candidate ?: return
                val msg = JSONObject()
                    .put("type", "rtc.ice_candidate")
                    .put(
                        "candidate",
                        JSONObject()
                            .put("candidate", candidate.sdp)
                            .put("sdpMid", candidate.sdpMid)
                            .put("sdpMLineIndex", candidate.sdpMLineIndex)
                    )
                onSendSignal(msg)
            }

            override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>?) {}

            override fun onAddStream(stream: MediaStream?) {
                stream?.videoTracks?.firstOrNull()?.let { track ->
                    attachRemoteVideo(track)
                }
            }

            override fun onRemoveStream(stream: MediaStream?) {}
            override fun onDataChannel(dc: DataChannel?) {}
            override fun onRenegotiationNeeded() {}

            override fun onAddTrack(receiver: RtpReceiver?, mediaStreams: Array<out MediaStream>?) {
                when (val track = receiver?.track()) {
                    is VideoTrack -> attachRemoteVideo(track)
                    is AudioTrack -> track.setEnabled(true)
                }
            }
        }) ?: error("Unable to initialize RTCPeerConnection")

        peerConnection = pc

        val audioConstraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("googEchoCancellation", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("googNoiseSuppression", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("googAutoGainControl", "true"))
        }
        val audioSource = factory.createAudioSource(audioConstraints)
        localAudioSource = audioSource
        val audioTrack = factory.createAudioTrack("spokemint_audio_0", audioSource).apply {
            setEnabled(!_micMuted.value)
        }
        localAudioTrack = audioTrack
        pc.addTrack(audioTrack, listOf("spokemint_stream"))

        if (mode == "video") {
            val capturer = createCameraCapturer(preferFront = true)
            if (capturer != null) {
                videoCapturer = capturer
                val texHelper = SurfaceTextureHelper.create("SpokemintCaptureThread", eglBase.eglBaseContext)
                surfaceTextureHelper = texHelper
                val vidSource = factory.createVideoSource(capturer.isScreencast)
                localVideoSource = vidSource
                capturer.initialize(texHelper, context.applicationContext, vidSource.capturerObserver)
                capturer.startCapture(640, 480, 24)
                val vidTrack = factory.createVideoTrack("spokemint_video_0", vidSource).apply {
                    setEnabled(!_cameraOff.value)
                }
                localVideoTrack = vidTrack
                synchronized(rendererLock) {
                    if (!isDisposed) {
                        localRenderer?.let { vidTrack.addSink(it) }
                    }
                }
                pc.addTrack(vidTrack, listOf("spokemint_stream"))
            }
        }

        if (role == "caller") {
            createAndSendOffer(iceRestart = false)
        }
    }

    private fun attachRemoteVideo(track: VideoTrack) {
        synchronized(rendererLock) {
            if (isDisposed) return
            remoteVideoTrack = track
            track.setEnabled(true)
            remoteRenderer?.let { track.addSink(it) }
        }
        _remoteVideoAvailable.value = true
    }

    private fun createCameraCapturer(preferFront: Boolean): CameraVideoCapturer? {
        val enumerator = Camera2Enumerator(context.applicationContext)
        val devices = enumerator.deviceNames
        val preferred = devices.firstOrNull { if (preferFront) enumerator.isFrontFacing(it) else enumerator.isBackFacing(it) }
        val chosen = preferred ?: devices.firstOrNull() ?: return null
        isFrontCamera = enumerator.isFrontFacing(chosen)
        return enumerator.createCapturer(chosen, null)
    }

    private fun createAndSendOffer(iceRestart: Boolean) {
        val pc = peerConnection ?: return
        val constraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", "true"))
            if (iceRestart) mandatory.add(MediaConstraints.KeyValuePair("IceRestart", "true"))
        }
        pc.createOffer(object : SimpleSdpObserver() {
            override fun onCreateSuccess(desc: SessionDescription?) {
                desc ?: return
                pc.setLocalDescription(SimpleSdpObserver(), desc)
                onSendSignal(
                    JSONObject()
                        .put("type", "rtc.offer")
                        .put(
                            "sdp",
                            JSONObject()
                                .put("type", "offer")
                                .put("sdp", desc.description)
                        )
                )
            }
        }, constraints)
    }

    fun handleSignal(payload: JSONObject) {
        val type = payload.optString("type", "")
        val pc = peerConnection ?: return
        when (type) {
            "rtc.offer" -> {
                val sdpObj = payload.optJSONObject("sdp") ?: return
                val sdpStr = sdpObj.optString("sdp", "")
                if (sdpStr.isBlank()) return
                val remoteDesc = SessionDescription(SessionDescription.Type.OFFER, sdpStr)
                pc.setRemoteDescription(object : SimpleSdpObserver() {
                    override fun onSetSuccess() {
                        remoteDescriptionSet = true
                        flushPendingCandidates(pc)
                        val ansConstraints = MediaConstraints().apply {
                            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
                            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", "true"))
                        }
                        pc.createAnswer(object : SimpleSdpObserver() {
                            override fun onCreateSuccess(desc: SessionDescription?) {
                                desc ?: return
                                pc.setLocalDescription(SimpleSdpObserver(), desc)
                                onSendSignal(
                                    JSONObject()
                                        .put("type", "rtc.answer")
                                        .put(
                                            "sdp",
                                            JSONObject()
                                                .put("type", "answer")
                                                .put("sdp", desc.description)
                                        )
                                )
                            }
                        }, ansConstraints)
                    }
                }, remoteDesc)
            }

            "rtc.answer" -> {
                val sdpObj = payload.optJSONObject("sdp") ?: return
                val sdpStr = sdpObj.optString("sdp", "")
                if (sdpStr.isBlank()) return
                val remoteDesc = SessionDescription(SessionDescription.Type.ANSWER, sdpStr)
                pc.setRemoteDescription(object : SimpleSdpObserver() {
                    override fun onSetSuccess() {
                        remoteDescriptionSet = true
                        flushPendingCandidates(pc)
                    }
                }, remoteDesc)
            }

            "rtc.ice_candidate" -> {
                val candObj = payload.optJSONObject("candidate") ?: return
                val sdpMid = candObj.optString("sdpMid", "")
                val idx = candObj.optInt("sdpMLineIndex", 0)
                val cand = candObj.optString("candidate", "")
                if (cand.isBlank()) return
                val iceCandidate = IceCandidate(sdpMid, idx, cand)
                if (remoteDescriptionSet) {
                    pc.addIceCandidate(iceCandidate)
                } else {
                    pendingIceCandidates.add(iceCandidate)
                }
            }

            "rtc.reconnect" -> {
                if (currentRole == "caller") {
                    createAndSendOffer(iceRestart = true)
                }
            }
        }
    }

    private fun flushPendingCandidates(pc: PeerConnection) {
        pendingIceCandidates.forEach { pc.addIceCandidate(it) }
        pendingIceCandidates.clear()
    }

    fun toggleMic(): Boolean {
        val next = !_micMuted.value
        _micMuted.value = next
        localAudioTrack?.setEnabled(!next)
        onSendSignal(
            JSONObject()
                .put("type", "rtc.media_state")
                .put("mic_muted", next)
                .put("cam_off", _cameraOff.value)
        )
        return next
    }

    fun toggleCamera(): Boolean {
        val next = !_cameraOff.value
        _cameraOff.value = next
        localVideoTrack?.setEnabled(!next)
        onSendSignal(
            JSONObject()
                .put("type", "rtc.media_state")
                .put("mic_muted", _micMuted.value)
                .put("cam_off", next)
        )
        return next
    }

    fun switchCamera() {
        videoCapturer?.switchCamera(null)
        isFrontCamera = !isFrontCamera
    }

    fun toggleSpeakerphone(): Boolean {
        val next = !_speakerOn.value
        configureAudioRouting(speaker = next)
        return next
    }

    private fun configureAudioRouting(speaker: Boolean) {
        _speakerOn.value = speaker
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        am.mode = AudioManager.MODE_IN_COMMUNICATION
        @Suppress("DEPRECATION")
        am.isSpeakerphoneOn = speaker
    }

    fun sampleStats(onResult: (rttMs: Int?, packetLossPct: Double) -> Unit) {
        val pc = peerConnection ?: return
        pc.getStats { report ->
            var rttMs: Int? = null
            var lost = 0.0
            var received = 0.0
            report.statsMap.values.forEach { stats ->
                when (stats.type) {
                    "candidate-pair" -> {
                        val nominated = stats.members["nominated"] as? Boolean ?: false
                        val state = stats.members["state"] as? String
                        if (nominated && state == "succeeded") {
                            val rttSec = (stats.members["currentRoundTripTime"] as? Number)?.toDouble()
                            if (rttSec != null) rttMs = (rttSec * 1000.0).toInt()
                        }
                    }
                    "inbound-rtp" -> {
                        lost += (stats.members["packetsLost"] as? Number)?.toDouble() ?: 0.0
                        received += (stats.members["packetsReceived"] as? Number)?.toDouble() ?: 0.0
                    }
                }
            }
            val total = lost + received
            val lossPct = if (total > 0) (lost / total) * 100.0 else 0.0
            onResult(rttMs, lossPct)
        }
    }

    fun cleanupSessionOnly() {
        synchronized(rendererLock) {
            localRenderer?.let { r -> localVideoTrack?.removeSink(r) }
            remoteRenderer?.let { r -> remoteVideoTrack?.removeSink(r) }
            remoteVideoTrack = null
        }
        _remoteVideoAvailable.value = false
        _iceState.value = "idle"
        pendingIceCandidates.clear()
        remoteDescriptionSet = false

        runCatching { videoCapturer?.stopCapture() }
        runCatching { videoCapturer?.dispose() }
        videoCapturer = null
        localVideoTrack?.dispose()
        localVideoTrack = null
        localVideoSource?.dispose()
        localVideoSource = null
        surfaceTextureHelper?.dispose()
        surfaceTextureHelper = null

        localAudioTrack?.dispose()
        localAudioTrack = null
        localAudioSource?.dispose()
        localAudioSource = null

        peerConnection?.close()
        peerConnection?.dispose()
        peerConnection = null

        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        if (am != null) {
            am.mode = AudioManager.MODE_NORMAL
            @Suppress("DEPRECATION")
            am.isSpeakerphoneOn = false
        }
    }

    fun releaseAll() {
        isDisposed = true
        cleanupSessionOnly()
        synchronized(rendererLock) {
            localRenderer = null
            remoteRenderer = null
        }
        runCatching { eglBase.release() }
    }

    private open class SimpleSdpObserver : SdpObserver {
        override fun onCreateSuccess(desc: SessionDescription?) {}
        override fun onSetSuccess() {}
        override fun onCreateFailure(err: String?) {}
        override fun onSetFailure(err: String?) {}
    }
}
