package com.m57.hermescontrol.voice.live

import android.content.Context
import android.media.MediaRecorder
import com.m57.hermescontrol.data.local.DataScope
import com.m57.hermescontrol.data.model.VoiceLiveHistoryMessage
import com.m57.hermescontrol.data.model.VoiceLiveMode
import com.m57.hermescontrol.data.model.VoiceLiveReleaseResponse
import com.m57.hermescontrol.data.model.VoiceLiveSessionRequest
import com.m57.hermescontrol.data.model.VoiceLiveSessionResponse
import com.m57.hermescontrol.data.remote.NetworkResult
import com.m57.hermescontrol.data.repository.VoiceLiveRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import org.webrtc.AudioSource
import org.webrtc.AudioTrack
import org.webrtc.DataChannel
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.MediaStream
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.RtpReceiver
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import org.webrtc.audio.JavaAudioDeviceModule
import java.io.IOException
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/** Events raised by the underlying WebRTC peer connection and `oai-events` DataChannel. */
interface WebRtcPeerListener {
    fun onDataChannelOpen()

    fun onDataChannelMessage(raw: String)

    fun onDataChannelClosed()

    fun onPeerDisconnected()

    fun onRemoteSpeaking(speaking: Boolean) {}

    fun onRemoteAudioLevel(level: Float) {}
}

/**
 * Thin seam over `org.webrtc.PeerConnection` + `DataChannel` so GPT-Live handshake, wire codec,
 * and once-only `/release` semantics stay JVM unit-testable without loading native `libjingle`.
 */
interface WebRtcPeerBridge {
    val isDataChannelOpen: Boolean

    fun attach(listener: WebRtcPeerListener)

    /** Create SDP offer, set local description, wait up to [iceGatherTimeoutMs] for ICE, return raw SDP. */
    suspend fun createOfferAndSetLocal(iceGatherTimeoutMs: Long): String

    suspend fun setRemoteAnswer(sdp: String)

    fun sendDataChannel(message: String): Boolean

    fun setMicMuted(muted: Boolean)

    fun stopLocalMedia()

    fun close()
}

/**
 * GPT-Live WebRTC voice transport (`gpt-live`).
 *
 * Exchanges byte-exact CRLF SDP with `POST /api/audio/voice-live/session`, translates outbound and
 * inbound `oai-events` frames through [VoiceLiveWireCodec] (`live` and `frameless_bidi`), and
 * releases `release_id` at most once against the opening [DataScope] on both explicit `close()`
 * and unexpected peer disconnects.
 */
