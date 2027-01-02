package com.m57.hermescontrol.ui.chat

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarVisuals
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.m57.hermescontrol.BotSettingsKey
import com.m57.hermescontrol.BotSettingsPage
import com.m57.hermescontrol.BuildConfig
import com.m57.hermescontrol.ExternalActivityLifecycleGuard
import com.m57.hermescontrol.GroupListKey
import com.m57.hermescontrol.HistoryScreen
import com.m57.hermescontrol.NavigationController
import com.m57.hermescontrol.PendingChatNavigation
import com.m57.hermescontrol.R
import com.m57.hermescontrol.SettingsConnection
import com.m57.hermescontrol.applock.AlertDialog
import com.m57.hermescontrol.applock.LocalAppLockController
import com.m57.hermescontrol.data.local.AgentDisplayName
import com.m57.hermescontrol.data.local.AuthManager
import com.m57.hermescontrol.data.local.ComposerKeyboardBehavior
import com.m57.hermescontrol.data.local.ContextRowDisplay
import com.m57.hermescontrol.data.local.shouldCollapseKeyboardAfterSend
import com.m57.hermescontrol.data.local.shouldCollapseKeyboardAfterVoiceNoteSend
import com.m57.hermescontrol.data.model.Attachment
import com.m57.hermescontrol.data.model.AttachmentSource
import com.m57.hermescontrol.data.model.reasoningSupport
import com.m57.hermescontrol.data.session.ActiveSessionHolder
import com.m57.hermescontrol.data.session.ChatReadCursorStore
import com.m57.hermescontrol.data.session.PinnedMessageStore
import com.m57.hermescontrol.data.session.SessionReadMarker
import com.m57.hermescontrol.data.ws.ConnectionStatus
import com.m57.hermescontrol.data.ws.HermesWsClient
import com.m57.hermescontrol.launchExternalActivityWithLease
import com.m57.hermescontrol.share.ShareInbox
import com.m57.hermescontrol.theme.AppDesign
import com.m57.hermescontrol.theme.LocalAppDesign
import com.m57.hermescontrol.theme.LocalBotBubbleColor
import com.m57.hermescontrol.theme.LocalChatFontScale
import com.m57.hermescontrol.theme.LocalHermesStatusColors
import com.m57.hermescontrol.theme.chatFontScaleForIndex
import com.m57.hermescontrol.theme.chatFontScaleIndex
import com.m57.hermescontrol.ui.bots.BotsViewModel
import com.m57.hermescontrol.ui.bots.botAccentColor
import com.m57.hermescontrol.ui.bots.connectionOwner
import com.m57.hermescontrol.ui.chat.artifacts.ArtifactModel
import com.m57.hermescontrol.ui.chat.artifacts.ArtifactPreviewDialog
import com.m57.hermescontrol.ui.chat.components.ChatAppUpdateSection
import com.m57.hermescontrol.ui.chat.components.ChatConnectionBanner
import com.m57.hermescontrol.ui.chat.components.ChatFooterRow
import com.m57.hermescontrol.ui.chat.components.ChatHistoryWindowBanner
import com.m57.hermescontrol.ui.chat.components.ChatInputBar
import com.m57.hermescontrol.ui.chat.components.ChatLifecycleEffects
import com.m57.hermescontrol.ui.chat.components.ChatLoadingOverlay
import com.m57.hermescontrol.ui.chat.components.ChatResumeErrorOverlay
import com.m57.hermescontrol.ui.chat.components.ChatScrollToBottomFab
import com.m57.hermescontrol.ui.chat.components.ChatSessionActions
import com.m57.hermescontrol.ui.chat.components.ChatSessionDirectAction
import com.m57.hermescontrol.ui.chat.components.ChatTimelineSheet
import com.m57.hermescontrol.ui.chat.components.ConnectionQuickSwitcherSheet
import com.m57.hermescontrol.ui.chat.components.ConnectionSetupSheet
import com.m57.hermescontrol.ui.chat.components.ContextDetailSheet
import com.m57.hermescontrol.ui.chat.components.ContextUsageChip
import com.m57.hermescontrol.ui.chat.components.LocalMessageMenuActions
import com.m57.hermescontrol.ui.chat.components.MediaViewerDialog
import com.m57.hermescontrol.ui.chat.components.MessageMenuActions
import com.m57.hermescontrol.ui.chat.components.PendingSendRecovery
import com.m57.hermescontrol.ui.chat.components.PinnedMessagesBanner
import com.m57.hermescontrol.ui.chat.components.PinnedMessagesSheet
import com.m57.hermescontrol.ui.chat.components.ProjectBadge
import com.m57.hermescontrol.ui.chat.components.ProjectPickerChip
import com.m57.hermescontrol.ui.chat.components.ProjectPickerSheet
import com.m57.hermescontrol.ui.chat.components.ProviderUsageChip
import com.m57.hermescontrol.ui.chat.components.ReactionHeartsOverlay
import com.m57.hermescontrol.ui.chat.components.ReloginDialog
import com.m57.hermescontrol.ui.chat.components.ReplyErrorCard
import com.m57.hermescontrol.ui.chat.components.SearchBarRow
import com.m57.hermescontrol.ui.chat.components.SessionControlSheet
import com.m57.hermescontrol.ui.chat.components.SessionControlStrip
import com.m57.hermescontrol.ui.chat.components.SessionIntegrationsSheet
import com.m57.hermescontrol.ui.chat.components.SideQuestionSheet
import com.m57.hermescontrol.ui.chat.components.SpeechRequest
import com.m57.hermescontrol.ui.chat.components.SpeechText
import com.m57.hermescontrol.ui.chat.components.SubagentInspectionSheet
import com.m57.hermescontrol.ui.chat.components.TaskProgressChip
import com.m57.hermescontrol.ui.chat.components.VoiceCallLog
import com.m57.hermescontrol.ui.chat.components.VoiceLiveFloatingPill
import com.m57.hermescontrol.ui.chat.components.VoiceLiveSheet
import com.m57.hermescontrol.ui.chat.components.appendSharedComposerDraft
import com.m57.hermescontrol.ui.chat.components.appendSpeechComposerDraft
import com.m57.hermescontrol.ui.chat.components.dictationTargetKey
import com.m57.hermescontrol.ui.chat.components.isUnreadCandidate
import com.m57.hermescontrol.ui.chat.components.pinchToChatFontScale
import com.m57.hermescontrol.ui.chat.components.rememberChatImagePaste
import com.m57.hermescontrol.ui.chat.components.rememberChatMediaLaunchers
import com.m57.hermescontrol.ui.chat.components.rememberChatScrollController
import com.m57.hermescontrol.ui.chat.components.rememberChatSpeech
import com.m57.hermescontrol.ui.chat.components.rememberChatTimelineListState
import com.m57.hermescontrol.ui.chat.components.rememberChatUnreadResume
import com.m57.hermescontrol.ui.chat.components.rememberPersistentComposerDraft
import com.m57.hermescontrol.ui.chat.components.replaceComposerDraft
import com.m57.hermescontrol.ui.chat.components.restoreRejectedComposerDraft
import com.m57.hermescontrol.ui.chat.components.shouldShowLiveCallButton
import com.m57.hermescontrol.ui.chat.components.shouldShowProgressChip
import com.m57.hermescontrol.ui.chat.components.tailContentKey
import com.m57.hermescontrol.ui.chat.components.withVoiceCallEntries
import com.m57.hermescontrol.ui.chat.fullbleed.BotSenderLook
import com.m57.hermescontrol.ui.chat.fullbleed.FullBleedChatList
import com.m57.hermescontrol.ui.chat.fullbleed.LocalBotSenderLook
import com.m57.hermescontrol.ui.chat.fullbleed.TranscriptActions
import com.m57.hermescontrol.ui.chat.knownRowId
import com.m57.hermescontrol.ui.chat.orbit.ChatHeaderPillForDesign
import com.m57.hermescontrol.ui.chat.orbit.LocalOrbitChatAuthor
import com.m57.hermescontrol.ui.chat.orbit.OrbitChatAuthor
import com.m57.hermescontrol.ui.chat.orbit.OrbitLiveCall
import com.m57.hermescontrol.ui.chat.orbit.OrbitLiveVoiceDock
import com.m57.hermescontrol.ui.common.ActionProgressDialog
import com.m57.hermescontrol.ui.common.AutoScrollingTitleText
import com.m57.hermescontrol.ui.common.BotAvatar
import com.m57.hermescontrol.ui.common.CredentialWarningBanner
import com.m57.hermescontrol.ui.common.FloatingCircleButton
import com.m57.hermescontrol.ui.common.HermesScaffold
import com.m57.hermescontrol.ui.common.HermesUpdateConfirmationDialog
import com.m57.hermescontrol.ui.common.NavIcon
import com.m57.hermescontrol.ui.common.ReadableContentMaxWidth
import com.m57.hermescontrol.ui.common.resolvedBotAvatar
import com.m57.hermescontrol.ui.model.components.ModelPickerDialog
import com.m57.hermescontrol.ui.settings.SettingsViewModel
import com.m57.hermescontrol.util.ConnectorUrlValidator
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.m57.hermescontrol.ui.common.ExpressiveButton as Button
import com.m57.hermescontrol.ui.common.ExpressiveLinearProgressIndicator as LinearProgressIndicator
import com.m57.hermescontrol.ui.common.ExpressiveTextButton as TextButton

private const val SESSION_SYNC_INTERVAL_MS = 30_000L

/** Desktop-parity cadence for `process.list` polling (issue #1503). */
private const val BACKGROUND_PROCESS_POLL_MS = 5_000L

internal fun acceptedSaveDestination(
    resultCode: Int,
    destination: Uri?,
): Uri? = destination.takeIf { resultCode == Activity.RESULT_OK }

internal fun canStartAttachmentSave(
    pendingSavePath: String?,
    savingAttachmentPath: String?,
): Boolean = pendingSavePath == null && savingAttachmentPath == null

