package com.m57.hermescontrol.ui.chat

import com.m57.hermescontrol.data.local.DataScope
import com.m57.hermescontrol.data.model.LiveAuthFallback
import com.m57.hermescontrol.data.model.VoiceLiveHistoryMessage
import com.m57.hermescontrol.data.model.VoiceLiveMode
import com.m57.hermescontrol.data.model.VoiceLiveStatusResponse
import com.m57.hermescontrol.data.remote.NetworkResult
import com.m57.hermescontrol.data.repository.VoiceLiveGrantCache
import com.m57.hermescontrol.data.repository.VoiceLiveRepository
import com.m57.hermescontrol.data.ws.WsEvent
import com.m57.hermescontrol.voice.audio.CallAudioRoute
import com.m57.hermescontrol.voice.audio.CallAudioRouter
import com.m57.hermescontrol.voice.live.LiveSpeaker
import com.m57.hermescontrol.voice.live.LiveTranscriptFragment
import com.m57.hermescontrol.voice.live.LiveVoicePromptBuilder
import com.m57.hermescontrol.voice.live.VoiceLiveCallController
import com.m57.hermescontrol.voice.live.VoiceLiveCallServiceController
import com.m57.hermescontrol.voice.live.VoiceLiveCaption
import com.m57.hermescontrol.voice.live.VoiceLiveDelegationAction
import com.m57.hermescontrol.voice.live.VoiceLiveDelegationHold
import com.m57.hermescontrol.voice.live.VoiceLiveDelegationOptions
import com.m57.hermescontrol.voice.live.VoiceLiveFinalTranscript
import com.m57.hermescontrol.voice.live.VoiceLiveHandlers
import com.m57.hermescontrol.voice.live.VoiceLiveLog
import com.m57.hermescontrol.voice.live.VoiceLivePhase
import com.m57.hermescontrol.voice.live.VoiceLiveReplyAction
import com.m57.hermescontrol.voice.live.VoiceLiveReplyLedger
import com.m57.hermescontrol.voice.live.VoiceLiveTransport
import com.m57.hermescontrol.voice.live.VoiceLiveTransportFactory
import com.m57.hermescontrol.voice.live.VoiceLiveUiState
import com.m57.hermescontrol.voice.live.VoiceLiveVoices
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

/** Outcome of submitting a delegated voice prompt into the active chat session. */
data class VoiceLiveSubmitResult(
    val accepted: Boolean,
    val voiceStopped: Boolean = false,
    /** Why the prompt was not accepted, for the log. */
    val reason: String? = null,
    /** What the user reads when the prompt was not accepted. */
    val notice: String? = null,
    /** The prompt was handed off but never answered, so it may still run. */
    val unconfirmed: Boolean = false,
)

/**
 * Orchestrates the Live Voice call lifecycle inside [ChatViewModel]:
 * - Refreshes `/api/audio/voice-live/status` and prewarms WebSocket grants (`gemini-live`,
 *   `grok-live`, `elevenlabs-live`), skipping `gpt-live` and `chained`.
 * - Bridges `VoiceLiveTransport` delegations into normal Hermes chat turns (`surface="voice-live"`,
 *   `voice_context`, `voice_turn=true`) with generation fencing so barge-in / steer never leaks
 *   stale tokens.
 * - Forwards active-session WS tool & reply events into `think()` / `speak()` / `wrapUp()`.
 * - Coordinates `CallAudioRouter` and `VoiceLiveCallService` without cancelling in-flight chat
 *   turns when the user hangs up.
 */