class GptLiveWebRtcTransport(
    private val scope: DataScope,
    private val createSession: suspend (DataScope, VoiceLiveSessionRequest) -> NetworkResult<VoiceLiveSessionResponse>,
    private val releaseSession: suspend (DataScope, String, String) -> NetworkResult<VoiceLiveReleaseResponse>,
    private val peerFactory: () -> WebRtcPeerBridge,
    private val handlers: VoiceLiveHandlers,
    private val coroutineScope: CoroutineScope,
    private val iceGatherTimeoutMs: Long = ICE_GATHER_TIMEOUT_MS,
    private val closeTimeoutMs: Long = CLOSE_TIMEOUT_MS,
    private val holdScheduler: HoldScheduler? = null,
    private val log: (String) -> Unit = VoiceLiveLog::info,
) : VoiceLiveTransport {
    constructor(
        context: Context,
        scope: DataScope,
        repository: VoiceLiveRepository,
        handlers: VoiceLiveHandlers,
        coroutineScope: CoroutineScope,
    ) : this(
        scope = scope,
        createSession = { reqScope, req ->
            repository.createSession(
                engine = VoiceLiveMode.GPT_LIVE,
                sdp = req.sdp,
                history = req.history.orEmpty(),
                model = req.model,
                voice = req.voice,
                scope = reqScope,
            )
        },
        releaseSession = { relScope, engine, releaseId ->
            repository.releaseSession(
                engine = VoiceLiveMode.fromWire(engine) ?: VoiceLiveMode.GPT_LIVE,
                releaseId = releaseId,
                scope = relScope,
            )
        },
        peerFactory = { AndroidWebRtcPeerBridge(context) },
        handlers = handlers,
        coroutineScope = coroutineScope,
    )

    private val json = Json { ignoreUnknownKeys = true }
    private val stateLock = Any()
    private val finalized = AtomicBoolean(false)
    private val hangingUp = AtomicBoolean(false)
    private val released = AtomicBoolean(false)
    private val eventCounter = AtomicInteger(0)

    @Volatile
    private var peer: WebRtcPeerBridge? = null

    @Volatile
    private var started: Boolean = false

    @Volatile
    private var wireProtocol: LiveWireProtocol = LiveWireProtocol.LIVE

    @Volatile
    private var greeting: String = ""

    @Volatile
    private var releaseId: String? = null

    @Volatile
    private var relaying: Boolean = false

    @Volatile
    override var sessionId: String? = null

    @Volatile
    override var activeDelegationId: String? = null

    private var heldNote: Pair<String?, String>? = null

    /** Spoken results, one reading at a time: an append made while the voice talks is never said. */
    private val commentary =
        LiveCommentaryQueue(
            scope = coroutineScope,
            send = { delegationId, content -> appendCommentary(delegationId, content) },
        )
    private var closeTimerJob: Job? = null
    private val transcript = ArrayList<LiveTranscriptFragment>()

    /**
     * Utterance tracking and the delegation hold (see [VoiceLiveDelegationHold]): GPT-Live opens its
     * hand-off on a pause and never sends the request text, so a delegation waits for the user's
     * transcript to settle before Hermes sees it.
     */
    private val hold =
        VoiceLiveDelegationHold(
            host =
                object : DelegationHoldHost {
                    override fun activeDelegationId(): String? = this@GptLiveWebRtcTransport.activeDelegationId

                    override fun asideExpired() {
                        log("aside expired: dropping the held note")
                        synchronized(stateLock) { heldNote = null }
                        commentary.clear()
                    }

                    override fun delegationRecovered(id: String) {
                        activeDelegationId = id
                        commentary.keepOnly(id)
                    }

                    override fun finalized(): Boolean = finalized.get() || hangingUp.get()

                    override fun contextWindow(): List<LiveTranscriptFragment> =
                        this@GptLiveWebRtcTransport.contextWindow()

                    override fun onDelegation(
                        id: String,
                        context: List<LiveTranscriptFragment>,
                        options: VoiceLiveDelegationOptions?,
                    ) {
                        activeDelegationId = id
                        coroutineScope.launch { handlers.onDelegation(id, context, options) }
                    }
                },
            scheduler = holdScheduler ?: CoroutineHoldScheduler(coroutineScope),
            log = log,
        )

    override val connected: Boolean
        get() = started && peer?.isDataChannelOpen == true

    override fun contextWindow(): List<LiveTranscriptFragment> {
        val snapshot = synchronized(stateLock) { transcript.toList() }
        return LiveVoicePromptBuilder.contextWindow(snapshot)
    }

    override suspend fun start(history: List<VoiceLiveHistoryMessage>) {
        check(peer == null) { "GPT-Live session already started" }
        val bridge = peerFactory()
        peer = bridge
        bridge.attach(
            object : WebRtcPeerListener {
                override fun onDataChannelOpen() {
                    // Wait for `session.started` to mark `started = true` and speak greeting.
                }

                override fun onDataChannelMessage(raw: String) {
                    handleServerEvent(raw)
                }

                override fun onDataChannelClosed() {
                    if (!finalized.get()) {
                        finish("connection_lost", null)
                    }
                }

                override fun onPeerDisconnected() {
                    if (!finalized.get()) {
                        finish("connection_lost", null)
                    }
                }

                override fun onRemoteSpeaking(speaking: Boolean) {
                    handlers.onSpeakingChange(speaking)
                }

                override fun onRemoteAudioLevel(level: Float) {
                    if (level > VOICE_AUDIBLE_LEVEL) commentary.voiceHeard()
                    handlers.onAssistantLevel(level)
                }
            },
        )

        try {
            // Preserve SDP offer byte-for-byte including trailing CRLF.
            val offerSdp = bridge.createOfferAndSetLocal(iceGatherTimeoutMs)
            if (finalized.get() || hangingUp.get()) {
                bridge.close()
                return
            }

            val result =
                createSession(
                    scope,
                    VoiceLiveSessionRequest(
                        engine = VoiceLiveMode.GPT_LIVE.wire,
                        sdp = offerSdp,
                        history = history.ifEmpty { null },
                    ),
                )
            val response =
                when (result) {
                    is NetworkResult.Success -> result.data
                    is NetworkResult.Failure -> throw IOException(result.error.message)
                }

            // Capture release_id immediately so even a hangup mid-connect releases billed capacity.
            releaseId = response.releaseId?.takeIf { it.isNotBlank() }

            if (finalized.get() || hangingUp.get()) {
                triggerReleaseOnce()
                bridge.close()
                return
            }

            val answerSdp = response.transport?.sdp
            if (!response.ok || answerSdp.isNullOrBlank()) {
                throw IOException("GPT-Live session creation failed")
            }

            sessionId = response.session?.id
            wireProtocol = VoiceLiveWireCodec.parseProtocol(response.protocol)
            greeting = response.greeting?.trim().orEmpty()
            log("session opened protocol=${wireProtocol.wire} resumed=${response.resumed} model=${response.model}")
            response.authFallback?.let { handlers.onAuthFallback(it) }

            bridge.setRemoteAnswer(answerSdp)
        } catch (e: Exception) {
            triggerReleaseOnce()
            bridge.close()
            if (peer === bridge) peer = null
            if (finalized.get()) return
            throw e
        }
    }

    override fun think(
        delegationId: String?,
        content: String,
    ) {
        val text = content.replace(Regex("\\s+"), " ").trim().take(VoiceLiveInstructions.APPEND_CHAR_LIMIT)
        if (text.isNotEmpty()) {
            synchronized(stateLock) { heldNote = delegationId to text }
        }
    }

    override fun speak(
        delegationId: String?,
        content: String,
    ) {
        relaying = true
        commentary.say(delegationId, content)
    }

    override fun progress(
        delegationId: String?,
        note: String?,
    ) {
        relaying = false
        val text =
            VoiceLiveInstructions
                .progressInstruction(note)
                .replace(Regex("\\s+"), " ")
                .trim()
                .take(VoiceLiveInstructions.APPEND_CHAR_LIMIT)
        appendThinking(delegationId, text)
    }

    override fun wrapUp(
        delegationId: String?,
        fullAnswer: String,
        remainingItems: Int,
    ) {
        speak(delegationId, VoiceLiveInstructions.wrapUpLine(remainingItems))
    }

    override fun instruct(content: String) {
        val text = content.trim().take(VoiceLiveInstructions.APPEND_CHAR_LIMIT)
        if (text.isNotEmpty()) {
            sendEvent(
                buildJsonObject {
                    put("type", "session.instructions.append")
                    put("event_id", nextEventId("instr"))
                    put("content", text)
                },
            )
        }
    }

    override fun userWordsSettled(): Boolean = hold.settled()

    override fun delegationFinished(delegationId: String) {
        // A newer hand-off may already be held under its own id: only the finished one is forgotten.
        if (activeDelegationId == delegationId) activeDelegationId = null
    }

    override fun dropQueuedSpeech() {
        synchronized(stateLock) { heldNote = null }
        commentary.clear()
        relaying = false
        hold.releaseAsides()
    }

    override fun setMuted(muted: Boolean) {
        peer?.setMicMuted(muted)
        sendEvent(
            buildJsonObject {
                put("type", if (muted) "session.input_audio.mute" else "session.input_audio.unmute")
                put("event_id", nextEventId(if (muted) "mute" else "unmute"))
            },
        )
    }

    override fun close() {
        if (finalized.get() || !hangingUp.compareAndSet(false, true)) return
        peer?.stopLocalMedia()
        triggerReleaseOnce()
        val sent =
            sendEvent(
                buildJsonObject {
                    put("type", "session.close")
                    put("event_id", nextEventId("close"))
                },
            )
        if (!sent) {
            finish("close_requested", null)
            return
        }
        closeTimerJob?.cancel()
        closeTimerJob =
            coroutineScope.launch {
                delay(closeTimeoutMs)
                finish("close_requested", null)
            }
    }

    private fun handleServerEvent(raw: String) {
        val rawObj = runCatching { json.parseToJsonElement(raw).jsonObject }.getOrNull() ?: return
        val event = VoiceLiveWireCodec.decodeServerEvent(rawObj)
        val type = event["type"]?.jsonPrimitive?.contentOrNull.orEmpty()
        // Event types only, never content: shows which dialect and events the vendor really sends.
        log("event raw=${rawObj["type"]?.jsonPrimitive?.contentOrNull} decoded=$type")

        if (hangingUp.get() && type != "session.closed") return

        when (type) {
            "session.started" -> {
                val id =
                    event["session"]
                        ?.jsonObject
                        ?.get("id")
                        ?.jsonPrimitive
                        ?.contentOrNull
                if (!started && greeting.isNotEmpty()) {
                    appendCommentary(null, greeting)
                }
                started = true
                if (!id.isNullOrBlank()) sessionId = id
            }

            "session.input_transcript.delta",
            "session.output_transcript.delta",
            -> {
                handleTranscript(type, event)
            }

            "session.delegation.created" -> {
                val id =
                    event["delegation"]
                        ?.jsonObject
                        ?.get("id")
                        ?.jsonPrimitive
                        ?.contentOrNull
                if (!id.isNullOrBlank()) {
                    if (!hold.joinsRecovery(id)) {
                        // Active immediately: an aside goes to it while the hold waits for the words.
                        activeDelegationId = id
                        commentary.keepOnly(id)
                        hold.delegationCreated(id)
                    }
                }
            }

            "error" -> {
                val errorObj = event["error"] as? JsonObject
                val code =
                    errorObj
                        ?.get("code")
                        ?.jsonPrimitive
                        ?.contentOrNull
                        .orEmpty()
                if (code == "context_injection_incomplete") return
                val message = errorObj?.get("message")?.jsonPrimitive?.contentOrNull ?: "GPT-Live error"
                handlers.onError(message, false)
            }

            "session.closed" -> {
                val reason = event["reason"]?.jsonPrimitive?.contentOrNull ?: "closed"
                val usage =
                    event["usage"]
                        ?.jsonObject
                        ?.get("seconds")
                        ?.jsonPrimitive
                        ?.longOrNull
                finish(reason, usage)
            }
        }
    }

    private fun handleTranscript(
        type: String,
        event: JsonObject,
    ) {
        val isUser = type == "session.input_transcript.delta"
        val delta = event["delta"]?.jsonPrimitive?.contentOrNull.orEmpty()
        val startMs = event["start_ms"]?.jsonPrimitive?.longOrNull ?: 0L
        val endMs = event["end_ms"]?.jsonPrimitive?.longOrNull ?: 0L
        val fragment =
            LiveTranscriptFragment(
                speaker = if (isUser) LiveSpeaker.USER else LiveSpeaker.ASSISTANT,
                text = delta,
                startMs = startMs,
                endMs = endMs,
                // The utterance number lets a held delegation cut the request at where the user began.
                utterance = if (isUser) hold.openUtterance() else null,
                relayed = !isUser && relaying,
            )
        synchronized(stateLock) {
            transcript += fragment
            if (transcript.size > 2_000) {
                transcript.subList(0, transcript.size - 1_500).clear()
            }
        }
        if (isUser && delta.isNotBlank()) {
            relaying = false
            deliverHeldNote()
        } else if (!isUser && delta.isNotBlank()) {
            commentary.voiceHeard()
        }
        handlers.onTranscript(fragment)

        if (isUser) {
            hold.heardUser(delta)
        } else if (delta.isNotBlank() && !fragment.relayed) {
            // Only the voice's own words promise work; text it was handed to read does not.
            hold.heardVoice(delta)
        }
    }

    private fun deliverHeldNote() {
        val note =
            synchronized(stateLock) {
                heldNote.also { heldNote = null }
            }
        if (note != null) {
            appendThinking(note.first, note.second)
        }
    }

    private fun appendThinking(
        delegationId: String?,
        text: String,
    ) {
        sendEvent(
            buildJsonObject {
                put("type", "session.thinking.append")
                put("event_id", nextEventId("think"))
                hold.wireId(delegationId)?.let { put("delegation_id", it) }
                put("content", text)
            },
        )
    }

    private fun appendCommentary(
        delegationId: String?,
        content: String,
    ) {
        for (chunk in VoiceLiveInstructions.chunkForCommentary(content)) {
            sendEvent(
                buildJsonObject {
                    put("type", "session.commentary.append")
                    put("event_id", nextEventId("say"))
                    hold.wireId(delegationId)?.let { put("delegation_id", it) }
                    put("content", chunk)
                },
            )
        }
    }

    private fun sendEvent(event: JsonObject): Boolean {
        val bridge = peer ?: return false
        if (!bridge.isDataChannelOpen) return false
        var sentAny = false
        for (frame in VoiceLiveWireCodec.encodeClientEvent(wireProtocol, event)) {
            if (bridge.sendDataChannel(frame.toString())) {
                sentAny = true
            }
        }
        return sentAny
    }

    private fun triggerReleaseOnce() {
        val id = releaseId ?: return
        if (!released.compareAndSet(false, true)) return
        coroutineScope.launch {
            runCatching { releaseSession(scope, VoiceLiveMode.GPT_LIVE.wire, id) }
        }
    }

    private fun finish(
        reason: String,
        usageSeconds: Long?,
    ) {
        if (!finalized.compareAndSet(false, true)) return
        closeTimerJob?.cancel()
        closeTimerJob = null
        commentary.dispose()
        hold.dispose()
        log("closed reason=$reason usageSeconds=${usageSeconds ?: -1}")
        triggerReleaseOnce()
        val bridge = peer
        peer = null
        runCatching { bridge?.close() }
        handlers.onClosed(reason, usageSeconds)
    }

    private fun nextEventId(prefix: String): String = "${prefix}_${eventCounter.incrementAndGet()}"

    companion object {
        const val ICE_GATHER_TIMEOUT_MS = 400L
        const val CLOSE_TIMEOUT_MS = 15_000L

        /** Remote level above which the voice counts as audibly talking. */
        const val VOICE_AUDIBLE_LEVEL = 0.02f
    }
}