/**
 * Chat screen — the primary conversation surface of Hermes Control.
 *
 * This file is a thin compositor that delegates all UI rendering to focused
 * composable components under `ui/chat/components/`. See issue #621 for the
 * rationale behind the split and the full file→content mapping.
 *
 * The original 2,267-line god file was split into 11 single-purpose files;
 * this entry point handles only state hoisting, scaffold wiring, and the
 * remembered launchers that need to be activity-scoped.
 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    modifier: Modifier = Modifier,
    sessionId: String? = null,
    onBack: (() -> Unit)? = null,
    viewModel: ChatViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val streamingState by viewModel.streamingState.collectAsStateWithLifecycle()
    val timelineState by viewModel.timelineState.collectAsStateWithLifecycle()
    val transcriptState by viewModel.transcriptState.collectAsStateWithLifecycle()
    val credentialWarning by HermesWsClient.credentialWarning.collectAsStateWithLifecycle()
    val connectorsViewModel: ChatConnectorsViewModel = viewModel()
    val connectorsState by connectorsViewModel.uiState.collectAsStateWithLifecycle()
    val actionProgressState by viewModel.serverUpdate.progress.state
        .collectAsStateWithLifecycle()
    val updateConfirmation by viewModel.serverUpdate.confirmation.collectAsStateWithLifecycle()
    val connectionOperationState by viewModel.connectionOperationState.collectAsStateWithLifecycle()
    val sessionControlState by viewModel.sessionControlState.collectAsStateWithLifecycle()
    val settingsViewModel: SettingsViewModel = viewModel()
    val settingsState by settingsViewModel.uiState.collectAsStateWithLifecycle()
    // Snapshot-backed search state — read directly so only the scopes that
    // read its fields recompose on search changes (bar, matched bubbles).
    val searchState = viewModel.searchState
    val localeTag = LocalConfiguration.current.locales.toLanguageTags()
    LaunchedEffect(localeTag) { viewModel.onLocaleObserved(localeTag) }
    val displayedMessages = transcriptState.messages
    val lifecycleOwner = LocalLifecycleOwner.current
    val context = LocalContext.current
    val resources = LocalResources.current
    val focusManager = LocalFocusManager.current
    val softwareKeyboard = LocalSoftwareKeyboardController.current

    DisposableEffect(viewModel) {
        onDispose { viewModel.clearQuoteNavigation() }
    }

    DisposableEffect(lifecycleOwner) {
        val observer =
            LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> {
                        connectorsViewModel.browserPaused()
                        viewModel.connectionBrowserPaused()
                        connectorsViewModel.onPause()
                    }

                    Lifecycle.Event.ON_RESUME -> {
                        viewModel.refreshSettings()
                        // Fork (homie): returning to the chat refetches the live engine in case
                        // the speech-provider screen changed it while this screen was in the back stack.
                        viewModel.refreshVoiceLiveStatus()
                        connectorsViewModel.onResume()
                        val legacyBrowserReturned = connectorsViewModel.browserReturned()
                        val operationId = viewModel.connectionBrowserReturned()
                        if (legacyBrowserReturned || operationId != null) {
                            ExternalActivityLifecycleGuard.externalActivityReturned()
                        }
                        operationId?.let(viewModel::wakeConnectionOperation)
                    }

                    else -> {}
                }
            }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            val activity =
                generateSequence(context) { (it as? ContextWrapper)?.baseContext }
                    .filterIsInstance<Activity>()
                    .firstOrNull()
            val isChangingConfigs = activity?.isChangingConfigurations == true
            if (!isChangingConfigs) {
                val legacyOutstanding = connectorsViewModel.abandonBrowser()
                val connectionOutstanding = viewModel.abandonConnectionBrowser()
                if (legacyOutstanding || connectionOutstanding) {
                    ExternalActivityLifecycleGuard.externalActivityReturned()
                }
                connectorsViewModel.onPause()
                connectorsViewModel.hide()
            }
        }
    }

    val browserEvent = connectorsState.browserLaunchEvent
    val speechController = rememberChatSpeech(ttsMode = state.ttsMode)
    val speakingMessageId by speechController.speakingId.collectAsStateWithLifecycle()
    val preparingSpeechId by speechController.preparingId.collectAsStateWithLifecycle()
    val dataScope by AuthManager.dataScopeFlow.collectAsStateWithLifecycle()
    LaunchedEffect(dataScope, state.composerScope, state.currentSessionId, state.messages, state.isSessionReady) {
        val owner = dataScope ?: return@LaunchedEffect
        val session = state.currentSessionId ?: return@LaunchedEffect
        if (state.composerScope != owner || !state.isSessionReady || state.isDraftSession) return@LaunchedEffect
        val messages = state.messages
        kotlinx.coroutines.delay(350)
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching { LibraryIndex.update(owner, messages.flatMap { it.libraryItems(session) }.map { it.ref }) }
        }
    }
    val activeSessionId by ActiveSessionHolder.activeSessionId.collectAsStateWithLifecycle()
    val allPinnedMessages by PinnedMessageStore.pins.collectAsStateWithLifecycle()
    val listState = rememberChatTimelineListState()
    val scrollScope = rememberCoroutineScope()
    val scrollController = rememberChatScrollController(listState, scrollScope)
    var showContextSheet by remember { mutableStateOf(false) }
    var pendingSavePath by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingSaveName by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingSaveMimeType by rememberSaveable { mutableStateOf<String?>(null) }
    val saveAttachmentLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            try {
                ExternalActivityLifecycleGuard.externalActivityReturned()
                val path = pendingSavePath
                val destination = acceptedSaveDestination(result.resultCode, result.data?.data)
                if (destination != null && path != null) {
                    viewModel.saveAttachment(
                        Attachment(
                            uri = "gateway:$path",
                            name = pendingSaveName ?: "download",
                            mimeType = pendingSaveMimeType ?: "application/octet-stream",
                            size = 0,
                            source = AttachmentSource.GATEWAY,
                        ),
                        destination,
                    )
                }
            } finally {
                pendingSavePath = null
                pendingSaveName = null
                pendingSaveMimeType = null
            }
        }

    // Periodic session sync while connected.
    LaunchedEffect(lifecycleOwner, state.currentSessionId, state.connectionStatus) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            if (state.currentSessionId != null && state.connectionStatus == ConnectionStatus.CONNECTED) {
                viewModel.syncCurrentSession()
                viewModel.fetchContextUsage()
            }
            while (state.currentSessionId != null && state.connectionStatus == ConnectionStatus.CONNECTED) {
                delay(SESSION_SYNC_INTERVAL_MS)
                viewModel.syncCurrentSession()
                viewModel.fetchContextUsage()
            }
        }
    }

    // /resume · /history (issue #864): open the session history tab so the
    // user picks a past session — client-side, no gateway round-trip.
    LaunchedEffect(state.openHistoryRequested) {
        if (state.openHistoryRequested) {
            NavigationController.navigateTo(HistoryScreen)
            viewModel.consumeOpenHistoryRequest()
        }
    }

    // FullBleedChatList preserves the live lazy row key and pixel offset on prepend.
    // Never restore a message index captured before an asynchronous fetch: it is not
    // a lazy row index and the reader may have moved in the meantime.

    // Continuous bottom-follow tracking from LazyListState (issue #682).
    LaunchedEffect(Unit) {
        scrollController.observeUserScrollPosition()
    }

    // Drive follow + unseen tracking from a stable tail-content key covering
    // messages, streaming, thinking, subagent cards, and clarify prompts
    // (issue #682). Replaces the old item-count heuristic that ignored the
    // streaming tail.
    val displayedMessagesSize = displayedMessages.size
    val displayedMessagesLastMessage = displayedMessages.lastOrNull()
    val displayedMessagesLastId = displayedMessagesLastMessage?.id
    // Completed ephemeral terminal/code output drops out of the rendered transcript
    // (FullBleedTurns.isCompletedEphemeralTerminal) without the message count or the
    // last id changing, so the tool status of the last raw message is its own key —
    // otherwise follow/unseen tracking can go stale exactly when that row disappears.
    val displayedMessagesLastToolStatus = displayedMessagesLastMessage?.toolStatus
    LaunchedEffect(
        timelineState.isHistorical,
        timelineState.quoteJump?.targetId,
        displayedMessagesSize,
        displayedMessagesLastId,
        displayedMessagesLastToolStatus,
        streamingState.streamingMessage,
        streamingState.isThinking,
        state.subagentIndicators,
        state.todos,
        state.clarifyRequest,
    ) {
        if (timelineState.isHistorical) {
            scrollController.pauseFollowing()
            return@LaunchedEffect
        }
        if (timelineState.quoteJump?.targetId != null) scrollController.pauseFollowing()
        scrollController.onTailChanged(
            tailKey =
                tailContentKey(
                    messages = displayedMessages,
                    streamingMessage = streamingState.streamingMessage,
                    isThinking = streamingState.isThinking,
                    subagentIndicators = state.subagentIndicators,
                    clarifyRequest = state.clarifyRequest,
                ),
            messageCount = displayedMessagesSize,
        )
    }
    LaunchedEffect(timelineState.historyAnchorRowId) {
        if (timelineState.isHistorical && displayedMessages.isNotEmpty() && timelineState.quoteJump == null) {
            scrollController.jumpToHistoryStart()
        }
    }
    val showScrollToBottom by remember(timelineState.isHistorical, displayedMessagesSize) {
        derivedStateOf {
            !timelineState.isHistorical && scrollController.showFab(displayedMessages.isNotEmpty())
        }
    }
    val composerDraft =
        rememberPersistentComposerDraft(
            scope = state.composerScope,
            generation = state.composerGeneration,
            // Unsaved gateway sessions disappear on restart; retain the new-chat slot until a send.
            sessionId = state.composerDraftSessionId,
            onFailure = viewModel::reportComposerDraftFailure,
            onAttachmentsRestored = viewModel::restoreDraftAttachments,
        )
    val inputState = composerDraft.input

    LaunchedEffect(inputState, state.pendingPrefillText) {
        val prefill = state.pendingPrefillText
        if (prefill != null) {
            inputState.replaceComposerDraft(prefill)
            viewModel.consumePendingPrefill()
        }
    }
    // #1601: stage shared-in content once the session is usable, so a cold-start restore or
    // a reconnect cannot reset the new chat out from under it. Nothing is ever auto-sent.
    val shareDestination = ShareInbox.destination
    val chatNavigationPending =
        NavigationController.pendingChatNavigation != null || NavigationController.pendingNewChatNavigation != null
    // A new-chat draft also accepts shared content. The first message creates the session.
    val shareTargetReady = state.isSessionReady || state.isDraftSession
    LaunchedEffect(
        shareDestination,
        state.composerScope,
        shareTargetReady,
        state.connectionStatus,
        chatNavigationPending,
    ) {
        if (shareDestination != null &&
            !chatNavigationPending &&
            shareDestination == state.composerScope &&
            shareDestination == AuthManager.currentDataScope() &&
            shareTargetReady &&
            state.connectionStatus == ConnectionStatus.CONNECTED
        ) {
            ShareInbox.takeFor(shareDestination)?.let(viewModel::stageSharedContent)
        }
    }
    LaunchedEffect(inputState, state.pendingSharedText, composerDraft.isRestoreComplete) {
        if (!composerDraft.isRestoreComplete || state.composerScope != AuthManager.currentDataScope()) {
            return@LaunchedEffect
        }
        state.pendingSharedText?.let { shared ->
            inputState.appendSharedComposerDraft(shared)
            viewModel.consumePendingSharedText()
        }
    }
    LaunchedEffect(inputState, state.composerTextToRestore) {
        state.composerTextToRestore?.let { text ->
            inputState.restoreRejectedComposerDraft(text)
            viewModel.consumeComposerTextRestore()
        }
    }
    val reloginState by viewModel.reloginState.collectAsStateWithLifecycle()
    var showSubagentInspectionSheet by rememberSaveable { mutableStateOf(false) }
    var showSessionControlSheet by rememberSaveable { mutableStateOf(false) }
    var showConnectionSwitcher by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(showSubagentInspectionSheet) {
        if (showSubagentInspectionSheet) {
            viewModel.hydrateSubagents()
        }
    }
    LaunchedEffect(showSessionControlSheet) {
        if (showSessionControlSheet) {
            viewModel.hydrateSessionControl(background = false)
        }
    }
    // Issue #1503: the gateway has no push event for background process start/exit,
    // so poll process.list (desktop uses 5s) while the chat is on screen.
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                viewModel.refreshBackgroundProcesses()
                delay(BACKGROUND_PROCESS_POLL_MS)
            }
        }
    }
    var viewingImage by rememberSaveable { mutableStateOf<ImageViewerModel?>(null) }
    var viewingArtifact by remember { mutableStateOf<ArtifactModel?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    val imagePaste =
        rememberChatImagePaste(viewModel) { message ->
            scrollScope.launch { snackbarHostState.showSnackbar(message) }
        }

    fun submitComposer() {
        val unavailable =
            viewModel.uiState.value.pendingAttachments
                .firstOrNull { it.draftUnavailable }
        if (unavailable != null) {
            scrollScope.launch {
                snackbarHostState.showSnackbar(
                    resources.getString(R.string.chat_attachment_unavailable_snackbar, unavailable.name),
                )
            }
            return
        }
        if (!imagePaste.isReceiving && viewModel.sendMessage(inputState.text.toString())) {
            composerDraft.accepted()
            viewModel.onDraftSendAccepted()
            // Fork (homie): collapse the keyboard only while the setting is on.
            if (shouldCollapseKeyboardAfterSend(ComposerKeyboardBehavior.isCollapseAfterSendEnabled())) {
                focusManager.clearFocus(force = true)
                softwareKeyboard?.hide()
            }
            scrollController.jumpToBottom(animated = true)
        }
    }

    val launchExternalActivity: (() -> Unit) -> Unit = { launch ->
        launchExternalActivityWithLease(context, launch)
    }

    val invalidResponseError = stringResource(R.string.session_integrations_err_invalid_response)
    val browserLaunchError = stringResource(R.string.session_integrations_err_browser_launch)

    LaunchedEffect(browserEvent) {
        if (browserEvent != null) {
            val eventId = browserEvent.eventId
            val taken = connectorsViewModel.takeBrowserEvent(eventId)
            if (taken != null) {
                if (!ConnectorUrlValidator.isValidHttpsUrl(taken.url)) {
                    connectorsViewModel.launchError(invalidResponseError)
                    return@LaunchedEffect
                }
                try {
                    val intent =
                        Intent(Intent.ACTION_VIEW, Uri.parse(taken.url)).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                    launchExternalActivity {
                        connectorsViewModel.browserLaunched()
                        context.startActivity(intent)
                    }
                } catch (_: ActivityNotFoundException) {
                    connectorsViewModel.browserLaunchFailed()
                    connectorsViewModel.launchError(browserLaunchError)
                } catch (_: SecurityException) {
                    connectorsViewModel.browserLaunchFailed()
                    connectorsViewModel.launchError(browserLaunchError)
                } catch (_: Exception) {
                    connectorsViewModel.browserLaunchFailed()
                    connectorsViewModel.launchError(browserLaunchError)
                }
            }
        }
    }

    val voiceLiveStatus by viewModel.voiceLiveStatus.collectAsStateWithLifecycle()
    val voiceLiveState by viewModel.voiceLiveState.collectAsStateWithLifecycle()
    // The live call's keep-screen toggle lives in the call state; it turns off with every call teardown.
    ChatKeepScreenAwakeEffect(
        enabled =
            keepChatScreenOnEnabled(
                liveCallActive = voiceLiveState.isActive,
                liveCallKeepScreenOn = voiceLiveState.keepScreenOn,
            ),
    )
    LaunchedEffect(voiceLiveState.isActive, speechController) {
        if (voiceLiveState.isActive) {
            speechController.stop()
        }
    }
    val currentAutoSpeak by rememberUpdatedState(state.autoSpeakReplies)
    val currentVoiceLiveActive by rememberUpdatedState(voiceLiveState.isActive)
    val currentSpeechScopeKey by rememberUpdatedState(
        "${dataScope?.inMemoryKey(localKey = activeSessionId ?: "none")}",
    )
    val currentActiveSessionId by rememberUpdatedState(activeSessionId)
    // Fork (homie): a finished live call leaves a "Sprachchat · MM:SS" chip in the transcript.
    val lastCallSeconds = remember { longArrayOf(0L) }
    LaunchedEffect(voiceLiveState.isActive, voiceLiveState.elapsedSeconds) {
        if (voiceLiveState.isActive) {
            lastCallSeconds[0] = voiceLiveState.elapsedSeconds
        } else if (lastCallSeconds[0] > 0L) {
            VoiceCallLog.record(sessionKey = currentSpeechScopeKey, durationSeconds = lastCallSeconds[0])
            lastCallSeconds[0] = 0L
        }
    }
    val voiceCallEntries by VoiceCallLog.entries.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel, speechController, lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            viewModel.autoSpeakEvents.collect { event ->
                if (!currentAutoSpeak || currentVoiceLiveActive) return@collect
                if (event.sessionId != null &&
                    currentActiveSessionId != null &&
                    event.sessionId != currentActiveSessionId
                ) {
                    return@collect
                }
                val spokenText = SpeechText.stripMarkdownForSpeech(event.content)
                if (spokenText.isNotBlank()) {
                    speechController.speak(
                        SpeechRequest(
                            scopeKey = currentSpeechScopeKey,
                            messageId = event.messageId,
                            text = spokenText,
                        ),
                    )
                }
            }
        }
    }
    LaunchedEffect(voiceLiveState.errorMessage) {
        val err = voiceLiveState.errorMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(err)
        viewModel.dismissLiveCallError()
    }
    LaunchedEffect(timelineState.pinnedJumpError) {
        val error = timelineState.pinnedJumpError ?: return@LaunchedEffect
        val message =
            when (error) {
                QuoteJumpError.DELETED -> R.string.chat_pinned_jump_deleted

                QuoteJumpError.OFFLINE -> R.string.chat_pinned_jump_offline

                QuoteJumpError.LOAD_FAILED -> R.string.chat_pinned_jump_failed

                QuoteJumpError.UNAVAILABLE,
                QuoteJumpError.MISSING_REFERENCE,
                QuoteJumpError.OTHER_CONVERSATION,
                -> R.string.chat_pinned_jump_unavailable
            }
        snackbarHostState.showSnackbar(resources.getString(message))
        viewModel.dismissPinnedJumpError()
    }
    // A profile change or a new conversation while the permission dialog is up cancels this tap.
    val appLock = LocalAppLockController.current
    var micTarget by remember { mutableStateOf<String?>(null) }
    val liveCallPermissionLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestMultiplePermissions(),
        ) { results ->
            val target = micTarget
            micTarget = null
            val latest = viewModel.uiState.value
            if (results[Manifest.permission.RECORD_AUDIO] == true && target != null &&
                target == latest.dictationTargetKey() && latest.composerScope == AuthManager.currentDataScope() &&
                appLock?.session?.policy?.blocked != true && !viewModel.timelineState.value.isHistorical
            ) {
                viewModel.startLiveCall()
            }
        }
    val requestStartLiveCall: () -> Unit = {
        val hasMic =
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        if (hasMic) {
            viewModel.startLiveCall()
        } else {
            val perms =
                buildList {
                    add(Manifest.permission.RECORD_AUDIO)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        add(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
            micTarget = viewModel.uiState.value.dictationTargetKey()
            liveCallPermissionLauncher.launch(perms.toTypedArray())
        }
    }

    // Fork (homie): tells the composer not to bring the keyboard back after a recording that was sent.
    var voiceNoteKeyboardCollapses by remember { mutableIntStateOf(0) }
    val dictationTarget = state.dictationTargetKey()
    val mediaLaunchers =
        rememberChatMediaLaunchers(
            dictationTarget = dictationTarget,
            voiceInputMode = state.voiceInputMode,
            onDictation = { target, text ->
                val latest = viewModel.uiState.value
                if (latest.dictationTargetKey() == target && latest.composerScope == AuthManager.currentDataScope()) {
                    val autoSend =
                        composerDraft.isRestored &&
                            latest.pendingAttachments.isEmpty() &&
                            !viewModel.timelineState.value.isHistorical &&
                            AuthManager.isAutoSendDictationEnabled()
                    if (inputState.appendSpeechComposerDraft(text, autoSend)) submitComposer()
                }
            },
            onAddAttachment = { uri, name, mimeType, size ->
                viewModel.addAttachment(uri, name, mimeType, size)
            },
            onAddAttachments = { attachments ->
                viewModel.addAttachments(attachments)
            },
            onVoiceNoteRecorded = { file ->
                val collapse =
                    shouldCollapseKeyboardAfterVoiceNoteSend(
                        collapseEnabled = ComposerKeyboardBehavior.isCollapseAfterSendEnabled(),
                        voiceInputMode = viewModel.uiState.value.voiceInputMode,
                        autoSendDictation = AuthManager.isAutoSendDictationEnabled(),
                    )
                if (viewModel.sendVoiceNote(file) && collapse) {
                    voiceNoteKeyboardCollapses++
                    focusManager.clearFocus(force = true)
                    softwareKeyboard?.hide()
                }
            },
            onShowMessage = { msg ->
                scrollScope.launch {
                    snackbarHostState.showSnackbar(msg)
                }
            },
            launchExternalActivity = launchExternalActivity,
            isTranscribingVoiceNote = state.isTranscribingVoiceNote,
            context = context,
        )

    val isChatContentReadable =
        !reloginState.visible &&
            updateConfirmation == null &&
            !actionProgressState.visible &&
            !state.showModelPicker &&
            state.modelSwitchConfirmMessage == null &&
            state.sudoPrompt == null &&
            state.secretPrompt == null &&
            !showContextSheet &&
            !showSubagentInspectionSheet &&
            !showSessionControlSheet &&
            !showConnectionSwitcher &&
            state.btwState == null &&
            viewingImage == null &&
            !connectorsState.isVisible &&
            !timelineState.isOpen &&
            connectionOperationState.operation == null

    var explicitDestination by remember(dataScope) { mutableStateOf<String?>(null) }
    val pendingDestination = NavigationController.pendingChatNavigation
    val unreadResume =
        rememberChatUnreadResume(
            scope = dataScope,
            sessionId = state.currentSessionId.takeUnless { state.isDraftSession },
            messages = state.messages,
            listState = listState,
            scrollController = scrollController,
            canRead = isChatContentReadable && !timelineState.isHistorical,
            explicitDestination =
                (explicitDestination != null && explicitDestination == state.currentSessionId) ||
                    pendingDestination?.scrollToBottom == true || pendingDestination?.attention != null ||
                    searchState.isActive || timelineState.isHistorical,
            loading = state.isLoading || (!state.isSessionReady && state.messages.isEmpty()),
            historySettled =
                state.isSessionReady || state.isReadOnlyTranscript || state.resumeError != null || !state.isConnected,
            hasOlder = state.hasOlderMessages,
            loadingOlder = state.isLoadingOlder,
            loadOlder = viewModel::loadUnreadHistoryPage,
        )

    var attentionJump by remember(dataScope) { mutableStateOf<PendingChatNavigation?>(null) }
    val approvalUnavailable = stringResource(R.string.cron_inbox_attention_approval_unavailable)
    LaunchedEffect(attentionJump) {
        val request = attentionJump ?: return@LaunchedEffect
        delay(15_000)
        attentionJump = null
        if (request.attention?.approvalId != null &&
            request.scope == AuthManager.currentDataScope() &&
            request.sessionId == viewModel.uiState.value.currentSessionId
        ) {
            scrollScope.launch { snackbarHostState.showSnackbar(approvalUnavailable) }
        }
    }
    val attentionKey =
        attentionJump
            ?.takeIf {
                it.scope == dataScope && it.sessionId == state.currentSessionId && state.isSessionReady &&
                    !timelineState.isHistorical
            }?.attention
            ?.let { target ->
                when {
                    target.approvalId != null -> {
                        displayedMessages
                            .lastOrNull {
                                it.approvalInfo?.requestId == target.approvalId
                            }?.let { "sys-${it.id}" }
                    }

                    state.clarifyRequest != null -> {
                        "clarify_bubble"
                    }

                    else -> {
                        displayedMessages.lastOrNull { it.approvalInfo != null }?.let { "sys-${it.id}" }
                    }
                }
            }

    // Lifecycle effects, permissions, session switching, auto-scroll, errors
    com.m57.hermescontrol.livecall.StartRequestedCall(
        viewModel,
        chatNavigationPending,
        mediaLaunchers.isRecordingVoice || mediaLaunchers.isListening,
        requestStartLiveCall,
    )
    ChatLifecycleEffects(
        sessionId = sessionId,
        connectionStatus = state.connectionStatus,
        currentSessionId = state.currentSessionId,
        messages = state.messages,
        errorMessage = state.errorMessage,
        backgroundCompleteMessage = state.backgroundCompleteMessage,
        openError = state.openError,
        clarifyRequest = state.clarifyRequest,
        sudoPrompt = state.sudoPrompt,
        secretPrompt = state.secretPrompt,
        listState = listState,
        scrollController = scrollController,
        snackbarHostState = snackbarHostState,
        viewModel = viewModel,
        isOverlayActive = !isChatContentReadable,
        onDestination = { request ->
            explicitDestination = request?.sessionId?.takeIf { request.scrollToBottom || request.attention != null }
            if (explicitDestination != null) unreadResume.jumpId = null
        },
        hasUnsentWork =
            inputState.text.isNotEmpty() || state.pendingAttachments.isNotEmpty() ||
                state.pendingSends.isNotEmpty() || state.pendingPrefillText != null ||
                state.pendingSharedText != null || state.composerTextToRestore != null ||
                // The share addressed to this new chat is incoming, not work it would discard.
                (shareDestination != null && shareDestination != NavigationController.pendingNewChatNavigation?.scope),
        deferTileNavigation =
            state.isLoading || mediaLaunchers.isListening || mediaLaunchers.isRecordingVoice ||
                state.isTranscribingVoiceNote,
        onClearDraft = { inputState.replaceComposerDraft("") },
        onOpenAttention = { attentionJump = it },
        onStartLiveCall = requestStartLiveCall,
    )

    val savedSessionId =
        state.currentSessionId?.takeIf {
            dataScope != null && state.isConnected && !state.isDraftSession && state.hasConversation
        }
    var showTitleActions by remember(dataScope, savedSessionId) { mutableStateOf(false) }
    var showDiscardDraftDialog by rememberSaveable { mutableStateOf(false) }
    var sessionDirectAction by remember(dataScope, savedSessionId) { mutableStateOf<ChatSessionDirectAction?>(null) }
    // Pins also work while offline on a cached transcript, so they key off the session, not connectivity.
    val pinnedSessionId =
        state.currentSessionId?.takeIf {
            dataScope != null && !state.isDraftSession && state.hasConversation
        }
    var showPinnedMessages by remember(dataScope, pinnedSessionId) { mutableStateOf(false) }
    val pinnedMessages =
        remember(allPinnedMessages, dataScope, pinnedSessionId) {
            val scope = dataScope
            val sessionId = pinnedSessionId
            if (scope == null || sessionId == null) {
                emptyList()
            } else {
                allPinnedMessages[PinnedMessageStore.sessionKey(scope, sessionId)].orEmpty()
            }
        }
    val canCloseSession = !state.isMainTurnBusy && !state.isAgentTyping && !state.isSending

    val botsViewModel: BotsViewModel = viewModel { BotsViewModel() }
    val botsState by botsViewModel.uiState.collectAsStateWithLifecycle()
    val selectedBot by AuthManager.activeProfileId.collectAsStateWithLifecycle()
    val profileName = selectedBot ?: botsState.activeProfileName
    val ownerMatches = dataScope?.connectionOwner() == botsState.connectionOwner
    val headerBot =
        if (ownerMatches) {
            botsState.profiles.firstOrNull {
                if (profileName == null) it.is_default == true else it.name == profileName
            }
        } else {
            null
        }
    val agentName by AgentDisplayName.current.collectAsStateWithLifecycle()
    // Shared by the bot name in the header so it guards the scope the same way.
    val openBotSettings: ((BotSettingsPage) -> Unit)? =
        dataScope?.let { scope ->
            { page ->
                if (AuthManager.currentDataScope() == scope) {
                    NavigationController.navigateTo(BotSettingsKey(scope.inMemoryKey(), page))
                }
            }
        }
    // Fork (homie): GrokBot long-press actions for every message bubble in this chat.
    val reportChooserTitle = stringResource(R.string.chat_message_report_chooser)
    val pinnedFeedback = stringResource(R.string.chat_pinned_feedback_pinned)
    val unpinnedFeedback = stringResource(R.string.chat_pinned_feedback_unpinned)
    val navigateBackFromChat: () -> Unit =
        onBack ?: {
            val pending = NavigationController.chatReturnScreen
            if (pending != null) {
                NavigationController.consumeChatReturnScreen()
                NavigationController.navigateTo(pending)
            } else {
                NavigationController.navigateTo(com.m57.hermescontrol.BotHomeScreen)
            }
        }
    val messageMenuActions =
        MessageMenuActions(
            onReply = viewModel::setReplyToMessage,
            onMarkUnread =
                savedSessionId?.let { id ->
                    {
                        dataScope?.let { scope ->
                            val rows = state.messages.filter { it.isUnreadCandidate() }.mapNotNull { it.knownRowId }
                            val previous = rows.getOrNull(rows.lastIndex - 1)
                            unreadResume.stopTracking()
                            ChatReadCursorStore.remove(scope, id)
                            // With a single known reply, 0 puts the boundary right before it.
                            if (rows.isNotEmpty()) ChatReadCursorStore.save(scope, id, previous ?: 0)
                        }
                        SessionReadMarker.shared.markUnread(id)
                        navigateBackFromChat()
                    }
                },
            onReport = { text ->
                val intent =
                    Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, reportChooserTitle)
                        putExtra(Intent.EXTRA_TEXT, text)
                    }
                launchExternalActivity { context.startActivity(Intent.createChooser(intent, reportChooserTitle)) }
            },
            isMessagePinned = { message -> pinnedMessages.any { it.matches(message) } },
            onTogglePin =
                pinnedSessionId?.let { id ->
                    { message ->
                        dataScope?.let { scope ->
                            val pinned = PinnedMessageStore.toggle(scope, id, message.toPinnedMessage())
                            scrollScope.launch {
                                snackbarHostState.showSnackbar(if (pinned) pinnedFeedback else unpinnedFeedback)
                            }
                        }
                    }
                },
        )
    // Fork (homie): avatars for messages other bots sent into this chat.
    val botSenderLook: (String) -> BotSenderLook? =
        remember(botsState, ownerMatches) {
            { handle ->
                botsState.profiles.takeIf { ownerMatches }?.profileForBotHandle(handle)?.let { profile ->
                    BotSenderLook(
                        avatar = profile.resolvedBotAvatar(botsState.avatarDataUrls),
                        icon = botsState.iconFor(profile.name),
                        defaultLogo = botsState.usesDefaultLogo(profile.name),
                    )
                }
            }
        }
    val chatClipboard = LocalClipboard.current
    val liveTranscriptCopied = stringResource(R.string.chat_live_transcript_copied)

    // One menu source for the long-press on the chat header, in every design. The sheet is the
    // same in Halo and Orbit.
    @Composable
    fun HeaderSessionActions() {
        ChatSessionActions(
            owner = dataScope,
            sessionId = savedSessionId,
            expanded = showTitleActions,
            onDismiss = { showTitleActions = false },
            onGoHome = { NavigationController.navigateTo(com.m57.hermescontrol.BotHomeScreen) },
            onOpenHistory = {
                val open = openBotSettings
                if (open == null) {
                    NavigationController.navigateTo(HistoryScreen)
                } else {
                    open(BotSettingsPage.HISTORY)
                }
            },
            onOpenGroups = {
                val open = openBotSettings
                if (open == null) {
                    dataScope?.let { scope ->
                        NavigationController.navigateTo(GroupListKey(scope.inMemoryKey()))
                    }
                } else {
                    open(BotSettingsPage.GROUPS)
                }
            },
            canCloseSession = canCloseSession,
            snackbar = snackbarHostState,
            onRenamed = viewModel::onChatTitleRenamed,
            onArchived = viewModel::onChatArchived,
            directAction = sessionDirectAction,
            onDirectActionHandled = { sessionDirectAction = null },
            hasDraft = inputState.text.isNotBlank() || state.pendingAttachments.isNotEmpty(),
            onDiscardDraft = { showDiscardDraftDialog = true },
        )
    }
    CompositionLocalProvider(
        LocalBotBubbleColor provides headerBot?.let { botAccentColor(it.displayAvatarMeta?.color) },
    ) {
        HermesScaffold(
            showConnectionBanner = false,
            modifier = modifier,
            // Floating controls over the chat: content scrolls beneath them.
            floatingTopBar = true,
            centerFloatingTitle = LocalAppDesign.current == AppDesign.CLASSIC,
            floatingTitlePadding = PaddingValues(start = 4.dp, end = 4.dp),
            title = {
                ChatHeaderPillForDesign(
                    design = LocalAppDesign.current,
                    avatar = {
                        // #1747: an untitled chat shows the active profile's agent name.
                        // The header shows the bot icon and name only, never the chat title or summary.
                        if (headerBot != null && headerBot.name !in botsState.avatarResolved) {
                            // Photo lookup pending: leave the spot empty so no stock icon shows during the transition.
                            Spacer(modifier = Modifier.size(26.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                        } else if (headerBot != null) {
                            BotAvatar(
                                name = headerBot.effectiveTitle,
                                avatar =
                                    headerBot
                                        .resolvedBotAvatar(botsState.avatarDataUrls)
                                        ?.copy(shape = "circle"),
                                mobileIcon = botsState.iconFor(headerBot.name),
                                defaultLogo = botsState.usesDefaultLogo(headerBot.name),
                                size = 26.dp,
                                showPresence = false,
                                animateImage = false,
                                // Like home: no per-bot colour disc, only the icon on the pill colour.
                                backgroundColor = MaterialTheme.colorScheme.background,
                            )
                        }
                    },
                    trailing = {
                        // Connection status dot — red when offline, hidden when connected
                        if (!state.isConnected) {
                            val disconnectedLabel = stringResource(R.string.chat_status_disconnected)
                            Spacer(modifier = Modifier.width(4.dp))
                            Box(
                                modifier =
                                    Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(LocalHermesStatusColors.current.error)
                                        .semantics { contentDescription = disconnectedLabel },
                            )
                        }
                        // Terminal backend chip (issue #860) — ssh/docker/... next to the
                        // title; hidden when local (default) or absent.
                        val terminalBackend = state.terminalBackend
                        if (!terminalBackend.isNullOrBlank() && terminalBackend != "local") {
                            Spacer(modifier = Modifier.width(4.dp))
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.widthIn(max = 48.dp),
                            ) {
                                Text(
                                    text = terminalBackend,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    },
                    name = {
                        val botName = headerBot?.effectiveTitle ?: agentName
                        Box {
                            AutoScrollingTitleText(
                                text = botName,
                                modifier = Modifier.testTag("chat_bot_settings"),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                onClick =
                                    openBotSettings?.let { open ->
                                        { open(BotSettingsPage.OVERVIEW) }
                                    },
                                onLongClickLabel = stringResource(R.string.chat_session_actions_open),
                                onLongClick = if (savedSessionId == null) null else ({ showTitleActions = true }),
                            )
                            HeaderSessionActions()
                        }
                    },
                )
            },
            navigationIcon = NavIcon.Back(navigateBackFromChat),
            snackbarHost = {
                SnackbarHost(snackbarHostState, modifier = Modifier.imePadding()) { data ->
                    val statusColors = LocalHermesStatusColors.current
                    val isSuccess = data.visuals is SuccessSnackbarVisuals || data.visuals.message.startsWith("Saved ")
                    Snackbar(
                        snackbarData = data,
                        containerColor =
                            if (isSuccess) statusColors.success else MaterialTheme.colorScheme.errorContainer,
                        contentColor =
                            if (isSuccess) statusColors.onSuccess else MaterialTheme.colorScheme.onErrorContainer,
                        actionColor =
                            if (isSuccess) statusColors.onSuccess else MaterialTheme.colorScheme.onErrorContainer,
                        dismissActionContentColor =
                            if (isSuccess) statusColors.onSuccess else MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
            },
            actions = {
                // Fork (homie): ⋯ opens the chat management sheet (history, rename, archive, delete).
                FloatingCircleButton(
                    imageVector = Icons.Filled.MoreHoriz,
                    label = stringResource(R.string.chat_manage_button),
                    onClick = { showTitleActions = true },
                    modifier = Modifier.testTag("chat_manage_button"),
                )
                FloatingCircleButton(
                    imageVector = Icons.Filled.Add,
                    label = stringResource(R.string.content_desc_new_chat),
                    onClick = { viewModel.createNewSession() },
                    modifier = Modifier.testTag("chat_new_chat_button"),
                )
            },
        ) { scaffoldPadding ->
            @Composable
            fun ChatComposerBar() {
                ChatInputBar(
                    inputState = inputState,
                    receiveContentListener = imagePaste,
                    isReceivingContent = imagePaste.isReceiving,
                    onSend = ::submitComposer,
                    onMicTap = mediaLaunchers.onMicTap,
                    onMicHoldStart = mediaLaunchers.onMicHoldStart,
                    onMicHoldEnd = mediaLaunchers.onMicHoldEnd,
                    onMicHoldCancel = mediaLaunchers.onMicHoldCancel,
                    onMicLock = mediaLaunchers.onMicLock,
                    isRecordingVoice = mediaLaunchers.isRecordingVoice,
                    keyboardCollapses = voiceNoteKeyboardCollapses,
                    isVoiceNoteLocked = mediaLaunchers.isVoiceNoteLocked,
                    isTranscribingVoiceNote = state.isTranscribingVoiceNote,
                    showLiveCallButton =
                        shouldShowLiveCallButton(
                            isConnected = state.isConnected,
                            status = voiceLiveStatus,
                            isRecordingVoice = mediaLaunchers.isRecordingVoice,
                            isTranscribingVoiceNote = state.isTranscribingVoiceNote,
                        ) && !voiceLiveState.isActive,
                    onLiveCallTap = requestStartLiveCall,
                    amplitudeProvider = mediaLaunchers.amplitudeProvider,
                    onStopGeneration = { viewModel.interruptSession() },
                    isAgentTyping = state.isAgentTyping,
                    canInterrupt = state.canInterrupt,
                    isConnected = state.isConnected,
                    isSessionReady = (state.isSessionReady || state.isDraftSession) && !timelineState.isHistorical,
                    sessionPreparationFailed = state.resumeError != null,
                    commandCatalog = state.commandCatalog,
                    slashUsageCounts = state.slashUsageCounts,
                    promptHistory = state.promptHistory,
                    promptSuggestion = state.promptSuggestion,
                    onDismissPromptSuggestion = viewModel::dismissPromptSuggestion,
                    replyTarget = state.replyTarget,
                    onDismissReplyTarget = viewModel::clearReplyTarget,
                    pendingAttachments = state.pendingAttachments,
                    onCameraTap = mediaLaunchers.onCameraTap,
                    onImageTap = mediaLaunchers.onImageTap,
                    onFileTap = mediaLaunchers.onFileTap,
                    onRemoveAttachment = viewModel::removeAttachment,
                    onSendOriginalChange = viewModel::setAttachmentSendOriginal,
                    onPreviewAttachment = { attachment ->
                        if (attachment.draftUnavailable) {
                            scrollScope.launch {
                                snackbarHostState.showSnackbar(
                                    resources.getString(
                                        R.string.chat_attachment_unavailable_snackbar,
                                        attachment.name,
                                    ),
                                )
                            }
                        } else if (attachment.isImage) {
                            viewingImage =
                                ImageViewerModel(
                                    model = attachment.uri,
                                    name = attachment.name,
                                    mimeType = attachment.mimeType,
                                )
                        }
                    },
                    currentSessionModel = state.currentSessionModel,
                    showModelProvider = state.showModelProvider,
                    reasoningLevel = state.reasoningLevel,
                    reasoningWireLevel = state.reasoningWireLevel,
                    pendingReasoningLevel = state.pendingReasoningLevel,
                    onModelTap = { viewModel.openModelPicker() },
                    onReasoningTap = { level -> viewModel.setReasoningLevel(level) },
                    canDisableReasoning = state.currentModelCapabilities?.can_disable_reasoning,
                    supportsReasoning = state.currentModelCapabilities?.reasoningSupport,
                    reasoningEfforts = state.currentModelCapabilities?.reasoning_efforts,
                    fastMode = state.fastMode,
                    fastSupported = state.currentModelCapabilities?.fast == true,
                    isFastModeChanging = state.isFastModeChanging,
                    onToggleFastMode = { viewModel.toggleFastMode() },
                    homeBar = true,
                    askLabel = stringResource(R.string.home_ask_bot, agentName),
                )
            }

            Column(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                        .imePadding()
                        .wrapContentWidth(Alignment.CenterHorizontally)
                        .widthIn(max = ReadableContentMaxWidth),
            ) {
                // Banners float under the top bar so the transcript can scroll beneath both.
                val topBanners: @Composable ColumnScope.() -> Unit = {
                    ChatConnectionBanner(
                        connectionStatus = state.connectionStatus,
                        onReconnect = viewModel::reconnect,
                        onReloginClick = viewModel.relogin::open,
                    )

                    if (pinnedMessages.isNotEmpty()) {
                        PinnedMessagesBanner(
                            count = pinnedMessages.size,
                            onClick = { showPinnedMessages = true },
                        )
                    }

                    // Issue #942: compact glanceable progress strip while work is active.
                    // Bound to the same hydrated todos / subagentIndicators state.
                    // Auto-hides when all todos complete/cancel and no subagent is running.
                    val workActive =
                        shouldShowProgressChip(state.todos, state.subagentIndicators, state.backgroundProcesses)
                    TaskProgressChip(
                        visible = workActive,
                        todos = state.todos,
                        indicators = state.subagentIndicators,
                        processes = state.backgroundProcesses,
                        onClick = {
                            showSubagentInspectionSheet = true
                            scrollController.resumeFollowing()
                        },
                    )

                    // Issue #1247: compact live strip for active session goal, loop, or heartbeat.
                    SessionControlStrip(
                        state = sessionControlState,
                        onClick = { showSessionControlSheet = true },
                    )

                    credentialWarning?.let { warning ->
                        CredentialWarningBanner(
                            warning = warning,
                            onDismiss = { HermesWsClient.clearCredentialWarning() },
                        )
                    }

                    // Issue #890: launch update check — non-blocking banner when a
                    // newer release exists. Tapping "Update" opens the in-place dialog.
                    ChatAppUpdateSection()

                    AnimatedVisibility(
                        visible = searchState.isActive,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut(),
                    ) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border =
                                BorderStroke(
                                    width = 1.dp,
                                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.12f),
                                ),
                        ) {
                            Box(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                SearchBarRow(
                                    searchQuery = searchState.query,
                                    onQueryChange = { viewModel.setSearchQuery(it) },
                                    searchMatchCount = searchState.matchTotal,
                                    searchMatchCapped = searchState.matchCapped,
                                    currentMatchIndex = searchState.currentIndex,
                                    onNavigateUp = { viewModel.navigateSearchMatch(-1) },
                                    onNavigateDown = { viewModel.navigateSearchMatch(1) },
                                    onClose = { viewModel.clearSearch() },
                                )
                            }
                        }
                    }

                    if (timelineState.isHistorical && timelineState.quoteJump?.shown != true) {
                        ChatHistoryWindowBanner(
                            hasOlder = timelineState.historyHasOlder,
                            hasNewer = timelineState.historyHasNewer,
                            onReturnToLatest = {
                                viewModel.returnToLatestMessages()
                                scrollController.jumpToBottom()
                            },
                        )
                    }
                }
                val floatingTop = scaffoldPadding.calculateTopPadding()
                val density = LocalDensity.current
                var topBannersHeight by remember { mutableStateOf(0.dp) }

                // Pinch-to-zoom uses larger steps. Render the saved scale directly
                // so finer values set by the slider carry through to the transcript.
                val pinchZoomEnabled by AuthManager.chatPinchZoomEnabledFlow.collectAsStateWithLifecycle()
                val savedChatFontScale = LocalChatFontScale.current
                val savedChatFontIndex = chatFontScaleIndex(savedChatFontScale)
                var pinchChatFontIndex by remember { mutableStateOf<Int?>(null) }
                val chatFontIndex = pinchChatFontIndex ?: savedChatFontIndex
                // pointerInput captures its first composition; read the live index
                // and callback through updated state so a second pinch continues
                // from the current size instead of snapping back.
                val currentChatFontIndex = rememberUpdatedState(chatFontIndex)
                val onChatFontIndexChange =
                    rememberUpdatedState<(Int) -> Unit>({ index ->
                        pinchChatFontIndex = index
                        AuthManager.setChatFontScale(chatFontScaleForIndex(index))
                    })
                // Release the pinch override only once the persisted scale arrives
                // through LocalChatFontScale (a recomposition later); clearing it
                // immediately would flash the old size for a frame.
                LaunchedEffect(savedChatFontScale, pinchChatFontIndex) {
                    val pinched = pinchChatFontIndex
                    if (pinched != null && chatFontScaleForIndex(pinched) == savedChatFontScale) {
                        pinchChatFontIndex = null
                    }
                }
                val chatFontScale = pinchChatFontIndex?.let(::chatFontScaleForIndex) ?: savedChatFontScale
                Box(
                    modifier =
                        Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .pinchToChatFontScale(
                                enabled = pinchZoomEnabled,
                                currentIndex = { currentChatFontIndex.value },
                                onIndexChange = { onChatFontIndexChange.value(it) },
                            ),
                ) {
                    val onSaveAttachment: (com.m57.hermescontrol.data.model.Attachment) -> Unit = { attachment ->
                        if (canStartAttachmentSave(pendingSavePath, state.savingAttachmentPath)) {
                            pendingSavePath = viewModel.gatewayPathFor(attachment)
                            pendingSaveName = attachment.name
                            pendingSaveMimeType = attachment.mimeType
                            launchExternalActivity {
                                saveAttachmentLauncher.launch(
                                    Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                                        addCategory(Intent.CATEGORY_OPENABLE)
                                        type =
                                            attachment.mimeType
                                                .substringBefore(';')
                                                .trim()
                                                .takeIf { it.isNotBlank() } ?: "application/octet-stream"
                                        putExtra(
                                            Intent.EXTRA_TITLE,
                                            attachment.name
                                                .substringAfterLast('/')
                                                .substringAfterLast('\\')
                                                .ifBlank { "download" },
                                        )
                                    },
                                )
                            }
                        }
                    }

                    // Memoized against its real inputs (instead of a fresh .copy() on every
                    // ChatScreen recomposition) so FullBleedChatList — now that
                    // TranscriptUiState is @Immutable — can actually skip recomposing while
                    // unrelated state (todos, subagent indicators, streaming ticks, account
                    // usage polling, ...) churns during an active chat. That churn is exactly
                    // what made scrolling feel janky in busy chats but not quiet ones.
                    val groupReasoningSteps by AuthManager.groupReasoningStepsFlow.collectAsStateWithLifecycle()
                    val transcriptForList =
                        remember(
                            transcriptState,
                            pendingSavePath,
                            speakingMessageId,
                            preparingSpeechId,
                            voiceCallEntries,
                            currentSpeechScopeKey,
                            groupReasoningSteps,
                        ) {
                            transcriptState.copy(
                                groupReasoningSteps = groupReasoningSteps,
                                messages =
                                    withVoiceCallEntries(
                                        transcriptState.messages,
                                        voiceCallEntries.filter { it.sessionKey == currentSpeechScopeKey },
                                    ),
                                savingAttachmentPath = pendingSavePath ?: transcriptState.savingAttachmentPath,
                                speakingMessageId = speakingMessageId,
                                preparingSpeechId = preparingSpeechId,
                            )
                        }
                    // TranscriptActions is a plain class (identity equals), so it must keep a
                    // stable instance across recompositions too, or the memoized transcript
                    // above buys nothing: FullBleedChatList would still see a "changed"
                    // parameter every time. Captures that legitimately vary while the actions
                    // object stays put are read through rememberUpdatedState.
                    val currentOnSaveAttachment = rememberUpdatedState(onSaveAttachment)
                    val currentDataScope = rememberUpdatedState(dataScope)
                    val currentActiveSessionId = rememberUpdatedState(activeSessionId)
                    val transcriptActions =
                        remember(viewModel, scrollScope, snackbarHostState, speechController) {
                            TranscriptActions(
                                onLoadOlder = viewModel::loadOlderMessages,
                                onOpenAttachment = viewModel::openAttachment,
                                onSaveAttachment = { attachment -> currentOnSaveAttachment.value(attachment) },
                                onImageClick = { viewingImage = it },
                                onArtifactClick = { viewingArtifact = it },
                                onRespondApproval = { action, requestId, reason, include ->
                                    viewModel.respondToApproval(action, requestId, reason, include)
                                },
                                onRespondClarify = viewModel::respondToClarify,
                                onClarifyActivity = viewModel::reportClarifyActivity,
                                onRespondClarifyBatch = viewModel::respondToClarifyBatch,
                                onDismissClarify = viewModel::dismissClarify,
                                onShowMessage = { message ->
                                    scrollScope.launch { snackbarHostState.showSnackbar(message) }
                                },
                                onRespondVaultUnlock = viewModel::respondToVaultUnlock,
                                onDismissVaultUnlock = viewModel::dismissVaultUnlock,
                                onRespondVaultSaveLogin = viewModel::respondToVaultSaveLogin,
                                onDismissVaultSaveLogin = viewModel::dismissVaultSaveLogin,
                                onRespondVaultCode = viewModel::respondToVaultCode,
                                onDismissVaultCode = viewModel::dismissVaultCode,
                                onToggleSpeak = { message ->
                                    val owner = currentDataScope.value
                                    val sessionId = currentActiveSessionId.value ?: "none"
                                    val scopeKey = "${owner?.inMemoryKey(localKey = sessionId)}"
                                    speechController.toggle(
                                        SpeechRequest(
                                            scopeKey = scopeKey,
                                            messageId = message.id,
                                            text = SpeechText.stripMarkdownForSpeech(message.content),
                                        ),
                                    )
                                },
                            )
                        }

                    // Full-bleed chat renderer (issue #866) — the single chat
                    // surface since the bubble renderer was removed.
                    val orbitAuthor =
                        headerBot?.let { bot ->
                            OrbitChatAuthor(
                                name = bot.effectiveTitle,
                                avatar = { size ->
                                    BotAvatar(
                                        name = bot.effectiveTitle,
                                        avatar =
                                            bot
                                                .resolvedBotAvatar(
                                                    botsState.avatarDataUrls,
                                                )?.copy(shape = "circle"),
                                        mobileIcon = botsState.iconFor(bot.name),
                                        defaultLogo = botsState.usesDefaultLogo(bot.name),
                                        size = size,
                                        showPresence = false,
                                        animateImage = false,
                                        backgroundColor = MaterialTheme.colorScheme.background,
                                    )
                                },
                            )
                        }
                    CompositionLocalProvider(
                        LocalMessageMenuActions provides messageMenuActions,
                        LocalBotSenderLook provides botSenderLook,
                        LocalOrbitChatAuthor provides orbitAuthor,
                    ) {
                        FullBleedChatList(
                            transcript = transcriptForList,
                            actions = transcriptActions,
                            searchState = searchState,
                            listState = listState,
                            scrollController = scrollController,
                            attentionKey = attentionKey,
                            unreadDividerId = unreadResume.dividerId.takeUnless { timelineState.isHistorical },
                            unreadJumpId =
                                unreadResume.jumpId.takeUnless {
                                    searchState.isActive || timelineState.isHistorical || attentionKey != null
                                },
                            onUnreadShown = { unreadResume.jumpId = null },
                            onAttentionShown = { attentionJump = null },
                            quoteJump =
                                timelineState.quoteJump?.takeIf {
                                    val id = state.currentSessionId
                                    val anchor = timelineState.historyAnchorRowId
                                    val window = if (timelineState.isHistorical) "$id:history:$anchor" else id
                                    transcriptForList.pagingSessionId == window
                                },
                            onQuoteClick = { message, offset ->
                                scrollController.pauseFollowing()
                                viewModel.jumpToQuote(message, offset)
                            },
                            onQuoteScrolled = viewModel::finishQuoteScroll,
                            pinnedJump = timelineState.pinnedJump,
                            onPinnedJumpScrolled = viewModel::finishPinnedJump,
                            // Pinch-to-zoom text scale: live value while pinching,
                            // persisted value otherwise.
                            chatFontScale = chatFontScale,
                            topContentPadding = floatingTop + topBannersHeight,
                            replyErrorContent =
                                state.replyFailure?.takeUnless { timelineState.isHistorical }?.let { failure ->
                                    {
                                        @Suppress("DEPRECATION")
                                        val clipboard = LocalClipboardManager.current
                                        val copiedMessage = stringResource(R.string.chat_reply_failed_copied)
                                        val shareTitle = stringResource(R.string.chat_reply_failed_share)
                                        val shareUnavailable =
                                            stringResource(R.string.chat_reply_failed_share_unavailable)
                                        ReplyErrorCard(
                                            failure = failure,
                                            onDismiss = { viewModel.dismissReplyFailure(failure.id) },
                                            onCopy = { details ->
                                                clipboard.setText(AnnotatedString(details))
                                                scrollScope.launch { snackbarHostState.showSnackbar(copiedMessage) }
                                            },
                                            onShare = { details ->
                                                val report = "Homie ${BuildConfig.VERSION_NAME}\n\n$details"
                                                val intent =
                                                    Intent(Intent.ACTION_SEND).apply {
                                                        type = "text/plain"
                                                        putExtra(Intent.EXTRA_TEXT, report)
                                                    }
                                                try {
                                                    launchExternalActivity {
                                                        context.startActivity(
                                                            Intent.createChooser(intent, shareTitle),
                                                        )
                                                    }
                                                } catch (_: ActivityNotFoundException) {
                                                    scrollScope.launch {
                                                        snackbarHostState.showSnackbar(
                                                            shareUnavailable,
                                                        )
                                                    }
                                                }
                                            },
                                        )
                                    }
                                },
                        )
                    }

                    // Loading overlay
                    ChatLoadingOverlay(
                        isLoading = state.isLoading && state.resumeError == null && !timelineState.isHistorical,
                    )

                    // Resume-exhausted overlay — explicit error + Retry instead
                    // of an infinite spinner (desktop parity).
                    if (!timelineState.isHistorical) {
                        ChatResumeErrorOverlay(
                            errorMessage = state.resumeError,
                            onRetry = viewModel::retryResumeSession,
                        )
                    }

                    // Scroll-to-bottom FAB (issue #682): shows while follow is
                    // paused and renders the unseen-message badge.
                    ChatScrollToBottomFab(
                        show = showScrollToBottom,
                        pendingCount = scrollController.pendingCount,
                        onScrollToBottom = scrollController::resumeFollowing,
                    )

                    // Reaction heartsanimation (purely cosmetic — fades out
                    // automatically after the ViewModel clears the state)
                    if (!timelineState.isHistorical) {
                        key(state.reactionTriggerId) {
                            ReactionHeartsOverlay(
                                reactionKind = state.reactionKind,
                            )
                        }
                    }

                    Column(
                        modifier =
                            Modifier
                                .align(Alignment.TopCenter)
                                .fillMaxWidth()
                                .padding(top = floatingTop)
                                .onSizeChanged { topBannersHeight = with(density) { it.height.toDp() } },
                    ) {
                        topBanners()
                        // Classic: the collapsed live call floats right under the top bar.
                        if (LocalAppDesign.current == AppDesign.CLASSIC &&
                            voiceLiveState.isActive &&
                            !voiceLiveState.isExpanded
                        ) {
                            VoiceLiveFloatingPill(
                                state = voiceLiveState,
                                onExpand = { viewModel.setLiveCallExpanded(true) },
                                onToggleMute = viewModel::toggleLiveCallMute,
                                onHangUp = viewModel::endLiveCall,
                                modifier = Modifier.align(Alignment.CenterHorizontally),
                                avatar = {
                                    if (headerBot != null) {
                                        BotAvatar(
                                            name = headerBot.effectiveTitle,
                                            avatar =
                                                headerBot
                                                    .resolvedBotAvatar(botsState.avatarDataUrls)
                                                    ?.copy(shape = "circle"),
                                            mobileIcon = botsState.iconFor(headerBot.name),
                                            defaultLogo = botsState.usesDefaultLogo(headerBot.name),
                                            size = 32.dp,
                                            showPresence = false,
                                            animateImage = false,
                                        )
                                    }
                                },
                            )
                        }
                    }
                }

                QuoteJumpControls(
                    timeline = timelineState,
                    onReturn = viewModel::returnToQuoteReply,
                    onRetry = viewModel::retryQuoteJump,
                    onDismiss = viewModel::dismissQuoteJump,
                )

                // Workspace: pickable until the first message, then a read-only badge (#1527).
                LaunchedEffect(state.isConnected, state.hasConversation) {
                    if (state.isConnected && !state.hasConversation) viewModel.loadStartableProjects()
                }
                LaunchedEffect(
                    state.isConnected,
                    state.isSessionReady,
                    state.isAgentTyping,
                    state.currentSessionId,
                    state.currentSessionModel,
                    state.sessionUsage,
                    timelineState.isHistorical,
                ) {
                    if (state.isConnected && state.isSessionReady && !state.isAgentTyping &&
                        !timelineState.isHistorical
                    ) {
                        viewModel.refreshAccountUsage()
                    }
                }
                // #2030: equal weighted shares so the long provider chip cannot starve
                // the workspace label into a per-character vertical wrap.
                ChatFooterRow(
                    workspace = {
                        if (!state.hasConversation && !timelineState.isHistorical) {
                            ProjectPickerChip(
                                projects = state.startableProjects,
                                selected = state.stagedProject,
                                onSelect = viewModel::selectStagedProject,
                            )
                        } else {
                            val sessionProject =
                                remember(state.sessionProjectId, state.stagedProject, state.startableProjects) {
                                    state.startableProjects.firstOrNull { it.id == state.sessionProjectId }
                                        ?: state.stagedProject
                                }
                            var showMoveSheet by remember { mutableStateOf(false) }
                            if (state.startableProjects.isNotEmpty() && !timelineState.isHistorical) {
                                ProjectBadge(
                                    project = sessionProject,
                                    onLongClick = { showMoveSheet = true },
                                )
                            } else {
                                sessionProject?.let { ProjectBadge(it) }
                            }
                            if (showMoveSheet) {
                                ProjectPickerSheet(
                                    title = stringResource(R.string.chat_project_move_title),
                                    projects = state.startableProjects,
                                    selected = sessionProject,
                                    allowDefault = false,
                                    onSelect = { it?.let(viewModel::moveSessionToProject) },
                                    onDismiss = { showMoveSheet = false },
                                )
                            }
                        }
                    },
                    providerUsage = {
                        ProviderUsageChip(
                            accountUsage = state.accountUsage,
                            sessionUsage = state.sessionUsage,
                            modifier = Modifier.padding(end = 12.dp),
                        )
                    },
                )

                // Context-window meter (used / full) — sits above the composer so it
                // stays visible while the session is active, grouped with the model
                // it belongs to without crowding the title or the control row.
                // Fork (homie): "Kontextzeile anzeigen" (Chat) shows or hides this row.
                val contextRowVisible by ContextRowDisplay.visible.collectAsStateWithLifecycle()
                if (contextRowVisible) {
                    ContextUsageChip(
                        usedTokens = state.usedContextTokens,
                        fullTokens = state.fullContextTokens,
                        compressionCount = state.compressionCount,
                        onClick = {
                            showContextSheet = true
                            viewModel.fetchSessionDetailBreakdown()
                        },
                    )
                }

                if (!timelineState.isHistorical) {
                    PendingSendRecovery(
                        sends = state.pendingSends,
                        canSend = state.isConnected && state.isSessionReady,
                        mainTurnBusy = state.isMainTurnBusy,
                        onSendAgain = viewModel::sendQueuedNow,
                        onNewConversation = viewModel::sendPendingInNewConversation,
                        onDiscard = viewModel::discardPendingSend,
                        onAcknowledge = viewModel::acknowledgePendingSend,
                        onRemoveAcknowledged = viewModel::removeAcknowledgedPendingSend,
                        onOpenAttachment = viewModel::openAttachment,
                        onImageClick = { viewingImage = it },
                        queueHeld = state.queueHeld,
                        onResumeQueue = viewModel::resumeQueue,
                    )
                }

                if (state.isReadOnlyTranscript) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .testTag("chat_read_only_transcript_banner"),
                    ) {
                        Text(
                            text = stringResource(R.string.chat_cron_running_read_only_banner),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        )
                    }
                } else {
                    // Orbit keeps the copyable dialog and pill above the composer.
                    if (LocalAppDesign.current == AppDesign.ORBIT &&
                        voiceLiveState.isActive &&
                        !voiceLiveState.isExpanded
                    ) {
                        OrbitLiveVoiceDock(
                            state = voiceLiveState,
                            onExpand = { viewModel.setLiveCallExpanded(true) },
                            onToggleMute = viewModel::toggleLiveCallMute,
                            onHangUp = viewModel::endLiveCall,
                            onSelectVoice = viewModel::setLiveCallVoice,
                            onCopyTranscript = { text ->
                                scrollScope.launch {
                                    chatClipboard.setClipEntry(ClipEntry(ClipData.newPlainText(null, text)))
                                    snackbarHostState.showSnackbar(liveTranscriptCopied)
                                }
                            },
                        )
                    }
                    ChatComposerBar()
                }
            }

            ChatTimelineSheet(
                state = timelineState,
                onDismiss = viewModel::closeTimeline,
                onJump = viewModel::jumpToTimelineEntry,
                onLoadMore = viewModel::loadMoreTimeline,
                onRetry = viewModel::retryTimeline,
            )

            if (showPinnedMessages) {
                PinnedMessagesSheet(
                    pins = pinnedMessages,
                    onDismiss = { showPinnedMessages = false },
                    onJump = { pin ->
                        showPinnedMessages = false
                        viewModel.jumpToPinnedMessage(pin)
                    },
                    onUnpin = { pin ->
                        dataScope?.let { scope ->
                            pinnedSessionId?.let { id ->
                                PinnedMessageStore.remove(scope, id, pin.messageId, pin.restId, pin.rowId)
                                scrollScope.launch { snackbarHostState.showSnackbar(unpinnedFeedback) }
                            }
                        }
                    },
                )
            }

            if (reloginState.visible) {
                ReloginDialog(
                    state = reloginState,
                    onDismiss = viewModel.relogin::dismiss,
                    onRetry = viewModel.relogin::retry,
                    onSelectProvider = viewModel.relogin::selectProvider,
                    onSubmitPassword = viewModel.relogin::submitPassword,
                    onStartBrowser = viewModel.relogin::startBrowser,
                )
            }

            // /update from chat (issue #862): confirm, then the shared progress
            // popup tracks the background update (live log tail + final state).
            updateConfirmation?.let {
                HermesUpdateConfirmationDialog(
                    confirmation = it,
                    onDismiss = viewModel.serverUpdate::closeConfirmation,
                    onConfirm = viewModel.serverUpdate::applyConfirmedUpdate,
                    onOpenChat = NavigationController::openChatSession,
                )
            }
            ActionProgressDialog(
                controller = viewModel.serverUpdate.progress,
                title = stringResource(R.string.system_update_progress_title),
                onOpenChat = NavigationController::openChatSession,
            )

            // In-session model picker (issue #589) — opens on "/model".
            if (state.showModelPicker) {
                ModelPickerDialog(
                    providers = state.modelPickerProviders,
                    title = stringResource(R.string.chat_switch_model_title),
                    isLoading = state.modelPickerLoading && state.modelPickerProviders.isEmpty(),
                    pinnedModels = state.modelPickerPinned,
                    onPinToggle = { provider, model -> viewModel.togglePinModel(provider, model) },
                    showUseDefaultOption = state.modelPickerCanUseDefault,
                    useDefaultEnabled = !state.isModelResetPending,
                    onUseDefault = { viewModel.resetSessionModel() },
                    daybreakEnabled = state.daybreakEnabled,
                    daybreakPending = state.daybreakPending,
                    onDaybreakToggle = { viewModel.setDaybreak(it) },
                    currentModel = pickerCurrentModel(state.currentSessionModel, state.modelPickerFallback),
                    onSelect = { provider, model ->
                        viewModel.sendSlashModel(provider, model)
                    },
                    onDismiss = { viewModel.closeModelPicker() },
                )
            }

            // Expensive / Data-policy model confirmation dialog (issue #589 follow-up)
            if (state.modelSwitchConfirmMessage != null) {
                AlertDialog(
                    onDismissRequest = { viewModel.dismissModelSwitchConfirm() },
                    title = { Text(stringResource(R.string.model_expensive_title)) },
                    text = { Text(state.modelSwitchConfirmMessage!!) },
                    confirmButton = {
                        Button(onClick = { viewModel.confirmModelSwitchExpensive() }) {
                            Text(stringResource(R.string.model_confirm_continue))
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { viewModel.dismissModelSwitchConfirm() }) {
                            Text(stringResource(R.string.common_cancel))
                        }
                    },
                )
            }

            // #1588: multi-turn /undo N archives history; confirm before dispatching.
            state.undoConfirmCount?.let { turns ->
                AlertDialog(
                    onDismissRequest = viewModel::dismissUndoConfirm,
                    title = { Text(stringResource(R.string.chat_undo_confirm_title, turns)) },
                    text = { Text(stringResource(R.string.chat_undo_confirm_desc)) },
                    confirmButton = {
                        Button(onClick = viewModel::confirmUndo) {
                            Text(stringResource(R.string.chat_undo_confirm_action))
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = viewModel::dismissUndoConfirm) {
                            Text(stringResource(R.string.common_cancel))
                        }
                    },
                )
            }

            if (showDiscardDraftDialog) {
                AlertDialog(
                    onDismissRequest = { showDiscardDraftDialog = false },
                    title = { Text(stringResource(R.string.chat_draft_discard_title)) },
                    text = {
                        Text(
                            stringResource(
                                R.string.chat_draft_discard_body,
                                state.pendingAttachments.size,
                            ),
                        )
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                composerDraft.discard()
                                viewModel.discardDraft()
                                showDiscardDraftDialog = false
                            },
                            modifier = Modifier.testTag("chat_discard_draft_confirm"),
                        ) {
                            Text(stringResource(R.string.chat_draft_discard_confirm))
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showDiscardDraftDialog = false }) {
                            Text(stringResource(R.string.chat_draft_discard_cancel))
                        }
                    },
                )
            }

            if (showContextSheet) {
                ContextDetailSheet(
                    breakdown = state.contextBreakdown,
                    isLoading = state.isContextDetailLoading,
                    errorMessage = state.contextDetailError,
                    usedTokens = state.usedContextTokens,
                    fullTokens = state.fullContextTokens,
                    promptCacheMiss = state.sessionUsage?.promptCacheMiss,
                    onRetry = viewModel::fetchSessionDetailBreakdown,
                    onDismiss = { showContextSheet = false },
                )
            }

            if (showSessionControlSheet) {
                SessionControlSheet(
                    state = sessionControlState,
                    sessionBusy =
                        streamingState.streamingMessage != null ||
                            streamingState.isThinking ||
                            streamingState.isReasoning ||
                            state.isSending,
                    onRefresh = { viewModel.hydrateSessionControl(background = false) },
                    onAction = { action, args -> viewModel.runSessionControlAction(action, args) },
                    onDismissError = viewModel::dismissSessionControlError,
                    onDismissNotice = viewModel::dismissSessionControlNotice,
                    onDismiss = { showSessionControlSheet = false },
                )
            }

            if (showSubagentInspectionSheet) {
                SubagentInspectionSheet(
                    indicators = state.subagentIndicators,
                    todos = state.todos,
                    processes = state.backgroundProcesses,
                    killingProcessId = state.killingProcessId,
                    onKillProcess = { id -> viewModel.killBackgroundProcess(id) },
                    inspectingSubagentId = state.inspectingSubagentId,
                    subagentTranscript = state.subagentTranscript,
                    onToggleTranscript = { subagentId -> viewModel.toggleSubagentTranscript(subagentId) },
                    onRetryTranscript = { viewModel.retrySubagentTranscript() },
                    onSteerSubagent = { indicator, msg -> viewModel.steerSubagent(indicator, msg) },
                    onStopSubagent = { indicator -> viewModel.stopSubagent(indicator) },
                    onDismiss = {
                        showSubagentInspectionSheet = false
                        viewModel.closeSubagentTranscript()
                    },
                )
            }

            state.btwState?.let { btw ->
                SideQuestionSheet(
                    state = btw,
                    onDismiss = { viewModel.dismissBtw() },
                )
            }

            viewingImage?.let { image ->
                MediaViewerDialog(
                    mediaUri = image.model,
                    onDismissRequest = { viewingImage = null },
                    title = image.name.ifBlank { null },
                    mimeType = image.mimeType,
                )
            }

            viewingArtifact?.let { artifact ->
                ArtifactPreviewDialog(
                    artifact = artifact,
                    onDismissRequest = { viewingArtifact = null },
                )
            }

            if (connectionOperationState.operation != null) {
                ConnectionSetupSheet(
                    state = connectionOperationState,
                    onRespond = viewModel::respondToConnection,
                    onContinue = viewModel::continueConnectionOperation,
                    onOpenBrowser = { operationId, url ->
                        if (ConnectorUrlValidator.isValidHttpsUrl(url)) {
                            try {
                                launchExternalActivity {
                                    viewModel.connectionBrowserLaunched(operationId)
                                    val intent =
                                        Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        }
                                    context.startActivity(intent)
                                }
                            } catch (_: Exception) {
                                viewModel.connectionBrowserLaunchFailed()
                                scrollScope.launch { snackbarHostState.showSnackbar(browserLaunchError) }
                            }
                        }
                    },
                    onDismiss = viewModel::continueConnectionOperation,
                )
            }

            SessionIntegrationsSheet(
                uiState = connectorsState,
                sessionId = connectorsState.sessionId,
                onDismiss = connectorsViewModel::hide,
                onRefresh = { connectorsViewModel.refresh(force = true) },
                onConnect = { slug, reconnect -> connectorsViewModel.connect(slug, reconnect) },
                onClearError = connectorsViewModel::clearError,
            )

            if (showConnectionSwitcher) {
                ConnectionQuickSwitcherSheet(
                    profiles = settingsState.profiles,
                    selectedProfileId = settingsState.selectedProfileId,
                    fallbackBaseUrl = settingsState.baseUrl,
                    onSelectProfile = { profileId ->
                        showConnectionSwitcher = false
                        if (profileId != settingsState.selectedProfileId) {
                            settingsViewModel.selectProfile(profileId)
                        }
                    },
                    onOpenConnectionSettings = {
                        showConnectionSwitcher = false
                        NavigationController.navigateTo(SettingsConnection)
                    },
                    onDismiss = { showConnectionSwitcher = false },
                )
            }
        }

        if (voiceLiveState.isActive && voiceLiveState.isExpanded) {
            if (LocalAppDesign.current == AppDesign.ORBIT) {
                OrbitLiveCall(
                    state = voiceLiveState,
                    botName = headerBot?.effectiveTitle ?: agentName,
                    avatar = { size ->
                        if (headerBot != null) {
                            BotAvatar(
                                name = headerBot.effectiveTitle,
                                avatar = headerBot.resolvedBotAvatar(botsState.avatarDataUrls)?.copy(shape = "circle"),
                                mobileIcon = botsState.iconFor(headerBot.name),
                                defaultLogo = botsState.usesDefaultLogo(headerBot.name),
                                size = size,
                                showPresence = false,
                                animateImage = false,
                                backgroundColor = MaterialTheme.colorScheme.background,
                            )
                        }
                    },
                    onCollapse = { viewModel.setLiveCallExpanded(false) },
                    onToggleMute = viewModel::toggleLiveCallMute,
                    onSelectAudioRoute = viewModel::selectLiveCallAudioRoute,
                    onToggleKeepScreenOn = viewModel::toggleLiveCallKeepScreenOn,
                    onHangUp = viewModel::endLiveCall,
                    onSelectVoice = viewModel::setLiveCallVoice,
                    onToggleTranscript = viewModel::setLiveCallTranscriptVisible,
                )
            } else {
                VoiceLiveSheet(
                    state = voiceLiveState,
                    onCollapse = { viewModel.setLiveCallExpanded(false) },
                    onToggleMute = viewModel::toggleLiveCallMute,
                    onSelectAudioRoute = viewModel::selectLiveCallAudioRoute,
                    onToggleKeepScreenOn = viewModel::toggleLiveCallKeepScreenOn,
                    onHangUp = viewModel::endLiveCall,
                    onSelectVoice = viewModel::setLiveCallVoice,
                    onToggleTranscript = viewModel::setLiveCallTranscriptVisible,
                )
            }
        }
    }
}

/** Marks a snackbar as a confirmation, so the host picks the success colours without guessing from its action. */
internal class SuccessSnackbarVisuals(
    override val message: String,
    override val actionLabel: String? = null,
    override val withDismissAction: Boolean = false,
    override val duration: SnackbarDuration = SnackbarDuration.Short,
) : SnackbarVisuals

