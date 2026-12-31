package com.m57.hermescontrol.ui.chat

import android.media.AudioManager
import com.m57.hermescontrol.data.local.DataScope
import com.m57.hermescontrol.data.model.LiveEngineStatus
import com.m57.hermescontrol.data.model.VoiceLiveHistoryMessage
import com.m57.hermescontrol.data.model.VoiceLiveMode
import com.m57.hermescontrol.data.model.VoiceLiveSessionResponse
import com.m57.hermescontrol.data.model.VoiceLiveStatusResponse
import com.m57.hermescontrol.data.remote.NetworkResult
import com.m57.hermescontrol.data.repository.VoiceLiveGrantCache
import com.m57.hermescontrol.data.ws.WsEvent
import com.m57.hermescontrol.voice.audio.CallAudioPlatform
import com.m57.hermescontrol.voice.audio.CallAudioRoute
import com.m57.hermescontrol.voice.audio.CallAudioRouter
import com.m57.hermescontrol.voice.live.LiveSpeaker
import com.m57.hermescontrol.voice.live.LiveTranscriptFragment
import com.m57.hermescontrol.voice.live.VoiceLiveCallServiceController
import com.m57.hermescontrol.voice.live.VoiceLiveDelegationAction
import com.m57.hermescontrol.voice.live.VoiceLiveDelegationOptions
import com.m57.hermescontrol.voice.live.VoiceLiveHandlers
import com.m57.hermescontrol.voice.live.VoiceLivePhase
import com.m57.hermescontrol.voice.live.VoiceLiveTransport
import com.m57.hermescontrol.voice.live.VoiceLiveTransportFactory
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ChatVoiceLiveDelegateTest {
    private val scopeA =
        DataScope(
            connectionProfileId = "conn-a",
            baseUrl = "https://gateway-a.example.test",
            activeProfileId = "work",
        )
    private val scopeB =
        DataScope(
            connectionProfileId = "conn-b",
            baseUrl = "https://gateway-b.example.test",
            activeProfileId = "personal",
        )

    @Test
    fun `status refresh populates voiceLiveStatus and prewarms only websocket engines`() =
        runTest {
            val prewarmed = mutableListOf<VoiceLiveMode>()
            val grantCache =
                VoiceLiveGrantCache(
                    mint = { engine, _, _ ->
                        prewarmed += engine
                        NetworkResult.Success(VoiceLiveSessionResponse(ok = true, engine = engine.wire, token = "tok"))
                    },
                )
            var currentStatus =
                VoiceLiveStatusResponse(
                    ok = true,
                    mode = "gemini-live",
                    selected = "gemini-live",
                    available = true,
                    engines =
                        mapOf(
                            "gemini-live" to LiveEngineStatus(available = true, model = "gemini-3.1", voice = "Kore"),
                            "gpt-live" to LiveEngineStatus(available = true, model = "gpt-live-1.1", voice = "alloy"),
                        ),
                )
            val delegate =
                buildDelegate(
                    testScope = this,
                    fetchStatus = { NetworkResult.Success(currentStatus) },
                    grantCache = grantCache,
                )

            delegate.refreshStatus(scopeA)
            advanceUntilIdle()

            assertEquals(VoiceLiveMode.GEMINI_LIVE, delegate.status.value?.resolvedMode)
            assertEquals(listOf(VoiceLiveMode.GEMINI_LIVE), prewarmed)

            // Switching to gpt-live must NOT prewarm.
            prewarmed.clear()
            currentStatus =
                currentStatus.copy(
                    mode = "gpt-live",
                    selected = "gpt-live",
                )
            delegate.refreshStatus(scopeA)
            advanceUntilIdle()

            assertEquals(VoiceLiveMode.GPT_LIVE, delegate.status.value?.resolvedMode)
            assertTrue(prewarmed.isEmpty())
        }

    @Test
    fun `a voice config change refetches the active engine and drops prewarmed grants`() =
        runTest {
            val minted = mutableListOf<VoiceLiveMode>()
            val grantCache =
                VoiceLiveGrantCache(
                    mint = { engine, _, _ ->
                        minted += engine
                        NetworkResult.Success(VoiceLiveSessionResponse(ok = true, engine = engine.wire, token = "tok"))
                    },
                )
            var currentStatus =
                VoiceLiveStatusResponse(
                    ok = true,
                    mode = "gemini-live",
                    selected = "gemini-live",
                    available = true,
                    engines =
                        mapOf(
                            "gemini-live" to LiveEngineStatus(available = true),
                            "gpt-live" to LiveEngineStatus(available = true),
                        ),
                )
            var statusFetches = 0
            val delegate =
                buildDelegate(
                    testScope = this,
                    fetchStatus = {
                        statusFetches++
                        NetworkResult.Success(currentStatus)
                    },
                    grantCache = grantCache,
                )

            delegate.refreshStatus(scopeA)
            advanceUntilIdle()
            grantCache.take(scopeA, VoiceLiveMode.GEMINI_LIVE)
            assertEquals(1, minted.count { it == VoiceLiveMode.GEMINI_LIVE })

            // The profile's voice.voice_chat_mode flipped to gpt-live on the server.
            currentStatus = currentStatus.copy(mode = "gpt-live", selected = "gpt-live")
            delegate.onVoiceConfigChanged(scopeA)
            advanceUntilIdle()

            assertEquals(2, statusFetches)
            assertEquals(VoiceLiveMode.GPT_LIVE, delegate.status.value?.activeLiveEngine)
            // The stale gemini grant is gone: the next take mints again.
            grantCache.take(scopeA, VoiceLiveMode.GEMINI_LIVE)
            assertEquals(2, minted.count { it == VoiceLiveMode.GEMINI_LIVE })
        }

    @Test
    fun `startCall transitions Idle to Listening, seeds history, and starts foreground service`() =
        runTest {
            val transport = FakeVoiceLiveTransport()
            val service = FakeServiceController()
            val history =
                listOf(
                    VoiceLiveHistoryMessage(
                        role = "user",
                        content = emptyList(),
                    ),
                )
            val delegate =
                buildDelegate(
                    testScope = this,
                    fetchStatus = { NetworkResult.Success(geminiAvailableStatus()) },
                    transport = transport,
                    serviceController = service,
                    history = history,
                )

            delegate.refreshStatus(scopeA)
            advanceUntilIdle()
            delegate.startCall()
            advanceUntilIdle()

            assertEquals(VoiceLivePhase.LISTENING, delegate.uiState.value.phase)
            assertEquals(VoiceLiveMode.GEMINI_LIVE, delegate.uiState.value.engine)
            assertEquals(history, transport.startedHistory)
            assertEquals(1, service.startCalls)
            assertTrue(service.running)
            delegate.endCall()
        }

    @Test
    fun `startCall after a profile switch fetches the new profile status and then starts`() =
        runTest {
            var currentScope = scopeA
            val fetchedScopes = mutableListOf<DataScope>()
            val transport = FakeVoiceLiveTransport()
            val delegate =
                buildDelegate(
                    testScope = this,
                    fetchStatus = {
                        fetchedScopes += it
                        NetworkResult.Success(geminiAvailableStatus())
                    },
                    transport = transport,
                    scopeProvider = { currentScope },
                )

            delegate.refreshStatus(scopeA)
            advanceUntilIdle()
            assertEquals(listOf(scopeA), fetchedScopes)

            // The home phone button picked another bot: its status is not loaded yet.
            currentScope = scopeB
            delegate.startCall()
            advanceUntilIdle()

            assertEquals(listOf(scopeA, scopeB), fetchedScopes)
            assertEquals(VoiceLivePhase.LISTENING, delegate.uiState.value.phase)
            assertTrue(transport.connected)
            delegate.endCall()
        }

    @Test
    fun `delegation submits voice-live prompt, forwards tool notes and reply sentences, and returns to Listening`() =
        runTest {
            val transport = FakeVoiceLiveTransport()
            val submitted = mutableListOf<Triple<String, String?, Long>>()
            val delegate =
                buildDelegate(
                    testScope = this,
                    fetchStatus = { NetworkResult.Success(geminiAvailableStatus()) },
                    transport = transport,
                    submitPrompt = { prompt, ctx, gen ->
                        submitted += Triple(prompt, ctx, gen)
                        VoiceLiveSubmitResult(accepted = true, voiceStopped = false)
                    },
                )

            delegate.refreshStatus(scopeA)
            advanceUntilIdle()
            delegate.startCall()
            advanceUntilIdle()

            val context =
                listOf(
                    LiveTranscriptFragment(LiveSpeaker.USER, "Check Lisbon weather", 100L, 500L),
                )
            transport.handlers!!.onDelegation(
                delegationId = "del-1",
                context = context,
                options =
                    VoiceLiveDelegationOptions(
                        request = "Check Lisbon weather",
                        action = VoiceLiveDelegationAction.ASK,
                    ),
            )
            advanceUntilIdle()

            assertEquals(VoiceLivePhase.THINKING, delegate.uiState.value.phase)
            assertEquals(1, submitted.size)
            assertEquals("Check Lisbon weather", submitted[0].first)
            assertTrue(submitted[0].second!!.contains("User: Check Lisbon weather"))

            // Tool start & progress -> think() + activeToolStatus.
            delegate.onWsEvent(WsEvent.ToolStart(name = "web_search", data = null, sessionId = "s1"))
            assertEquals("Running web_search…", delegate.uiState.value.activeToolStatus)
            assertTrue(transport.thoughtNotes.any { it.second.contains("web_search") })

            delegate.onWsEvent(WsEvent.ToolProgress(name = "web_search", preview = "Fetching Lisbon", sessionId = "s1"))
            assertTrue(transport.thoughtNotes.any { it.second.contains("Fetching Lisbon") })

            // Streaming reply tokens -> sentence ledger emits completed sentence once next begins -> speak().
            delegate.onWsEvent(WsEvent.MessageToken(token = "It is sunny in Lisbon. Expect ", sessionId = "s1"))
            assertEquals(VoiceLivePhase.SPEAKING, delegate.uiState.value.phase)
            assertEquals(listOf("del-1" to "It is sunny in Lisbon."), transport.spokenLines)

            delegate.onWsEvent(
                WsEvent.MessageComplete(
                    text = "It is sunny in Lisbon. Expect 22 degrees.",
                    sessionId = "s1",
                ),
            )
            assertEquals(
                listOf(
                    "del-1" to "It is sunny in Lisbon.",
                    "del-1" to "Expect 22 degrees.",
                ),
                transport.spokenLines,
            )
            assertEquals(VoiceLivePhase.LISTENING, delegate.uiState.value.phase)
            assertNull(delegate.uiState.value.activeToolStatus)
            delegate.endCall()
        }

    @Test
    fun `a hand-off queued behind a running turn still gets its result spoken`() =
        runTest {
            val transport = FakeVoiceLiveTransport()
            val delegate =
                buildDelegate(
                    testScope = this,
                    fetchStatus = { NetworkResult.Success(geminiAvailableStatus()) },
                    transport = transport,
                    submitPrompt = { _, _, _ -> VoiceLiveSubmitResult(accepted = true, voiceStopped = false) },
                )
            delegate.refreshStatus(scopeA)
            advanceUntilIdle()
            delegate.startCall()
            advanceUntilIdle()

            transport.handlers!!.onDelegation(
                "del-1",
                listOf(LiveTranscriptFragment(LiveSpeaker.USER, "What time is it", 100L, 400L)),
                VoiceLiveDelegationOptions(request = "What time is it", action = VoiceLiveDelegationAction.ASK),
            )
            advanceUntilIdle()
            delegate.onWsEvent(WsEvent.ToolStart(name = "terminal", data = null, sessionId = "s1"))

            // The user asks for a second tool while the first turn runs: Hermes queues it.
            transport.handlers!!.onDelegation(
                "del-2",
                listOf(LiveTranscriptFragment(LiveSpeaker.USER, "And my todos", 600L, 900L)),
                VoiceLiveDelegationOptions(request = "And my todos", action = VoiceLiveDelegationAction.ASK),
            )
            advanceUntilIdle()

            delegate.onWsEvent(WsEvent.MessageComplete(text = "It is nine.", sessionId = "s1"))
            assertTrue(transport.spokenLines.contains("del-2" to "It is nine."))
            assertTrue(delegate.uiState.value.phase != VoiceLivePhase.LISTENING)

            // The queued turn's tool result streams in afterwards and must reach the call.
            delegate.onWsEvent(WsEvent.ToolStart(name = "todo", data = null, sessionId = "s1"))
            delegate.onWsEvent(WsEvent.MessageComplete(text = "You have two todos.", sessionId = "s1"))
            assertTrue(transport.spokenLines.contains("del-2" to "You have two todos."))
            assertEquals(VoiceLivePhase.LISTENING, delegate.uiState.value.phase)

            // A third, unqueued tool call in the same call keeps working.
            transport.handlers!!.onDelegation(
                "del-3",
                listOf(LiveTranscriptFragment(LiveSpeaker.USER, "Set an alarm", 1_000L, 1_300L)),
                VoiceLiveDelegationOptions(request = "Set an alarm", action = VoiceLiveDelegationAction.ASK),
            )
            advanceUntilIdle()
            delegate.onWsEvent(WsEvent.MessageComplete(text = "Alarm set for seven.", sessionId = "s1"))
            assertTrue(transport.spokenLines.contains("del-3" to "Alarm set for seven."))
            assertEquals(VoiceLivePhase.LISTENING, delegate.uiState.value.phase)
            delegate.endCall()
        }

    @Test
    fun `cancel forgets queued turns so a late completion is not spoken`() =
        runTest {
            val transport = FakeVoiceLiveTransport()
            val delegate =
                buildDelegate(
                    testScope = this,
                    fetchStatus = { NetworkResult.Success(geminiAvailableStatus()) },
                    transport = transport,
                    submitPrompt = { _, _, _ -> VoiceLiveSubmitResult(accepted = true, voiceStopped = false) },
                )
            delegate.refreshStatus(scopeA)
            advanceUntilIdle()
            delegate.startCall()
            advanceUntilIdle()

            transport.handlers!!.onDelegation(
                "del-1",
                listOf(LiveTranscriptFragment(LiveSpeaker.USER, "Search the web", 100L, 400L)),
                VoiceLiveDelegationOptions(request = "Search the web", action = VoiceLiveDelegationAction.ASK),
            )
            advanceUntilIdle()
            transport.handlers!!.onDelegation(
                "del-1",
                emptyList(),
                VoiceLiveDelegationOptions(action = VoiceLiveDelegationAction.CANCEL),
            )
            advanceUntilIdle()
            delegate.onWsEvent(WsEvent.MessageComplete(text = "Late answer.", sessionId = "s1"))
            assertTrue(transport.spokenLines.isEmpty())
            assertEquals(VoiceLivePhase.LISTENING, delegate.uiState.value.phase)
            delegate.endCall()
        }

    @Test
    fun `voiceStopped result closes call cleanly`() =
        runTest {
            val transport = FakeVoiceLiveTransport()
            val service = FakeServiceController()
            val delegate =
                buildDelegate(
                    testScope = this,
                    fetchStatus = { NetworkResult.Success(geminiAvailableStatus()) },
                    transport = transport,
                    serviceController = service,
                    submitPrompt = { _, _, _ -> VoiceLiveSubmitResult(accepted = true, voiceStopped = true) },
                )

            delegate.refreshStatus(scopeA)
            advanceUntilIdle()
            delegate.startCall()
            advanceUntilIdle()

            transport.handlers!!.onDelegation(
                delegationId = "del-stop",
                context = listOf(LiveTranscriptFragment(LiveSpeaker.USER, "Check logs", 0L, 100L)),
                options = VoiceLiveDelegationOptions(request = "Check logs", action = VoiceLiveDelegationAction.ASK),
            )
            advanceUntilIdle()

            assertEquals(VoiceLivePhase.IDLE, delegate.uiState.value.phase)
            assertTrue(transport.closed)
            assertFalse(service.running)
        }

    @Test
    fun `steer bumps generation, drops queued speech, and ignores superseded tokens`() =
        runTest {
            val transport = FakeVoiceLiveTransport()
            val delegate =
                buildDelegate(
                    testScope = this,
                    fetchStatus = { NetworkResult.Success(geminiAvailableStatus()) },
                    transport = transport,
                )

            delegate.refreshStatus(scopeA)
            advanceUntilIdle()
            delegate.startCall()
            advanceUntilIdle()

            transport.handlers!!.onDelegation(
                delegationId = "del-1",
                context = listOf(LiveTranscriptFragment(LiveSpeaker.USER, "Check Paris", 0L, 100L)),
                options = VoiceLiveDelegationOptions(request = "Check Paris", action = VoiceLiveDelegationAction.ASK),
            )
            advanceUntilIdle()
            val gen1 = delegate.currentDelegationGeneration

            delegate.onWsEvent(
                WsEvent.MessageToken(token = "Paris is rainy. Bring ", sessionId = "s1"),
                generation = gen1,
            )
            assertEquals(1, transport.spokenLines.size)

            // User steers to Rome -> generation bumps, queued speech dropped.
            transport.handlers!!.onDelegation(
                delegationId = "del-1",
                context = listOf(LiveTranscriptFragment(LiveSpeaker.USER, "Check Rome instead", 200L, 400L)),
                options =
                    VoiceLiveDelegationOptions(
                        request = "Check Rome instead",
                        action = VoiceLiveDelegationAction.STEER,
                    ),
            )
            advanceUntilIdle()
            val gen2 = delegate.currentDelegationGeneration
            assertTrue(gen2 > gen1)
            assertTrue(transport.droppedQueuedCount >= 1)

            // Late token from superseded generation gen1 is ignored.
            delegate.onWsEvent(
                WsEvent.MessageToken(token = "Paris stays wet. Carry ", sessionId = "s1"),
                generation = gen1,
            )
            assertEquals(1, transport.spokenLines.size)

            // Token from active generation gen2 is spoken.
            delegate.onWsEvent(
                WsEvent.MessageToken(token = "Rome is sunny. Enjoy ", sessionId = "s1"),
                generation = gen2,
            )
            assertEquals(2, transport.spokenLines.size)
            assertEquals("Rome is sunny.", transport.spokenLines.last().second)
            delegate.endCall()
        }

    @Test
    fun `keep screen on starts off, toggles only during a call, and resets on every call end`() =
        runTest {
            val transport = FakeVoiceLiveTransport()
            val delegate =
                buildDelegate(
                    testScope = this,
                    fetchStatus = { NetworkResult.Success(geminiAvailableStatus()) },
                    transport = transport,
                )

            // Outside a call the toggle does nothing and the default stays off.
            assertFalse(delegate.uiState.value.keepScreenOn)
            delegate.toggleKeepScreenOn()
            assertFalse(delegate.uiState.value.keepScreenOn)

            delegate.refreshStatus(scopeA)
            advanceUntilIdle()
            delegate.startCall()
            advanceUntilIdle()
            assertFalse(delegate.uiState.value.keepScreenOn)
            delegate.toggleKeepScreenOn()
            assertTrue(delegate.uiState.value.keepScreenOn)

            // Hanging up drops the flag with the call state.
            delegate.endCall("user_hangup")
            advanceUntilIdle()
            assertEquals(VoiceLivePhase.IDLE, delegate.uiState.value.phase)
            assertFalse(delegate.uiState.value.keepScreenOn)

            // A stop phrase ends the call the same way.
            delegate.startCall()
            advanceUntilIdle()
            delegate.toggleKeepScreenOn()
            assertTrue(delegate.uiState.value.keepScreenOn)
            delegate.endCall("stop_phrase")
            advanceUntilIdle()
            assertEquals(VoiceLivePhase.IDLE, delegate.uiState.value.phase)
            assertFalse(delegate.uiState.value.keepScreenOn)

            // A fatal transport error tears the call down and resets the flag too.
            delegate.startCall()
            advanceUntilIdle()
            delegate.toggleKeepScreenOn()
            assertTrue(delegate.uiState.value.keepScreenOn)
            transport.handlers!!.onError("Connection lost", fatal = true)
            advanceUntilIdle()
            assertEquals(VoiceLivePhase.ERROR, delegate.uiState.value.phase)
            assertFalse(delegate.uiState.value.keepScreenOn)
        }

    @Test
    fun `audio focus loss and scope switch tear down call and stop foreground service`() =
        runTest {
            val transport = FakeVoiceLiveTransport()
            val service = FakeServiceController()
            val audioPlatform = FakeCallAudioPlatform()
            val delegate =
                buildDelegate(
                    testScope = this,
                    fetchStatus = { NetworkResult.Success(geminiAvailableStatus()) },
                    transport = transport,
                    serviceController = service,
                    audioPlatform = audioPlatform,
                )

            delegate.refreshStatus(scopeA)
            advanceUntilIdle()
            delegate.startCall()
            advanceUntilIdle()
            assertEquals(VoiceLivePhase.LISTENING, delegate.uiState.value.phase)

            // Permanent audio focus loss tears down call cleanly.
            audioPlatform.emitFocusChange(AudioManager.AUDIOFOCUS_LOSS)
            advanceUntilIdle()
            assertEquals(VoiceLivePhase.IDLE, delegate.uiState.value.phase)
            assertTrue(transport.closed)
            assertFalse(service.running)

            // Start again and switch scope -> tears down call cleanly.
            val transport2 = FakeVoiceLiveTransport()
            val delegate2 =
                buildDelegate(
                    testScope = this,
                    fetchStatus = { NetworkResult.Success(geminiAvailableStatus()) },
                    transport = transport2,
                    serviceController = service,
                )
            delegate2.refreshStatus(scopeA)
            advanceUntilIdle()
            delegate2.startCall()
            advanceUntilIdle()
            assertEquals(VoiceLivePhase.LISTENING, delegate2.uiState.value.phase)

            delegate2.onScopeChanged(scopeB)
            advanceUntilIdle()
            assertEquals(VoiceLivePhase.IDLE, delegate2.uiState.value.phase)
            assertTrue(transport2.closed)
            assertFalse(service.running)
        }

    @Test
    fun `final unhandled user speech is persisted once on hangup and delegated speech is not duplicated`() =
        runTest {
            val transport = FakeVoiceLiveTransport()
            val persisted = mutableListOf<String>()
            val delegate =
                buildDelegate(
                    testScope = this,
                    fetchStatus = { NetworkResult.Success(geminiAvailableStatus()) },
                    transport = transport,
                    persistFinalTranscript = { persisted += it },
                )

            delegate.refreshStatus(scopeA)
            advanceUntilIdle()
            delegate.startCall()
            advanceUntilIdle()

            transport.handlers!!.onTranscript(LiveTranscriptFragment(LiveSpeaker.USER, "Remember this", 100L, 500L))
            assertTrue(
                delegate.uiState.value.captions
                    .isNotEmpty(),
            )
            delegate.endCall("user_hangup")
            advanceUntilIdle()
            assertEquals(listOf("Remember this"), persisted)

            // A second endCall must not append the transcript again.
            delegate.endCall("user_hangup")
            advanceUntilIdle()
            assertEquals(listOf("Remember this"), persisted)
        }

    @Test
    fun `delegated speech is not filed again at hangup`() =
        runTest {
            val transport = FakeVoiceLiveTransport()
            val persisted = mutableListOf<String>()
            val delegate =
                buildDelegate(
                    testScope = this,
                    fetchStatus = { NetworkResult.Success(geminiAvailableStatus()) },
                    transport = transport,
                    persistFinalTranscript = { persisted += it },
                )

            delegate.refreshStatus(scopeA)
            advanceUntilIdle()
            delegate.startCall()
            advanceUntilIdle()

            val fragment = LiveTranscriptFragment(LiveSpeaker.USER, "Check Lisbon weather", 100L, 500L)
            transport.handlers!!.onTranscript(fragment)
            transport.handlers!!.onDelegation(
                delegationId = "del-1",
                context = listOf(fragment),
                options =
                    VoiceLiveDelegationOptions(
                        request = "Check Lisbon weather",
                        action = VoiceLiveDelegationAction.ASK,
                    ),
            )
            advanceUntilIdle()
            delegate.endCall("user_hangup")
            advanceUntilIdle()
            assertTrue(persisted.isEmpty())
        }

    @Test
    fun `empty transcript, aborted calls and stop phrases produce no persisted message`() =
        runTest {
            val transport = FakeVoiceLiveTransport()
            val persisted = mutableListOf<String>()
            val delegate =
                buildDelegate(
                    testScope = this,
                    fetchStatus = { NetworkResult.Success(geminiAvailableStatus()) },
                    transport = transport,
                    persistFinalTranscript = { persisted += it },
                )

            delegate.refreshStatus(scopeA)
            advanceUntilIdle()
            delegate.startCall()
            advanceUntilIdle()
            delegate.endCall("user_hangup")
            advanceUntilIdle()
            assertTrue(persisted.isEmpty())

            // Audio focus loss aborts the call: partial speech must not become a chat message.
            delegate.startCall()
            advanceUntilIdle()
            transport.handlers!!.onTranscript(LiveTranscriptFragment(LiveSpeaker.USER, "Half sentence", 100L, 500L))
            delegate.endCall("audio_focus_lost")
            advanceUntilIdle()
            assertTrue(persisted.isEmpty())

            // A stop phrase only ends the call; it is not chat content.
            delegate.startCall()
            advanceUntilIdle()
            transport.handlers!!.onTranscript(LiveTranscriptFragment(LiveSpeaker.USER, "Goodbye", 100L, 500L))
            delegate.endCall("stop_phrase")
            advanceUntilIdle()
            assertTrue(persisted.isEmpty())
        }

    @Test
    fun `clean remote close still files the final spoken text`() =
        runTest {
            val transport = FakeVoiceLiveTransport()
            val persisted = mutableListOf<String>()
            val delegate =
                buildDelegate(
                    testScope = this,
                    fetchStatus = { NetworkResult.Success(geminiAvailableStatus()) },
                    transport = transport,
                    persistFinalTranscript = { persisted += it },
                )

            delegate.refreshStatus(scopeA)
            advanceUntilIdle()
            delegate.startCall()
            advanceUntilIdle()
            transport.handlers!!.onTranscript(LiveTranscriptFragment(LiveSpeaker.USER, "Save this note", 100L, 500L))
            transport.handlers!!.onClosed("done", usageSeconds = null)
            advanceUntilIdle()
            assertEquals(listOf("Save this note"), persisted)
            assertEquals(VoiceLivePhase.IDLE, delegate.uiState.value.phase)
        }

    @Test
    fun `gpt-live call that loses its connection shows an error instead of vanishing`() =
        runTest {
            val transport = FakeVoiceLiveTransport()
            val service = FakeServiceController()
            val persisted = mutableListOf<String>()
            val delegate =
                buildDelegate(
                    testScope = this,
                    fetchStatus = {
                        NetworkResult.Success(
                            VoiceLiveStatusResponse(
                                ok = true,
                                mode = "gpt-live",
                                selected = "gpt-live",
                                available = true,
                                // The ChatGPT sign-in reports no voice (vendor default); the call must still start.
                                engines =
                                    mapOf(
                                        "gpt-live" to
                                            LiveEngineStatus(
                                                available = true,
                                                model = "gpt-live-1.1-codex",
                                                voice = "",
                                            ),
                                    ),
                            ),
                        )
                    },
                    transport = transport,
                    serviceController = service,
                    persistFinalTranscript = { persisted += it },
                )

            delegate.refreshStatus(scopeA)
            advanceUntilIdle()
            delegate.startCall()
            advanceUntilIdle()
            assertEquals(VoiceLivePhase.LISTENING, delegate.uiState.value.phase)
            assertEquals(VoiceLiveMode.GPT_LIVE, delegate.uiState.value.engine)

            transport.handlers!!.onTranscript(LiveTranscriptFragment(LiveSpeaker.USER, "Save this note", 100L, 500L))
            transport.handlers!!.onClosed("connection_lost", usageSeconds = null)
            advanceUntilIdle()

            assertEquals(VoiceLivePhase.ERROR, delegate.uiState.value.phase)
            assertTrue(
                delegate.uiState.value.errorMessage!!
                    .contains("connection was lost"),
            )
            assertFalse(delegate.uiState.value.isActive)
            assertFalse(service.running)
            assertEquals(listOf("Save this note"), persisted)
        }

    @Test
    fun `a delegation without any words asks the voice to say so instead of dropping it`() =
        runTest {
            val transport = FakeVoiceLiveTransport()
            val submitted = mutableListOf<String>()
            val delegate =
                buildDelegate(
                    testScope = this,
                    fetchStatus = { NetworkResult.Success(geminiAvailableStatus()) },
                    transport = transport,
                    submitPrompt = { prompt, _, _ ->
                        submitted += prompt
                        VoiceLiveSubmitResult(accepted = true)
                    },
                )

            delegate.refreshStatus(scopeA)
            advanceUntilIdle()
            delegate.startCall()
            advanceUntilIdle()

            transport.handlers!!.onDelegation(
                delegationId = "del-empty",
                context = emptyList(),
                options = null,
            )
            advanceUntilIdle()

            // Nothing is submitted, but the model is told to admit it and the user sees why.
            assertTrue(submitted.isEmpty())
            assertEquals(1, transport.instructions.size)
            assertTrue(transport.instructions.single().contains("did not reach the agent"))
            assertEquals("Voice request did not reach Hermes — say it once more.", delegate.uiState.value.errorMessage)
            assertEquals(VoiceLivePhase.LISTENING, delegate.uiState.value.phase)

            delegate.dismissError()
            assertNull(delegate.uiState.value.errorMessage)
            assertEquals(VoiceLivePhase.LISTENING, delegate.uiState.value.phase)
            delegate.endCall()
        }

    @Test
    fun `a reaction or status question while a task runs never becomes a turn but a correction does`() =
        runTest {
            val transport = FakeVoiceLiveTransport()
            val submitted = mutableListOf<String>()
            val delegate = startedGptCall(this, transport, submitted)
            val first = LiveTranscriptFragment(LiveSpeaker.USER, "Compare Paris and Lisbon", 0L, 100L)
            transport.handlers!!.onDelegation("del-1", listOf(first), null)
            advanceUntilIdle()
            val dropped = transport.droppedQueuedCount

            for ((index, words) in listOf("Danke!", "Wie weit bist du?").withIndex()) {
                val said = LiveTranscriptFragment(LiveSpeaker.USER, words, 200L + index, 300L + index)
                transport.handlers!!.onDelegation("del-1", listOf(first, said), asideOf(words))
            }
            advanceUntilIdle()
            assertEquals(listOf("Compare Paris and Lisbon"), submitted)
            assertEquals(dropped, transport.droppedQueuedCount)

            val change = LiveTranscriptFragment(LiveSpeaker.USER, "Actually swap Paris for Rome", 400L, 500L)
            transport.handlers!!.onDelegation("del-1", listOf(first, change), asideOf(change.text))
            advanceUntilIdle()
            assertEquals(listOf("Compare Paris and Lisbon", "Actually swap Paris for Rome"), submitted)
            delegate.endCall()
        }

    @Test
    fun `a late hand-off for recovered words joins the running turn and carries its result`() =
        runTest {
            val transport = FakeVoiceLiveTransport()
            val submitted = mutableListOf<String>()
            val delegate = startedGptCall(this, transport, submitted)
            val said = LiveTranscriptFragment(LiveSpeaker.USER, "Check the tea prices", 0L, 100L)
            transport.handlers!!.onDelegation("recovered_1", listOf(said), null)
            transport.handlers!!.onDelegation("del-late", listOf(said), null)
            advanceUntilIdle()

            assertEquals(listOf("Check the tea prices"), submitted)
            assertTrue(transport.instructions.isEmpty())
            assertNull(delegate.uiState.value.errorMessage)

            delegate.onWsEvent(WsEvent.MessageComplete("Sencha costs twelve euros.", "s1"))
            assertTrue(transport.spokenLines.isNotEmpty())
            assertTrue(transport.spokenLines.all { it.first == "del-late" })
            assertEquals(listOf("del-late"), transport.finished)

            // Only that one hand-off joins: the next empty one was really not heard.
            transport.handlers!!.onDelegation("del-lost", listOf(said), null)
            assertEquals(1, transport.instructions.size)
            delegate.endCall()
        }

    private fun asideOf(request: String) =
        VoiceLiveDelegationOptions(request = request, action = VoiceLiveDelegationAction.ASIDE)

    private suspend fun startedGptCall(
        testScope: TestScope,
        transport: FakeVoiceLiveTransport,
        submitted: MutableList<String>,
    ): ChatVoiceLiveDelegate {
        val delegate =
            buildDelegate(
                testScope = testScope,
                fetchStatus = { NetworkResult.Success(geminiAvailableStatus()) },
                transport = transport,
                submitPrompt = { prompt, _, _ ->
                    submitted += prompt
                    VoiceLiveSubmitResult(accepted = true)
                },
            )
        delegate.refreshStatus(scopeA)
        testScope.advanceUntilIdle()
        delegate.startCall()
        testScope.advanceUntilIdle()
        return delegate
    }

    private fun geminiAvailableStatus(): VoiceLiveStatusResponse =
        VoiceLiveStatusResponse(
            ok = true,
            mode = "gemini-live",
            selected = "gemini-live",
            available = true,
            engines =
                mapOf(
                    "gemini-live" to LiveEngineStatus(available = true, model = "gemini-3.1", voice = "Kore"),
                ),
        )

    @Test
    fun `a rejected delegation is said out loud and shown, not dropped silently`() =
        runTest {
            val transport = FakeVoiceLiveTransport()
            val delegate =
                buildDelegate(
                    testScope = this,
                    fetchStatus = { NetworkResult.Success(geminiAvailableStatus()) },
                    transport = transport,
                    submitPrompt = { _, _, _ ->
                        VoiceLiveSubmitResult(accepted = false, reason = "no_session", notice = "not sent")
                    },
                )
            delegate.refreshStatus(scopeA)
            advanceUntilIdle()
            delegate.startCall()
            advanceUntilIdle()

            transport.handlers!!.onDelegation(
                "item_1",
                listOf(LiveTranscriptFragment(LiveSpeaker.USER, "please check the weather for tomorrow", 0L, 1_000L)),
                null,
            )
            advanceUntilIdle()

            assertEquals(1, transport.instructions.size)
            assertEquals(listOf("item_1"), transport.finished)
            assertEquals("not sent", delegate.uiState.value.errorMessage)
            assertEquals(VoiceLivePhase.LISTENING, delegate.uiState.value.phase)
            delegate.endCall()
        }

    @Test
    fun `an unconfirmed delegation never asks the user to repeat it`() =
        runTest {
            val transport = FakeVoiceLiveTransport()
            val delegate =
                buildDelegate(
                    testScope = this,
                    fetchStatus = { NetworkResult.Success(geminiAvailableStatus()) },
                    transport = transport,
                    submitPrompt = { _, _, _ ->
                        VoiceLiveSubmitResult(
                            accepted = false,
                            reason = "no_ack",
                            notice = "unconfirmed",
                            unconfirmed = true,
                        )
                    },
                )
            delegate.refreshStatus(scopeA)
            advanceUntilIdle()
            delegate.startCall()
            advanceUntilIdle()

            transport.handlers!!.onDelegation(
                "item_1",
                listOf(LiveTranscriptFragment(LiveSpeaker.USER, "please send the mail to Alex", 0L, 1_000L)),
                null,
            )
            advanceUntilIdle()

            val instruction = transport.instructions.single()
            assertTrue(instruction.contains("may still run"))
            assertTrue(instruction.contains("do not ask the user to repeat it"))
            assertFalse(instruction.contains("try again"))
            assertEquals("unconfirmed", delegate.uiState.value.errorMessage)
            delegate.endCall()
        }

    @Test
    fun `voice pick switches the running call and transcript toggle only touches the UI state`() =
        runTest {
            val transport = FakeVoiceLiveTransport()
            val delegate =
                buildDelegate(
                    testScope = this,
                    fetchStatus = { NetworkResult.Success(geminiAvailableStatus()) },
                    transport = transport,
                )

            delegate.refreshStatus(scopeA)
            advanceUntilIdle()
            delegate.startCall()
            advanceUntilIdle()
            assertEquals("Kore", delegate.uiState.value.voice)

            // A voice from the live route's Gemini list applies to the running call.
            delegate.setVoice("Puck")
            advanceUntilIdle()
            assertEquals(listOf("Puck"), transport.voiceChanges)
            assertEquals("Puck", delegate.uiState.value.voice)

            // A word outside the provider list is not a voice and is ignored.
            delegate.setVoice("Warm")
            advanceUntilIdle()
            assertEquals(listOf("Puck"), transport.voiceChanges)
            assertEquals("Puck", delegate.uiState.value.voice)

            // Transcript toggle is display-only: the call and its transport stay untouched.
            assertTrue(delegate.uiState.value.showTranscript)
            delegate.setTranscriptVisible(false)
            advanceUntilIdle()
            assertFalse(delegate.uiState.value.showTranscript)
            assertEquals(VoiceLivePhase.LISTENING, delegate.uiState.value.phase)
            assertFalse(transport.closed)
            delegate.endCall()
        }

    @Test
    fun `gpt-live running call ignores voice choices`() =
        runTest {
            val transport = FakeVoiceLiveTransport()
            val status =
                VoiceLiveStatusResponse(
                    ok = true,
                    mode = "gpt-live",
                    selected = "gpt-live",
                    available = true,
                    engines =
                        mapOf(
                            "gpt-live" to
                                LiveEngineStatus(available = true, model = "gpt-live-1.1", voice = "alloy"),
                        ),
                )
            val delegate =
                buildDelegate(
                    testScope = this,
                    fetchStatus = { NetworkResult.Success(status) },
                    transport = transport,
                )

            delegate.refreshStatus(scopeA)
            advanceUntilIdle()
            delegate.startCall()
            advanceUntilIdle()

            delegate.setVoice("Puck")
            advanceUntilIdle()
            assertTrue(transport.voiceChanges.isEmpty())
            assertEquals("alloy", delegate.uiState.value.voice)
            delegate.endCall()
        }

    private fun buildDelegate(
        testScope: TestScope,
        fetchStatus: suspend (DataScope) -> NetworkResult<VoiceLiveStatusResponse>,
        grantCache: VoiceLiveGrantCache =
            VoiceLiveGrantCache(
                mint = { engine, _, _ ->
                    NetworkResult.Success(VoiceLiveSessionResponse(ok = true, engine = engine.wire, token = "t"))
                },
            ),
        transport: FakeVoiceLiveTransport = FakeVoiceLiveTransport(),
        serviceController: FakeServiceController = FakeServiceController(),
        audioPlatform: FakeCallAudioPlatform = FakeCallAudioPlatform(),
        history: List<VoiceLiveHistoryMessage> = emptyList(),
        submitPrompt: suspend (String, String?, Long) -> VoiceLiveSubmitResult = { _, _, _ ->
            VoiceLiveSubmitResult(accepted = true)
        },
        persistFinalTranscript: suspend (String) -> Unit = {},
        scopeProvider: () -> DataScope? = { scopeA },
    ): ChatVoiceLiveDelegate =
        ChatVoiceLiveDelegate(
            fetchStatus = fetchStatus,
            grantCache = grantCache,
            transportFactory =
                VoiceLiveTransportFactory { _, _, handlers, _ ->
                    transport.handlers = handlers
                    transport
                },
            audioRouterFactory = { onFocusLost -> CallAudioRouter(audioPlatform, onFocusLost) },
            serviceController = serviceController,
            scopeProvider = scopeProvider,
            historyProvider = { history },
            submitDelegatedPrompt = submitPrompt,
            persistFinalTranscript = persistFinalTranscript,
            coroutineScope = testScope,
            enableElapsedTicker = false,
        )

    private class FakeVoiceLiveTransport : VoiceLiveTransport {
        var handlers: VoiceLiveHandlers? = null
        var startedHistory: List<VoiceLiveHistoryMessage>? = null
        val thoughtNotes = mutableListOf<Pair<String?, String>>()
        val spokenLines = mutableListOf<Pair<String?, String>>()
        val instructions = mutableListOf<String>()
        val finished = mutableListOf<String>()
        val voiceChanges = mutableListOf<String>()
        var droppedQueuedCount = 0
        var closed = false
        override var connected: Boolean = false
        override var sessionId: String? = "fake-session"
        override var activeDelegationId: String? = null

        override suspend fun start(history: List<VoiceLiveHistoryMessage>) {
            startedHistory = history
            connected = true
        }

        override fun think(
            delegationId: String?,
            content: String,
        ) {
            thoughtNotes += delegationId to content
        }

        override fun speak(
            delegationId: String?,
            content: String,
        ) {
            spokenLines += delegationId to content
        }

        override fun progress(
            delegationId: String?,
            note: String?,
        ) {}

        override fun wrapUp(
            delegationId: String?,
            fullAnswer: String,
            remainingItems: Int,
        ) {}

        override fun instruct(content: String) {
            instructions += content
        }

        override fun delegationFinished(delegationId: String) {
            finished += delegationId
        }

        override fun setMuted(muted: Boolean) {}

        override fun setVoice(voice: String) {
            voiceChanges += voice
        }

        override fun dropQueuedSpeech() {
            droppedQueuedCount += 1
        }

        override fun contextWindow(): List<LiveTranscriptFragment> = emptyList()

        override fun close() {
            connected = false
            closed = true
        }
    }

    private class FakeServiceController : VoiceLiveCallServiceController {
        var startCalls = 0
        var running = false

        override fun start(
            engineLabel: String,
            isMuted: Boolean,
        ): Boolean {
            startCalls += 1
            running = true
            return true
        }

        override fun update(
            engineLabel: String,
            isMuted: Boolean,
        ) {}

        override fun stop() {
            running = false
        }
    }

    private class FakeCallAudioPlatform : CallAudioPlatform {
        private var audioMode: Int = AudioManager.MODE_NORMAL
        private var active: CallAudioRoute = CallAudioRoute.EARPIECE
        private var focusListener: ((Int) -> Unit)? = null

        override fun currentMode(): Int = audioMode

        override fun setMode(mode: Int) {
            audioMode = mode
        }

        override fun requestFocus(
            gain: Int,
            listener: (Int) -> Unit,
        ): Int {
            focusListener = listener
            return AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        }

        override fun abandonFocus() {
            focusListener = null
        }

        override fun availableRoutes(): Set<CallAudioRoute> = setOf(CallAudioRoute.EARPIECE, CallAudioRoute.SPEAKER)

        override fun activeRoute(): CallAudioRoute = active

        override fun selectRoute(route: CallAudioRoute): Boolean {
            active = route
            return true
        }

        override fun clearRoute() {
            active = CallAudioRoute.EARPIECE
        }

        fun emitFocusChange(change: Int) {
            focusListener?.invoke(change)
        }
    }
}