class ChatVoiceLiveDelegate(
    private val fetchStatus: suspend (DataScope) -> NetworkResult<VoiceLiveStatusResponse>,
    private val grantCache: VoiceLiveGrantCache,
    private val transportFactory: VoiceLiveTransportFactory,
    private val audioRouterFactory: (onFocusLostPermanent: () -> Unit) -> CallAudioRouter,
    private val serviceController: VoiceLiveCallServiceController,
    private val scopeProvider: () -> DataScope?,
    private val historyProvider: () -> List<VoiceLiveHistoryMessage>,
    private val submitDelegatedPrompt: suspend (
        prompt: String,
        voiceContext: String?,
        generation: Long,
    ) -> VoiceLiveSubmitResult,
    private val persistFinalTranscript: suspend (String) -> Unit = {},
    private val coroutineScope: CoroutineScope,
    private val enableElapsedTicker: Boolean = true,
) {
    constructor(
        repository: VoiceLiveRepository,
        grantCache: VoiceLiveGrantCache,
        transportFactory: VoiceLiveTransportFactory,
        audioRouterFactory: (onFocusLostPermanent: () -> Unit) -> CallAudioRouter,
        serviceController: VoiceLiveCallServiceController,
        scopeProvider: () -> DataScope?,
        historyProvider: () -> List<VoiceLiveHistoryMessage>,
        submitDelegatedPrompt: suspend (
            prompt: String,
            voiceContext: String?,
            generation: Long,
        ) -> VoiceLiveSubmitResult,
        persistFinalTranscript: suspend (String) -> Unit = {},
        coroutineScope: CoroutineScope,
    ) : this(
        fetchStatus = { scope -> repository.fetchStatus(scope) },
        grantCache = grantCache,
        transportFactory = transportFactory,
        audioRouterFactory = audioRouterFactory,
        serviceController = serviceController,
        scopeProvider = scopeProvider,
        historyProvider = historyProvider,
        submitDelegatedPrompt = submitDelegatedPrompt,
        persistFinalTranscript = persistFinalTranscript,
        coroutineScope = coroutineScope,
    )

    private val _status = MutableStateFlow<VoiceLiveStatusResponse?>(null)
    val status: StateFlow<VoiceLiveStatusResponse?> = _status.asStateFlow()

    /** The scope the current [_status] snapshot was fetched for; null until the first fetch. */
    @Volatile
    private var statusScope: DataScope? = null

    /** A startCall that waited for the profile's engine status; runs once the fetch lands. */
    @Volatile
    private var startPendingStatus = false

    private val _uiState = MutableStateFlow(VoiceLiveUiState())
    val uiState: StateFlow<VoiceLiveUiState> = _uiState.asStateFlow()

    private val delegationGen = AtomicLong(0L)
    private val captionCounter = AtomicInteger(0)
    private val replyLedger = VoiceLiveReplyLedger()
    private val streamBuffer = StringBuilder()
    private val callTranscript = mutableListOf<LiveTranscriptFragment>()

    @Volatile
    private var activeTransport: VoiceLiveTransport? = null

    @Volatile
    private var activeAudioRouter: CallAudioRouter? = null

    @Volatile
    private var activeCallScope: DataScope? = null

    @Volatile
    private var activeDelegationId: String? = null

    /** The last request was taken without a vendor hand-off (aside, recovery): one may still follow. */
    private var lateHandOffPossible = false

    /**
     * Hermes turns submitted for this call whose `message.complete` has not arrived yet. A hand-off
     * made while an earlier one still runs is queued behind it, so the first completion must not end
     * the newer delegation: its result streams in afterwards and was dropped (nothing heard).
     */
    private val outstandingTurns = AtomicInteger(0)

    @Volatile
    private var delegatedThrough: LiveTranscriptFragment? = null

    private var startJob: Job? = null
    private var tickerJob: Job? = null
    private var audioRouteJob: Job? = null

    val currentDelegationGeneration: Long
        get() = delegationGen.get()

    private val mutableStatusOwner = MutableStateFlow<DataScope?>(null)
    internal val statusOwner = mutableStatusOwner.asStateFlow()

    /** Fetch live engine status for [scope] and prewarm if the resolved engine is prewarmable. */
    fun refreshStatus(scope: DataScope? = scopeProvider()) {
        mutableStatusOwner.value = null
        val targetScope = scope ?: return
        coroutineScope.launch {
            val result = fetchStatus(targetScope)
            if (scopeProvider() != targetScope) return@launch
            when (result) {
                is NetworkResult.Success -> {
                    val normalized = result.data.normalized()
                    _status.value = normalized
                    statusScope = targetScope
                    val resolved = normalized.resolvedMode
                    if (resolved in VoiceLiveMode.PREWARMABLE && normalized.statusOf(resolved)?.available == true) {
                        grantCache.prewarm(targetScope, resolved, historyProvider(), coroutineScope)
                    }
                    if (startPendingStatus && targetScope == scopeProvider()) {
                        startPendingStatus = false
                        startCall()
                    }
                }

                is NetworkResult.Failure -> {
                    // Older gateways without /api/audio/voice-live/status simply hide the live trigger.
                    _status.value = null
                    statusScope = targetScope
                    if (targetScope == scopeProvider()) startPendingStatus = false
                }
            }
            mutableStatusOwner.value = targetScope
        }
    }

    /** Called when the user switches gateway or agent profile. */
    fun onScopeChanged(newScope: DataScope?) {
        if (activeTransport != null && activeCallScope != newScope) {
            endCall("scope_changed")
        }
        startPendingStatus = false
        grantCache.clear()
        refreshStatus(newScope)
    }

    /** The profile's voice-live provider changed: drop old-engine grants and refetch the engine. */
    fun onVoiceConfigChanged(scope: DataScope? = scopeProvider()) {
        grantCache.clear()
        refreshStatus(scope)
    }

    /** Start a full-duplex Live Voice call with the resolved (or overridden) live engine. */
    fun startCall(engineOverride: VoiceLiveMode? = null) {
        if (_uiState.value.isActive) return
        val scope = scopeProvider() ?: return
        val statusSnapshot = _status.value
        if (engineOverride == null && statusScope != scope) {
            // The profile switched (home phone button picks a bot) and no status was fetched for it yet.
            startPendingStatus = true
            refreshStatus(scope)
            return
        }
        val engine =
            engineOverride
                ?: statusSnapshot?.activeLiveEngine
                ?: return
        if (!engine.isLiveEngine) return

        val engineStatus = statusSnapshot?.statusOf(engine)
        val audioRouter =
            audioRouterFactory {
                endCall("audio_focus_lost")
            }
        if (!audioRouter.acquire()) {
            _uiState.value =
                VoiceLiveUiState(
                    phase = VoiceLivePhase.ERROR,
                    engine = engine,
                    errorMessage = "Could not acquire call audio focus.",
                )
            return
        }

        activeAudioRouter = audioRouter
        activeCallScope = scope
        delegatedThrough = null
        activeDelegationId = null
        lateHandOffPossible = false
        outstandingTurns.set(0)
        replyLedger.reset()
        streamBuffer.setLength(0)
        synchronized(callTranscript) { callTranscript.clear() }

        val initialState =
            VoiceLiveUiState(
                phase = VoiceLivePhase.CONNECTING,
                engine = engine,
                model = engineStatus?.model.orEmpty(),
                voice = engineStatus?.voice.orEmpty(),
                isMuted = false,
                isExpanded = true,
                audioRoute = audioRouter.state.value.activeRoute,
                availableRoutes = audioRouter.state.value.availableRoutes,
            )
        _uiState.value = initialState

        VoiceLiveCallController.onToggleMute = { toggleMute() }
        VoiceLiveCallController.onHangUp = { endCall("notification_hangup") }
        serviceController.start(initialState.engineDisplayName, isMuted = false)

        audioRouteJob?.cancel()
        audioRouteJob =
            coroutineScope.launch {
                audioRouter.state.collect { routeState ->
                    _uiState.update {
                        it.copy(
                            audioRoute = routeState.activeRoute,
                            availableRoutes = routeState.availableRoutes,
                        )
                    }
                }
            }

        val handlers = buildHandlers()
        val transport = transportFactory.create(engine, scope, handlers, coroutineScope)
        activeTransport = transport

        startJob?.cancel()
        startJob =
            coroutineScope.launch {
                try {
                    transport.start(historyProvider())
                    if (activeTransport !== transport) return@launch
                    _uiState.update { it.copy(phase = VoiceLivePhase.LISTENING, errorMessage = null) }
                    if (enableElapsedTicker) startElapsedTicker()
                } catch (e: Exception) {
                    if (activeTransport !== transport) return@launch
                    val msg = e.message?.ifBlank { null } ?: "Could not connect to ${initialState.engineDisplayName}."
                    teardownResources(keepError = msg, engine = engine)
                }
            }
    }

    /** End the active call without cancelling any Hermes turn already running in chat. */
    fun endCall(reason: String = "hangup") {
        if (activeTransport == null && activeAudioRouter == null && _uiState.value.phase == VoiceLivePhase.IDLE) {
            return
        }
        teardownResources(
            keepError = null,
            engine = null,
            persistTranscript = reason !in ABORTED_CALL_REASONS,
        )
    }

    fun toggleMute() {
        val transport = activeTransport ?: return
        val nextMuted = !_uiState.value.isMuted
        transport.setMuted(nextMuted)
        _uiState.update { it.copy(isMuted = nextMuted) }
        serviceController.update(_uiState.value.engineDisplayName, nextMuted)
    }

    fun setExpanded(expanded: Boolean) {
        if (!_uiState.value.isActive) return
        _uiState.update { it.copy(isExpanded = expanded) }
    }

    /** Toggle keeping the display awake for the rest of this call; every teardown resets it to off. */
    fun toggleKeepScreenOn() {
        if (!_uiState.value.isActive) return
        _uiState.update { it.copy(keepScreenOn = !it.keepScreenOn) }
    }

    fun selectAudioRoute(route: CallAudioRoute) {
        activeAudioRouter?.selectRoute(route)
    }

    /**
     * Pick a voice for the running call. Engines whose live route accepts a voice choice
     * (`gemini-live`, `grok-live`) switch live; any other engine ignores the pick.
     */
    fun setVoice(voice: String) {
        val state = _uiState.value
        if (!state.isActive) return
        val engine = state.engine ?: return
        if (voice !in VoiceLiveVoices.forEngine(engine)) return
        if (voice == state.voice) return
        val transport = activeTransport ?: return
        transport.setVoice(voice)
        _uiState.update { it.copy(voice = voice) }
    }

    /** Show or hide the in-call transcript; display only, captions keep arriving as before. */
    fun setTranscriptVisible(visible: Boolean) {
        if (!_uiState.value.isActive) return
        _uiState.update { it.copy(showTranscript = visible) }
    }

    fun dismissError() {
        val state = _uiState.value
        when {
            state.phase == VoiceLivePhase.ERROR -> _uiState.value = VoiceLiveUiState()

            // A non-fatal notice (a delegation that carried no request) only clears its message.
            state.errorMessage != null -> _uiState.update { it.copy(errorMessage = null) }
        }
    }

    /**
     * Observe active-session WS events from `ChatViewModel`. Ignores events when no voice
     * delegation is in flight or when [generation] does not match the latest delegation.
     */
    fun onWsEvent(
        event: WsEvent,
        generation: Long = delegationGen.get(),
    ) {
        val transport = activeTransport ?: return
        val delegationId = activeDelegationId ?: return
        if (generation != delegationGen.get()) return

        when (event) {
            is WsEvent.ToolStart -> {
                val label = event.name?.takeIf { it.isNotBlank() }?.let { "Running $it…" } ?: "Working…"
                _uiState.update { it.copy(activeToolStatus = label) }
                transport.think(delegationId, label)
            }

            is WsEvent.ToolProgress -> {
                val preview = event.preview?.trim()?.takeIf { it.isNotEmpty() }
                val label = preview ?: event.name?.let { "Running $it…" } ?: return
                _uiState.update { it.copy(activeToolStatus = label) }
                transport.think(delegationId, label)
            }

            is WsEvent.ToolComplete -> {
                _uiState.update { it.copy(activeToolStatus = null) }
            }

            is WsEvent.MessageToken -> {
                if (event.token.isEmpty()) return
                streamBuffer.append(event.token)
                val actions = replyLedger.update(streamBuffer.toString(), final = false, sealed = false)
                dispatchReplyActions(transport, delegationId, actions)
            }

            is WsEvent.MessageComplete -> {
                val finalText = event.text.ifBlank { streamBuffer.toString() }
                val actions = replyLedger.update(finalText, final = true, sealed = true)
                dispatchReplyActions(transport, delegationId, actions)
                streamBuffer.setLength(0)
                replyLedger.reset()
                val remaining = outstandingTurns.updateAndGet { (it - 1).coerceAtLeast(0) }
                if (remaining > 0) {
                    // A newer hand-off is queued behind this turn: keep listening for its result.
                    return
                }
                activeDelegationId = null
                transport.delegationFinished(delegationId)
                _uiState.update {
                    if (it.isActive) {
                        it.copy(phase = VoiceLivePhase.LISTENING, activeToolStatus = null)
                    } else {
                        it
                    }
                }
            }

            else -> {}
        }
    }

    private fun dispatchReplyActions(
        transport: VoiceLiveTransport,
        delegationId: String,
        actions: List<VoiceLiveReplyAction>,
    ) {
        if (actions.isEmpty()) return
        _uiState.update {
            if (it.isActive) it.copy(phase = VoiceLivePhase.SPEAKING) else it
        }
        for (action in actions) {
            when (action) {
                is VoiceLiveReplyAction.Speak -> {
                    transport.speak(delegationId, action.text)
                }

                is VoiceLiveReplyAction.WrapUp -> {
                    transport.wrapUp(delegationId, action.fullAnswer, action.remainingItems)
                }
            }
        }
    }

    private fun buildHandlers(): VoiceLiveHandlers =
        object : VoiceLiveHandlers {
            override suspend fun onDelegation(
                delegationId: String,
                context: List<LiveTranscriptFragment>,
                options: VoiceLiveDelegationOptions?,
            ) {
                val transport = activeTransport ?: return
                if (options?.action == VoiceLiveDelegationAction.CANCEL) {
                    delegationGen.incrementAndGet()
                    activeDelegationId = null
                    outstandingTurns.set(0)
                    streamBuffer.setLength(0)
                    replyLedger.reset()
                    transport.dropQueuedSpeech()
                    _uiState.update {
                        if (it.isActive) it.copy(phase = VoiceLivePhase.LISTENING, activeToolStatus = null) else it
                    }
                    return
                }

                val heard = LiveVoicePromptBuilder.delegationPrompt(context, delegatedThrough)
                val settled = transport.userWordsSettled()
                val words = LiveVoicePromptBuilder.delegationTurn(heard, options, settled)
                val prompt = words.prompt.trim()
                val source =
                    when {
                        delegationId.startsWith(VoiceLiveDelegationHold.RECOVERED_PREFIX) -> "recovered"
                        options?.action == VoiceLiveDelegationAction.ASIDE -> "aside"
                        else -> "vendor"
                    }
                if (source == "aside" &&
                    !LiveVoicePromptBuilder.isStopPhrase(prompt) &&
                    !LiveVoicePromptBuilder.isRequestWords(options?.request.orEmpty())
                ) {
                    // "Thanks." or "How's it going?" is the voice's to answer, never a turn that
                    // supersedes the running task and cuts its reply off.
                    VoiceLiveLog.info("delegate id=$delegationId source=$source outcome=ignored reason=not_a_request")
                    return
                }
                if (prompt.isEmpty() && source == "vendor" && lateHandOffPossible) {
                    // GPT-Live opened, late, the hand-off for words an aside or a recovery already
                    // submitted: the running turn answers it, so nothing was lost.
                    lateHandOffPossible = false
                    val joined = activeDelegationId != null
                    if (joined) activeDelegationId = delegationId else transport.delegationFinished(delegationId)
                    VoiceLiveLog.info("delegate id=$delegationId source=$source outcome=joined running=$joined")
                    return
                }
                if (prompt.isEmpty()) {
                    // Never drop a delegation silently: the voice already said it would do the work.
                    VoiceLiveLog.info(
                        "delegate id=$delegationId source=$source outcome=discarded reason=empty_prompt " +
                            "settled=$settled fragments=${context.size} restatement=${words.restatement.length}",
                    )
                    transport.instruct(DELEGATION_NOT_HEARD_INSTRUCTION)
                    if (activeDelegationId != delegationId) transport.delegationFinished(delegationId)
                    _uiState.update { state ->
                        if (state.isActive) state.copy(errorMessage = DELEGATION_NOT_HEARD_MESSAGE) else state
                    }
                    return
                }

                if (LiveVoicePromptBuilder.isStopPhrase(prompt)) {
                    VoiceLiveLog.info(
                        "delegate id=$delegationId source=$source outcome=discarded reason=stop_phrase " +
                            "promptChars=${prompt.length}",
                    )
                    endCall("stop_phrase")
                    return
                }

                // Supersede any previous delegation cleanly before submitting the new turn.
                val previousDelegation = activeDelegationId
                val generation = delegationGen.incrementAndGet()
                if (previousDelegation != null || options?.action == VoiceLiveDelegationAction.STEER) {
                    transport.dropQueuedSpeech()
                }
                activeDelegationId = delegationId
                delegatedThrough = heard.through
                lateHandOffPossible = source != "vendor"
                streamBuffer.setLength(0)
                replyLedger.reset()
                _uiState.update {
                    if (it.isActive) it.copy(phase = VoiceLivePhase.THINKING, activeToolStatus = null) else it
                }

                val voiceContext = (heard.context + words.restatement).trim().ifEmpty { null }
                outstandingTurns.incrementAndGet()
                val submitResult = submitDelegatedPrompt(prompt, voiceContext, generation)
                if (!submitResult.accepted) {
                    outstandingTurns.updateAndGet { (it - 1).coerceAtLeast(0) }
                }
                if (generation != delegationGen.get()) {
                    VoiceLiveLog.info(
                        "delegate id=$delegationId source=$source outcome=superseded " +
                            "promptChars=${prompt.length} generation=$generation",
                    )
                    return
                }
                val outcome =
                    if (submitResult.accepted) "sent" else "rejected reason=${submitResult.reason ?: "unknown"}"
                VoiceLiveLog.info(
                    "delegate id=$delegationId source=$source outcome=$outcome " +
                        "promptChars=${prompt.length} settled=$settled generation=$generation " +
                        "voiceContextChars=${voiceContext?.length ?: 0}",
                )
                if (submitResult.voiceStopped) {
                    endCall("voice_stopped")
                } else if (!submitResult.accepted) {
                    // The voice already said it would do the work: never fall silent.
                    activeDelegationId = null
                    transport.instruct(
                        if (submitResult.unconfirmed) {
                            DELEGATION_UNCONFIRMED_INSTRUCTION
                        } else {
                            DELEGATION_NOT_SENT_INSTRUCTION
                        },
                    )
                    transport.delegationFinished(delegationId)
                    _uiState.update {
                        if (it.isActive) {
                            it.copy(phase = VoiceLivePhase.LISTENING, errorMessage = submitResult.notice)
                        } else {
                            it
                        }
                    }
                }
            }

            override fun onError(
                message: String,
                fatal: Boolean,
            ) {
                if (fatal) {
                    teardownResources(keepError = message, engine = _uiState.value.engine)
                } else {
                    _uiState.update { it.copy(errorMessage = message) }
                }
            }

            override fun onClosed(
                reason: String,
                usageSeconds: Long?,
            ) {
                if (activeTransport == null) return
                // A dropped connection is a failure the user must see; a clean close just ends the call.
                val lost = reason == CLOSE_REASON_CONNECTION_LOST
                val state = _uiState.value
                teardownResources(
                    keepError = if (lost) "${state.engineDisplayName}: the connection was lost." else null,
                    engine = if (lost) state.engine else null,
                    persistTranscript = true,
                )
            }

            override fun onTranscript(fragment: LiveTranscriptFragment) {
                synchronized(callTranscript) {
                    callTranscript += fragment
                    if (callTranscript.size > MAX_TRANSCRIPT_FRAGMENTS) {
                        callTranscript.subList(0, callTranscript.size - MAX_TRANSCRIPT_FRAGMENTS).clear()
                    }
                }
                val text = fragment.text.trim()
                if (text.isEmpty()) return
                _uiState.update { state ->
                    val updated = appendCaption(state.captions, fragment, text)
                    state.copy(
                        captions = updated,
                        liveHearingText = if (fragment.speaker == LiveSpeaker.USER) "" else state.liveHearingText,
                    )
                }
            }

            override fun onUserHearing(text: String) {
                _uiState.update { it.copy(liveHearingText = text.trim()) }
            }

            override fun onTranscriptCut(
                item: String,
                heard: String,
            ) {
                synchronized(callTranscript) {
                    callTranscript.replaceAll { fragment ->
                        if (fragment.item == item) fragment.copy(text = heard) else fragment
                    }
                }
                _uiState.update { state ->
                    val updated =
                        state.captions.mapNotNull { caption ->
                            if (caption.itemId == item) {
                                if (heard.isBlank()) null else caption.copy(text = heard)
                            } else {
                                caption
                            }
                        }
                    state.copy(captions = updated)
                }
            }

            override fun onSpeakingChange(speaking: Boolean) {
                _uiState.update { state ->
                    if (!state.isActive) {
                        state
                    } else if (speaking) {
                        state.copy(phase = VoiceLivePhase.SPEAKING)
                    } else if (activeDelegationId != null) {
                        state.copy(phase = VoiceLivePhase.THINKING)
                    } else {
                        state.copy(phase = VoiceLivePhase.LISTENING)
                    }
                }
            }

            override fun onUserSpeaking(speaking: Boolean) {
                if (speaking && _uiState.value.phase == VoiceLivePhase.SPEAKING) {
                    _uiState.update { it.copy(phase = VoiceLivePhase.LISTENING) }
                }
            }

            override fun onMicLevel(level: Float) {
                _uiState.update { it.copy(micLevel = level.coerceIn(0f, 1f)) }
            }

            override fun onAssistantLevel(level: Float) {
                _uiState.update { it.copy(assistantLevel = level.coerceIn(0f, 1f)) }
            }

            override fun onAuthFallback(fallback: LiveAuthFallback) {
                val notice =
                    fallback.detail?.takeIf { it.isNotBlank() }
                        ?: "Switched to API key (${fallback.reason ?: "fallback"})."
                _uiState.update { it.copy(authFallbackNotice = notice) }
            }
        }

    private fun appendCaption(
        existing: List<VoiceLiveCaption>,
        fragment: LiveTranscriptFragment,
        text: String,
    ): List<VoiceLiveCaption> {
        val last = existing.lastOrNull()
        val merged =
            if (last != null &&
                last.speaker == fragment.speaker &&
                !last.isProvisional &&
                (fragment.item == null || last.itemId == fragment.item)
            ) {
                val sep = if (last.text.endsWith(" ") || text.startsWith(" ")) "" else " "
                existing.dropLast(1) + last.copy(text = (last.text + sep + text).trim())
            } else {
                existing +
                    VoiceLiveCaption(
                        id = "cap_${captionCounter.incrementAndGet()}",
                        speaker = fragment.speaker,
                        text = text,
                        itemId = fragment.item,
                    )
            }
        return if (merged.size > MAX_CAPTIONS) merged.takeLast(MAX_CAPTIONS) else merged
    }

    private fun startElapsedTicker() {
        tickerJob?.cancel()
        tickerJob =
            coroutineScope.launch {
                while (isActive && _uiState.value.isActive) {
                    delay(1_000L)
                    _uiState.update { state ->
                        if (state.isActive) state.copy(elapsedSeconds = state.elapsedSeconds + 1L) else state
                    }
                }
            }
    }

    private fun teardownResources(
        keepError: String?,
        engine: VoiceLiveMode?,
        persistTranscript: Boolean = false,
    ) {
        startJob?.cancel()
        startJob = null
        tickerJob?.cancel()
        tickerJob = null
        audioRouteJob?.cancel()
        audioRouteJob = null

        val finalTranscript =
            if (persistTranscript) {
                VoiceLiveFinalTranscript.unhandledUserWords(
                    transcript = synchronized(callTranscript) { callTranscript.toList() },
                    delegatedThrough = delegatedThrough,
                )
            } else {
                ""
            }
        synchronized(callTranscript) { callTranscript.clear() }

        val transport = activeTransport
        activeTransport = null
        activeCallScope = null
        activeDelegationId = null
        lateHandOffPossible = false
        outstandingTurns.set(0)
        delegatedThrough = null
        delegationGen.incrementAndGet()
        streamBuffer.setLength(0)
        replyLedger.reset()

        VoiceLiveCallController.onToggleMute = null
        VoiceLiveCallController.onHangUp = null

        runCatching { transport?.close() }
        val router = activeAudioRouter
        activeAudioRouter = null
        runCatching { router?.release() }
        runCatching { serviceController.stop() }

        _uiState.value =
            if (keepError != null) {
                VoiceLiveUiState(
                    phase = VoiceLivePhase.ERROR,
                    engine = engine,
                    errorMessage = keepError,
                )
            } else {
                VoiceLiveUiState()
            }

        if (finalTranscript.isNotEmpty()) {
            coroutineScope.launch {
                runCatching { persistFinalTranscript(finalTranscript) }
            }
        }
    }

    private companion object {
        const val MAX_CAPTIONS = 60
        const val MAX_TRANSCRIPT_FRAGMENTS = 2_000
        val ABORTED_CALL_REASONS = setOf("scope_changed", "audio_focus_lost")

        /** The close reason every live transport reports when its connection drops or never comes up. */
        const val CLOSE_REASON_CONNECTION_LOST = "connection_lost"

        /** The voice promised work it never handed off and the transcript stayed empty: say so honestly. */
        const val DELEGATION_NOT_HEARD_INSTRUCTION =
            "The user's request did not reach the agent, so you have no prompt for it. Do not say you are " +
                "doing anything and do not promise anything. Say honestly, in the user's own language, that " +
                "you did not understand it and ask them to say it once more."

        const val DELEGATION_NOT_SENT_INSTRUCTION =
            "Handing the user's request to the agent failed. Do not say you are doing it and do not promise " +
                "anything. Say honestly, in the user's own language, that the request did not reach the agent " +
                "and ask them to try again."

        /** Sent but unanswered: the request may still run, so a repeat could run it twice. */
        const val DELEGATION_UNCONFIRMED_INSTRUCTION =
            "The agent has not confirmed the user's request. It may still run. Do not say it failed or did not " +
                "arrive, do not promise a result, and do not ask the user to repeat it. Say honestly, in the " +
                "user's own language, that it is not confirmed yet and that they should check the chat before " +
                "saying it again."

        const val DELEGATION_NOT_HEARD_MESSAGE = "Voice request did not reach Hermes — say it once more."
    }
}