@Composable
internal fun QuoteJumpControls(
    timeline: ChatTimelineState,
    onReturn: () -> Unit,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
) {
    val error = timeline.quoteError
    val jump = timeline.quoteJump
    val loading = jump != null && timeline.jumpingRowId != null && jump.targetId == null
    if (!loading && error == null && jump?.shown != true) return
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
            if (loading) {
                Text(
                    text = stringResource(R.string.chat_quote_loading),
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }
            if (error != null) {
                val message =
                    when (error) {
                        QuoteJumpError.MISSING_REFERENCE -> R.string.chat_quote_missing_reference
                        QuoteJumpError.OTHER_CONVERSATION -> R.string.chat_quote_other_conversation
                        QuoteJumpError.UNAVAILABLE -> R.string.chat_quote_unavailable
                        QuoteJumpError.DELETED -> R.string.chat_quote_deleted
                        QuoteJumpError.OFFLINE -> R.string.chat_quote_offline
                        QuoteJumpError.LOAD_FAILED -> R.string.chat_quote_load_failed
                    }
                Text(
                    text = stringResource(message),
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            Row {
                if (jump?.shown == true) {
                    val originalShown = stringResource(R.string.chat_quote_original_shown)
                    AssistChip(
                        onClick = onReturn,
                        label = { Text(stringResource(R.string.chat_quote_return)) },
                        modifier =
                            Modifier.semantics {
                                liveRegion = LiveRegionMode.Polite
                                stateDescription = originalShown
                            },
                    )
                }
                if (error == QuoteJumpError.OFFLINE || error == QuoteJumpError.LOAD_FAILED) {
                    TextButton(onClick = onRetry) {
                        Text(stringResource(R.string.action_retry))
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.action_dismiss))
                }
            }
        }
    }
}
