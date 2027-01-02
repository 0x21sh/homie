package com.m57.hermescontrol.data.config

import com.m57.hermescontrol.data.model.BusySendMode
import com.m57.hermescontrol.data.model.PinnedModel
import com.m57.hermescontrol.data.model.TtsMode
import com.m57.hermescontrol.data.model.VoiceInputMode
import com.m57.hermescontrol.theme.AppFont
import com.m57.hermescontrol.theme.ChatBubbleStyle
import com.m57.hermescontrol.theme.DEFAULT_CHAT_FONT_SCALE
import com.m57.hermescontrol.theme.ThemePreference
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable

@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class ServerStoreState(
    /** Legacy host and port retained for one-time migration. */
    val host: String = "127.0.0.1",
    val port: Int = 9119,
    val baseUrl: String? = null,
    val autoReconnect: Boolean = true,
    val restoreLastSession: Boolean = false,
    val lastOpenedSessionIds: Map<String, String> = emptyMap(),
    val themePreference: ThemePreference = ThemePreference.SYSTEM,
    val connectionProfiles: List<ConnectionProfile> = emptyList(),
    val selectedProfileId: String? = null,
    val profileModelReasoning: Map<String, Map<String, String>> = emptyMap(),
    val pinnedModels: List<PinnedModel> = emptyList(),
    // Show providers without configured credentials in the model catalog (model.options).
    val showUnconfiguredProviders: Boolean = false,
    val wsAuthParam: String = "token",
    val typingEffectEnabled: Boolean = true,
    val promptSuggestionsEnabled: Boolean = true,
    // Guide at the next safe point (session.steer): a message sent while the agent works
    // joins the running turn instead of waiting in the local queue.
    val busySendMode: BusySendMode = BusySendMode.GUIDE,
    val voiceInputMode: VoiceInputMode = VoiceInputMode.GATEWAY,
    val ttsMode: TtsMode = TtsMode.GATEWAY,
    val autoSpeakReplies: Boolean = false,
    val typingEffectDelayMs: Int = 30,
    // Comfort defaults: larger chat text, grouped tool calls, compact activity.
    // Always written, so a later change of the default cannot alter a stored choice.
    @EncodeDefault val chatFontScale: Float = DEFAULT_CHAT_FONT_SCALE,
    // App-wide font family id (see theme/AppFont); unknown ids fall back to AppFont.DEFAULT.
    @EncodeDefault val appFontId: String = AppFont.DEFAULT.id,
    // Two-finger pinch on the transcript steps through the same text-size
    // presets as Settings → Chat. Opt-in: off by default.
    val chatPinchZoomEnabled: Boolean = false,
    // Short, firm vibration on taps, long presses and the back gesture. On by default.
    val hapticFeedbackEnabled: Boolean = true,
    // Follow device rotation. Off (default) locks the activity to portrait.
    val autoRotateScreenEnabled: Boolean = false,
    val messageStatsEnabled: Boolean = false,
    val showUserMessageTokens: Boolean = true,
    val showAssistantMessageTokens: Boolean = true,
    val showTokensPerSecond: Boolean = true,
    val showModelProvider: Boolean = false,
    val groupReasoningSteps: Boolean = true,
    val groupConsecutiveTools: Boolean = true,
    // Fork (homie): all tool outputs of an agent turn collapse into one expandable line.
    val groupToolOutputs: Boolean = false,
    val compactChatActivity: Boolean = true,
    val autoSendDictation: Boolean = false,
    val keepConnectedInBackground: Boolean = false,
    // Notify when a non-cron session finishes while the app is backgrounded.
    // Needs a live background connection, so it implies the keep-connected lease.
    val notifySessionCompletions: Boolean = false,
    // Notify when a scheduled cron job finishes while the app is backgrounded.
    // Independent opt-in (default off) so frequent sentinel jobs do not spam
    // session-completion alerts. Also implies the keep-connected lease.
    val notifyCronCompletions: Boolean = false,
    val cronNotificationRevision: String = "initial",
    val notifyCronAcrossConnections: Boolean = false,
    // Notify when Kanban tasks finish or need attention while the app is
    // backgrounded. Opt-in (default off) so fresh setups do not hold a live
    // background WebSocket open unexpectedly. Always written, so existing
    // installs written before the default changed keep their stored choice.
    @EncodeDefault val notifyKanbanAlerts: Boolean = false,
    // App display language. "system" = follow device locale; otherwise a BCP-47
    // language code such as "en" or "ko". Applied via ContextWrapper in MainActivity.
    val appLanguage: String = "system",
    // Local on-device hidden profile names (filtered out from list views unless revealed).
    val hiddenProfiles: List<String> = emptyList(),
    // Fork (homie): bots pinned to the top of the home list via the long-press menu.
    val pinnedProfiles: List<String> = emptyList(),
    // App version the silent update check (issue #867) last completed for.
    // Null / mismatched with BuildConfig.VERSION_NAME → the About tab runs
    // its one-time check again (re-check on app version bump).
    val updateCheckDoneForVersion: String? = null,
    // Latest release tag the silent check (issue #890) last saw. Persisted so
    // a dismissed chat banner can return on a later launch without re-pinging
    // GitHub (the once-per-version guard skips the check by then).
    val lastKnownLatestTag: String? = null,
    // Timestamp (epoch millis) of the last successful background release check.
    val lastUpdateCheckTimestamp: Long = 0L,
    // Tag the user explicitly dismissed from the update banner / dialog (e.g. "v1.24.2").
    val dismissedUpdateTag: String? = null,
    // App version whose post-update "What's new" dialog was already handled.
    val lastSeenVersion: String? = null,
    val chatBubbleStyle: ChatBubbleStyle = ChatBubbleStyle.SOLID,
    // Local per-bot notification mute deadlines (epoch millis), keyed by DataScope persistent key.
    // Expiry is evaluated on read, so a mute automatically ends across restarts without a timer.
    val botNotificationMuteUntil: Map<String, Long> = emptyMap(),
)