/**
 * Android `org.webrtc` implementation of [WebRtcPeerBridge] with hardware AEC/NS and
 * `VOICE_COMMUNICATION` audio source.
 */
class AndroidWebRtcPeerBridge(
    context: Context,
) : WebRtcPeerBridge {
    private val appContext = context.applicationContext
    private var factory: PeerConnectionFactory? = null
    private var audioSource: AudioSource? = null
    private var audioTrack: AudioTrack? = null
    private var peerConnection: PeerConnection? = null
    private var dataChannel: DataChannel? = null
    private var listener: WebRtcPeerListener? = null
    private val iceComplete = CompletableDeferred<Unit>()
    private val closed = AtomicBoolean(false)

    override val isDataChannelOpen: Boolean
        get() = dataChannel?.state() == DataChannel.State.OPEN

    override fun attach(listener: WebRtcPeerListener) {
        this.listener = listener
    }

    override suspend fun createOfferAndSetLocal(iceGatherTimeoutMs: Long): String {
        // The factory (and its audio device module) is process-wide on purpose: disposing it at
        // hang-up tears down native audio threads while their callbacks can still be in flight.
        val pcFactory = sharedFactory(appContext)
        factory = pcFactory

        val rtcConfig =
            PeerConnection.RTCConfiguration(emptyList()).apply {
                sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
            }
        val pc =
            pcFactory.createPeerConnection(
                rtcConfig,
                object : PeerConnection.Observer {
                    override fun onSignalingChange(state: PeerConnection.SignalingState?) {}

                    override fun onIceConnectionChange(state: PeerConnection.IceConnectionState?) {
                        if (state == PeerConnection.IceConnectionState.FAILED ||
                            state == PeerConnection.IceConnectionState.DISCONNECTED
                        ) {
                            listener?.onPeerDisconnected()
                        }
                    }

                    override fun onIceConnectionReceivingChange(receiving: Boolean) {}

                    override fun onIceGatheringChange(state: PeerConnection.IceGatheringState?) {
                        if (state == PeerConnection.IceGatheringState.COMPLETE) {
                            iceComplete.complete(Unit)
                        }
                    }

                    override fun onIceCandidate(candidate: IceCandidate?) {}

                    override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>?) {}

                    override fun onAddStream(stream: MediaStream?) {}

                    override fun onRemoveStream(stream: MediaStream?) {}

                    override fun onDataChannel(channel: DataChannel?) {}

                    override fun onRenegotiationNeeded() {}

                    override fun onAddTrack(
                        receiver: RtpReceiver?,
                        mediaStreams: Array<out MediaStream>?,
                    ) {
                        listener?.onRemoteSpeaking(true)
                    }
                },
            ) ?: throw IOException("Could not create WebRTC PeerConnection")
        peerConnection = pc

        val constraints =
            MediaConstraints().apply {
                mandatory.add(MediaConstraints.KeyValuePair("googEchoCancellation", "true"))
                mandatory.add(MediaConstraints.KeyValuePair("googNoiseSuppression", "true"))
                mandatory.add(MediaConstraints.KeyValuePair("googAutoGainControl", "true"))
            }
        val source = pcFactory.createAudioSource(constraints)
        val track = pcFactory.createAudioTrack("hermes_live_mic", source)
        track.setEnabled(true)
        audioSource = source
        audioTrack = track
        pc.addTrack(track, listOf("hermes_live_stream"))

        val channel = pc.createDataChannel("oai-events", DataChannel.Init())
        dataChannel = channel
        channel.registerObserver(
            object : DataChannel.Observer {
                override fun onBufferedAmountChange(previousAmount: Long) {}

                override fun onStateChange() {
                    when (channel.state()) {
                        DataChannel.State.OPEN -> listener?.onDataChannelOpen()
                        DataChannel.State.CLOSED -> listener?.onDataChannelClosed()
                        else -> Unit
                    }
                }

                override fun onMessage(buffer: DataChannel.Buffer) {
                    val data = buffer.data
                    val bytes = ByteArray(data.remaining())
                    data.get(bytes)
                    listener?.onDataChannelMessage(String(bytes, Charsets.UTF_8))
                }
            },
        )

        val offer = createOfferAsync(pc)
        setLocalDescriptionAsync(pc, offer)
        withTimeoutOrNull(iceGatherTimeoutMs) { iceComplete.await() }
        return pc.localDescription?.description ?: offer.description
    }

    override suspend fun setRemoteAnswer(sdp: String) {
        val pc = peerConnection ?: throw IOException("PeerConnection not initialized")
        setRemoteDescriptionAsync(pc, SessionDescription(SessionDescription.Type.ANSWER, sdp))
    }

    override fun sendDataChannel(message: String): Boolean {
        val channel = dataChannel ?: return false
        if (channel.state() != DataChannel.State.OPEN) return false
        val bytes = message.toByteArray(Charsets.UTF_8)
        return channel.send(DataChannel.Buffer(ByteBuffer.wrap(bytes), false))
    }

    override fun setMicMuted(muted: Boolean) {
        audioTrack?.setEnabled(!muted)
    }

    override fun stopLocalMedia() {
        audioTrack?.setEnabled(false)
    }

    override fun close() {
        if (!closed.compareAndSet(false, true)) return
        // close() is reached from libwebrtc's own callback threads (DataChannel.Observer.onMessage
        // for `session.closed`, onStateChange, onIceConnectionChange). Disposing the DataChannel
        // and PeerConnection synchronously there frees objects that the same native thread is
        // still executing in (SIGSEGV in libjingle). Detach the handles and tear them down on a
        // dedicated thread instead. The shared factory is intentionally never disposed.
        val dc = dataChannel
        val pc = peerConnection
        val track = audioTrack
        val source = audioSource
        dataChannel = null
        peerConnection = null
        audioTrack = null
        audioSource = null
        factory = null
        listener = null
        Thread(
            {
                runCatching { dc?.unregisterObserver() }
                runCatching { dc?.close() }
                runCatching { dc?.dispose() }
                runCatching { pc?.close() }
                runCatching { pc?.dispose() }
                runCatching { track?.dispose() }
                runCatching { source?.dispose() }
            },
            "homie-webrtc-teardown",
        ).start()
    }

    private suspend fun createOfferAsync(pc: PeerConnection): SessionDescription {
        val deferred = CompletableDeferred<SessionDescription>()
        val constraints =
            MediaConstraints().apply {
                mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
                mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", "false"))
            }
        pc.createOffer(
            object : SdpObserver {
                override fun onCreateSuccess(sdp: SessionDescription) {
                    deferred.complete(sdp)
                }

                override fun onSetSuccess() {}

                override fun onCreateFailure(error: String?) {
                    deferred.completeExceptionally(IOException(error ?: "createOffer failed"))
                }

                override fun onSetFailure(error: String?) {}
            },
            constraints,
        )
        return deferred.await()
    }

    private suspend fun setLocalDescriptionAsync(
        pc: PeerConnection,
        sdp: SessionDescription,
    ) {
        val deferred = CompletableDeferred<Unit>()
        pc.setLocalDescription(
            object : SdpObserver {
                override fun onCreateSuccess(sdp: SessionDescription?) {}

                override fun onSetSuccess() {
                    deferred.complete(Unit)
                }

                override fun onCreateFailure(error: String?) {}

                override fun onSetFailure(error: String?) {
                    deferred.completeExceptionally(IOException(error ?: "setLocalDescription failed"))
                }
            },
            sdp,
        )
        deferred.await()
    }

    private suspend fun setRemoteDescriptionAsync(
        pc: PeerConnection,
        sdp: SessionDescription,
    ) {
        val deferred = CompletableDeferred<Unit>()
        pc.setRemoteDescription(
            object : SdpObserver {
                override fun onCreateSuccess(sdp: SessionDescription?) {}

                override fun onSetSuccess() {
                    deferred.complete(Unit)
                }

                override fun onCreateFailure(error: String?) {}

                override fun onSetFailure(error: String?) {
                    deferred.completeExceptionally(IOException(error ?: "setRemoteDescription failed"))
                }
            },
            sdp,
        )
        deferred.await()
    }

    private companion object {
        private val webrtcInitialized = AtomicBoolean(false)
        private val factoryLock = Any()
        private var sharedFactoryInstance: PeerConnectionFactory? = null
        private var sharedAudioDeviceModule: JavaAudioDeviceModule? = null

        fun sharedFactory(context: Context): PeerConnectionFactory =
            synchronized(factoryLock) {
                sharedFactoryInstance ?: createSharedFactory(context).also { sharedFactoryInstance = it }
            }

        private fun createSharedFactory(context: Context): PeerConnectionFactory {
            ensureWebRtcInitialized(context)
            val adm =
                JavaAudioDeviceModule
                    .builder(context)
                    .setAudioSource(MediaRecorder.AudioSource.VOICE_COMMUNICATION)
                    .setUseHardwareAcousticEchoCanceler(true)
                    .setUseHardwareNoiseSuppressor(true)
                    .createAudioDeviceModule()
            sharedAudioDeviceModule = adm
            return PeerConnectionFactory
                .builder()
                .setAudioDeviceModule(adm)
                .createPeerConnectionFactory()
        }

        fun ensureWebRtcInitialized(context: Context) {
            if (webrtcInitialized.compareAndSet(false, true)) {
                PeerConnectionFactory.initialize(
                    PeerConnectionFactory.InitializationOptions
                        .builder(context)
                        .createInitializationOptions(),
                )
            }
        }
    }
}
