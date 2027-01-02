package com.m57.hermescontrol.ui.cron

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.local.AuthManager
import com.m57.hermescontrol.data.local.DataScope
import com.m57.hermescontrol.data.local.SwrCache
import com.m57.hermescontrol.data.model.CreateCronJobRequest
import com.m57.hermescontrol.data.model.CronJob
import com.m57.hermescontrol.data.model.DeliveryTarget
import com.m57.hermescontrol.data.model.UpdateCronJobRequest
import com.m57.hermescontrol.data.remote.ApiClient
import com.m57.hermescontrol.data.remote.HermesApiService
import com.m57.hermescontrol.data.remote.NetworkResult
import com.m57.hermescontrol.data.remote.safeApiCall
import com.m57.hermescontrol.data.remote.safeApiRead
import com.m57.hermescontrol.data.session.fetchSessionMutationFence
import com.m57.hermescontrol.data.ws.ChangeEventHub
import com.m57.hermescontrol.data.ws.ChangeEvents
import com.m57.hermescontrol.data.ws.ConnectionStatus
import com.m57.hermescontrol.data.ws.CronInboxBadgeStore
import com.m57.hermescontrol.data.ws.CronInboxSource
import com.m57.hermescontrol.data.ws.HermesWsClient
import com.m57.hermescontrol.data.ws.INBOX_LIST_LIMIT
import com.m57.hermescontrol.data.ws.WsCronInboxSource
import com.m57.hermescontrol.data.ws.contract.InboxItem
import com.m57.hermescontrol.data.ws.isInboxMethodUnsupported
import com.m57.hermescontrol.data.ws.toJsonElement
import com.m57.hermescontrol.ui.common.ToastHost
import com.m57.hermescontrol.ui.common.refreshOnChange
import com.m57.hermescontrol.ui.common.safeLaunchLoad
import com.m57.hermescontrol.ui.common.safeLaunchSwrLoad
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonPrimitive
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.util.UUID

enum class CronSection {
    JOBS,
    INBOX,
}

data class CronJobsUiState(
    val isLoading: Boolean = false,
    val jobs: List<CronJob> = emptyList(),
    val errorMessage: String? = null,
    val toastMessage: String? = null,
    val stoppingJobIds: Set<String> = emptySet(),
    // Delete-confirm state (non-null while the confirm dialog is up)
    val deleteTarget: CronJob? = null,
    // Editor state
    val editorState: CronJobEditorState = CronJobEditorState(),
    /** IANA zone configured on the server; null while unknown or left at the server's default. */
    val serverZone: String? = null,
    // Profile-scoped Cron Inbox state (board #1145)
    val activeSection: CronSection = CronSection.JOBS,
    val inboxSupported: Boolean = false,
    val inboxLoading: Boolean = false,
    val inboxItems: List<InboxItem> = emptyList(),
    val inboxUnreadCount: Int = 0,
    val inboxErrorMessage: String? = null,
    val pendingInboxReadIds: Set<String> = emptySet(),
    /** Swiped-away items waiting out the undo window before `DELETE /api/sessions/{id}`. */
    val pendingInboxDeleteIds: Set<String> = emptySet(),
    val inboxUnavailable: Boolean = false,
    // One-sentence routine handoff to a fresh chat (issue #199)
    val routineAskText: String = "",
    val routineAskBlocked: Boolean = false,
    val routineAskSubmitting: Boolean = false,
    val routineAskHandoff: RoutineAskHandoff? = null,
)

/** A routed sentence that the screen opens as the first message of a new chat. */
data class RoutineAskHandoff(
    val requestId: Long,
    val prompt: String,
)

data class CronJobEditorState(
    val isOpen: Boolean = false,
    /** Null for a new routine. */
    val jobId: String? = null,
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    /** The stored job while editing; only answers that differ from it are sent back. */
    val original: CronJob? = null,
    val name: String = "",
    val nameEdited: Boolean = false,
    val prompt: String = "",
    val schedule: RoutineSchedule = RoutineSchedule.Daily(DEFAULT_TIME),
    /** Null until the user picks a target: the default depends on what the server offers. */
    val deliver: String? = null,
    val deliveryTargets: List<DeliveryTarget> = emptyList(),
    val promptError: Boolean = false,
    // null = none, blank = the chosen time has passed, else the server's line.
    val scheduleError: String? = null,
) {
    val isNew: Boolean get() = jobId == null

    val originalSchedule: RoutineSchedule? get() = original?.let(RoutineSchedule::from)

    /** Script-only jobs run without the bot, so they cannot file into its inbox. */
    val scriptOnly: Boolean get() = original?.no_agent == true

    fun effectiveDeliver(inboxSupported: Boolean): String =
        deliver
            ?: original?.let { it.deliver?.takeIf(String::isNotBlank) ?: DELIVER_LOCAL }
            ?: if (inboxSupported) DELIVER_INBOX else DELIVER_BOT_CHAT

    /** Targets to offer, "this bot" first; a stored target outside the list stays selectable. */
    fun deliveryOptions(inboxSupported: Boolean): List<String> {
        val thisBot =
            when {
                !inboxSupported -> DELIVER_BOT_CHAT
                scriptOnly -> null
                else -> DELIVER_INBOX
            }
        val offered = deliveryTargets.map { it.id }.filter { it != DELIVER_INBOX }
        val stored = original?.deliver?.takeIf(String::isNotBlank)
        return (listOfNotNull(thisBot) + offered + DELIVER_LOCAL + listOfNotNull(stored)).distinct()
    }
}

internal const val DELIVER_INBOX = "inbox"
internal const val DELIVER_BOT_CHAT = "bot-chat"
internal const val DELIVER_LOCAL = "local"
private val DEFAULT_TIME: LocalTime = LocalTime.of(9, 0)

/** How long a swiped-away inbox item can still be restored before its session is deleted. */
internal const val INBOX_DELETE_UNDO_MS = 6_000L

class CronJobsViewModel(
    application: Application,
    private val scopedApi: HermesApiService?,
) : AndroidViewModel(application),
    ToastHost {
    constructor(application: Application) : this(application, null)

    private val api: HermesApiService
        get() = scopedApi ?: ApiClient.hermesApi

    private val _uiState = MutableStateFlow(CronJobsUiState())
    val uiState: StateFlow<CronJobsUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null
    private var inboxLoadJob: Job? = null
    private var inboxGeneration: Long = 0L
    private var routineAskGeneration: Long = 0L
    internal var ioDispatcher: CoroutineDispatcher = Dispatchers.IO
    internal var inboxSource: CronInboxSource = WsCronInboxSource
    internal var scopeProvider: () -> DataScope? = { runCatching { AuthManager.currentDataScope() }.getOrNull() }
    internal var routineAskConnection: () -> ConnectionStatus = { HermesWsClient.connectionStatus.value }
    internal var routineAskModelAvailable: suspend (String?) -> Boolean = { profile ->
        when (val result = safeApiRead { api.getModelInfo(profile) }) {
            is NetworkResult.Success -> !result.data.model.isNullOrBlank()
            is NetworkResult.Failure -> false
        }
    }
    private val jobsCache = SwrCache<String, List<CronJob>>()
    private val inboxDeleteJobs = mutableMapOf<String, Job>()

    /**
     * Removes a stored session. The inbox lists every marked cron session, archived or hidden alike,
     * so only a delete takes an item out of it.
     */
    internal var inboxDeleter: suspend (sessionId: String) -> NetworkResult<Unit> = { sessionId ->
        val fence = fetchSessionMutationFence(api, sessionId)
        safeApiCall {
            api.deleteSession(
                sessionId = sessionId,
                requestId = fence?.let { UUID.randomUUID().toString() },
                expectedRevision = fence?.revision,
                expectedGeneration = fence?.generation,
            )
        }
    }

    fun clearScopeOwnedState() {
        inboxLoadJob?.cancel()
        inboxLoadJob = null
        inboxGeneration += 1
        routineAskGeneration += 1
        // A pending swipe belongs to the old profile: drop it rather than delete under a new scope.
        inboxDeleteJobs.values.forEach { it.cancel() }
        inboxDeleteJobs.clear()
        _uiState.update {
            it.copy(
                isLoading = false,
                jobs = emptyList(),
                errorMessage = null,
                stoppingJobIds = emptySet(),
                deleteTarget = null,
                editorState = CronJobEditorState(),
                serverZone = null,
                activeSection = CronSection.JOBS,
                inboxSupported = false,
                inboxLoading = false,
                inboxItems = emptyList(),
                inboxUnreadCount = 0,
                inboxErrorMessage = null,
                pendingInboxReadIds = emptySet(),
                pendingInboxDeleteIds = emptySet(),
                inboxUnavailable = false,
                routineAskText = "",
                routineAskBlocked = false,
                routineAskSubmitting = false,
                routineAskHandoff = null,
            )
        }
    }

    fun updateRoutineAskText(text: String) {
        _uiState.update { it.copy(routineAskText = text, routineAskBlocked = false) }
    }

    /**
     * Sends the typed sentence to a new chat as `prefix + sentence`.
     * Offline or without a configured model the text stays in the field and the note shows.
     * [clearRoutineAsk] runs only after the chat submitted the first message.
     */
    fun submitRoutineAsk(formatPrompt: (String) -> String) {
        val state = _uiState.value
        val sentence = state.routineAskText.trim()
        if (sentence.isEmpty() || state.routineAskSubmitting) return
        val requestScope = scopeProvider()
        if (requestScope == null ||
            AuthManager.currentDataScope() != requestScope ||
            routineAskConnection() != ConnectionStatus.CONNECTED
        ) {
            _uiState.update { it.copy(routineAskBlocked = true) }
            return
        }
        val prompt = formatPrompt(sentence)
        val generation = ++routineAskGeneration
        _uiState.update { it.copy(routineAskSubmitting = true, routineAskBlocked = false) }
        viewModelScope.launch {
            val modelReady = routineAskModelAvailable(requestScope.activeProfileId.takeIf(String::isNotBlank))
            if (generation != routineAskGeneration || scopeProvider() != requestScope) return@launch
            val current = _uiState.value
            if (current.routineAskText.trim() != sentence) {
                _uiState.update { it.copy(routineAskSubmitting = false) }
                return@launch
            }
            if (!modelReady) {
                _uiState.update { it.copy(routineAskSubmitting = false, routineAskBlocked = true) }
                return@launch
            }
            _uiState.update {
                it.copy(
                    routineAskSubmitting = false,
                    routineAskBlocked = false,
                    routineAskHandoff = RoutineAskHandoff(requestId = ++nextRoutineAskRequestId, prompt = prompt),
                )
            }
        }
    }

    fun consumeRoutineAskHandoff() {
        _uiState.update { it.copy(routineAskHandoff = null) }
    }

    /** Clears the field after the new chat accepted the first message. */
    fun clearRoutineAsk() {
        routineAskGeneration += 1
        _uiState.update {
            it.copy(
                routineAskText = "",
                routineAskBlocked = false,
                routineAskSubmitting = false,
                routineAskHandoff = null,
            )
        }
    }

    private var nextRoutineAskRequestId = 0L

    init {
        // Issue #784: gateway broadcasts cron.changed — refresh the list
        // silently on change instead of waiting for a manual pull.
        refreshOnChange(
            eventType = ChangeEvents.CRON,
            apiCall = { safeApiRead { api.getCronJobs() } },
            onSuccess = { data ->
                val jobs = data.orEmpty()
                val requestScope = scopeProvider()
                if (requestScope != null) jobsCache.put(requestScope.inMemoryKey("default"), jobs)
                _uiState.update { it.copy(jobs = jobs) }
            },
        )
        viewModelScope.launch {
            ChangeEventHub.events
                .filter { it.type == ChangeEvents.CRON || it.type == ChangeEvents.SESSIONS }
                .collect {
                    if (_uiState.value.inboxSupported) {
                        loadInbox(silent = true)
                    }
                }
        }
    }

    fun selectSection(section: CronSection) {
        if (section == CronSection.INBOX && !_uiState.value.inboxSupported) return
        _uiState.update { it.copy(activeSection = section) }
        if (section == CronSection.INBOX) {
            loadInbox(silent = _uiState.value.inboxItems.isNotEmpty())
        }
    }

    fun loadInbox(silent: Boolean = false) {
        val requestScope = scopeProvider()
        if (requestScope == null) {
            _uiState.update {
                it.copy(
                    inboxLoading = false,
                    inboxItems = emptyList(),
                    inboxUnreadCount = 0,
                    inboxErrorMessage = null,
                    inboxSupported = false,
                    activeSection = CronSection.JOBS,
                    inboxUnavailable = false,
                )
            }
            return
        }
        val generation = ++inboxGeneration
        inboxLoadJob?.cancel()
        if (!silent) {
            _uiState.update { it.copy(inboxLoading = true, inboxErrorMessage = null) }
        }
        val profile = requestScope.activeProfileId.takeIf { it.isNotBlank() }
        inboxLoadJob =
            viewModelScope.launch {
                try {
                    val result =
                        withContext(ioDispatcher) { inboxSource.list(profile = profile, limit = INBOX_LIST_LIMIT) }
                    if (generation != inboxGeneration || scopeProvider() != requestScope) return@launch
                    val unreadCount = result.unreadCount.coerceAtLeast(0)
                    _uiState.update {
                        it.copy(
                            inboxSupported = true,
                            inboxUnavailable = false,
                            inboxLoading = false,
                            inboxItems = result.items,
                            inboxUnreadCount = unreadCount,
                            inboxErrorMessage = null,
                        )
                    }
                    publishVisibleUnread(requestScope)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (generation != inboxGeneration || scopeProvider() != requestScope) return@launch
                    if (isInboxMethodUnsupported(e)) {
                        _uiState.update {
                            it.copy(
                                inboxSupported = false,
                                inboxUnavailable = true,
                                inboxLoading = false,
                                inboxItems = emptyList(),
                                inboxUnreadCount = 0,
                                inboxErrorMessage = null,
                                activeSection = CronSection.JOBS,
                            )
                        }
                        CronInboxBadgeStore.publish(requestScope, supported = false, unreadCount = 0)
                    } else {
                        _uiState.update { state ->
                            state.copy(
                                inboxLoading = false,
                                inboxErrorMessage =
                                    if (!silent || state.inboxSupported) {
                                        e.message ?: "Failed to load inbox"
                                    } else {
                                        state.inboxErrorMessage
                                    },
                            )
                        }
                    }
                }
            }
    }

    fun markInboxItemRead(
        sessionId: String,
        read: Boolean,
    ) {
        val requestScope = scopeProvider() ?: return
        val previousItems = _uiState.value.inboxItems
        val target = previousItems.firstOrNull { it.sessionId == sessionId } ?: return
        val nextUnread = !read
        if (target.unread == nextUnread) return
        val previousUnread = _uiState.value.inboxUnreadCount
        val optimisticUnread =
            (previousUnread + if (nextUnread) 1 else -1).coerceAtLeast(0)
        val optimisticItems =
            previousItems.map { item ->
                if (item.sessionId == sessionId) item.copy(unread = nextUnread) else item
            }
        _uiState.update {
            it.copy(
                inboxItems = optimisticItems,
                inboxUnreadCount = optimisticUnread,
                pendingInboxReadIds = it.pendingInboxReadIds + sessionId,
            )
        }
        CronInboxBadgeStore.publish(requestScope, supported = true, unreadCount = optimisticUnread)
        val profile = requestScope.activeProfileId.takeIf { it.isNotBlank() }
        viewModelScope.launch {
            try {
                val receipt =
                    withContext(ioDispatcher) {
                        inboxSource.markRead(profile = profile, sessionId = sessionId, read = read)
                    }
                if (scopeProvider() != requestScope) return@launch
                _uiState.update { state ->
                    val reconciledItems =
                        state.inboxItems.map { item ->
                            if (item.sessionId == receipt.sessionId) {
                                item.copy(unread = receipt.unread)
                            } else {
                                item
                            }
                        }
                    val currentItemUnread =
                        state.inboxItems.firstOrNull { it.sessionId == receipt.sessionId }?.unread
                    val adjustedCount =
                        when {
                            currentItemUnread == null -> state.inboxUnreadCount
                            currentItemUnread == receipt.unread -> state.inboxUnreadCount
                            receipt.unread -> state.inboxUnreadCount + 1
                            else -> (state.inboxUnreadCount - 1).coerceAtLeast(0)
                        }
                    CronInboxBadgeStore.publish(requestScope, supported = true, unreadCount = adjustedCount)
                    state.copy(
                        inboxItems = reconciledItems,
                        inboxUnreadCount = adjustedCount,
                        pendingInboxReadIds = state.pendingInboxReadIds - sessionId,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (scopeProvider() != requestScope) return@launch
                _uiState.update { state ->
                    state.copy(
                        inboxItems = previousItems,
                        inboxUnreadCount = previousUnread,
                        pendingInboxReadIds = state.pendingInboxReadIds - sessionId,
                        toastMessage = "Failed to update read state: ${e.message ?: "Unknown error"}",
                    )
                }
                CronInboxBadgeStore.publish(requestScope, supported = true, unreadCount = previousUnread)
            }
        }
    }

    /**
     * Hides [item] at once and deletes its session after [INBOX_DELETE_UNDO_MS] unless
     * [undoInboxDelete] runs first; [commitInboxDelete] skips the rest of the wait.
     * A running item is refused: the backend will not delete a live session.
     */
    fun requestInboxDelete(item: InboxItem) {
        if (item.running) return
        val requestScope = scopeProvider() ?: return
        val sessionId = item.sessionId
        if (sessionId in _uiState.value.pendingInboxDeleteIds) return
        _uiState.update { it.copy(pendingInboxDeleteIds = it.pendingInboxDeleteIds + sessionId) }
        publishVisibleUnread(requestScope)
        inboxDeleteJobs[sessionId] =
            viewModelScope.launch {
                delay(INBOX_DELETE_UNDO_MS)
                // Out of the map first: from here on the delete is in flight and can no longer be undone.
                if (inboxDeleteJobs.remove(sessionId) != null) performInboxDelete(sessionId, requestScope)
            }
    }

    fun undoInboxDelete(sessionId: String) {
        inboxDeleteJobs.remove(sessionId)?.cancel() ?: return
        _uiState.update { it.copy(pendingInboxDeleteIds = it.pendingInboxDeleteIds - sessionId) }
        scopeProvider()?.let(::publishVisibleUnread)
    }

    fun commitInboxDelete(sessionId: String) {
        val requestScope = scopeProvider() ?: return
        inboxDeleteJobs.remove(sessionId)?.cancel() ?: return
        viewModelScope.launch { performInboxDelete(sessionId, requestScope) }
    }

    private suspend fun performInboxDelete(
        sessionId: String,
        requestScope: DataScope,
    ) {
        if (scopeProvider() != requestScope) return
        val result = withContext(ioDispatcher) { inboxDeleter(sessionId) }
        if (scopeProvider() != requestScope) return
        _uiState.update { state ->
            when (result) {
                is NetworkResult.Success -> {
                    state.copy(
                        inboxItems = state.inboxItems.filterNot { it.sessionId == sessionId },
                        inboxUnreadCount =
                            if (state.inboxItems.any { it.sessionId == sessionId && it.unread }) {
                                (state.inboxUnreadCount - 1).coerceAtLeast(0)
                            } else {
                                state.inboxUnreadCount
                            },
                        pendingInboxDeleteIds = state.pendingInboxDeleteIds - sessionId,
                    )
                }

                is NetworkResult.Failure -> {
                    state.copy(
                        pendingInboxDeleteIds = state.pendingInboxDeleteIds - sessionId,
                        toastMessage = "Failed to delete inbox item: ${result.error.message}",
                    )
                }
            }
        }
        publishVisibleUnread(requestScope)
    }

    private fun publishVisibleUnread(requestScope: DataScope) {
        val state = _uiState.value
        val hiddenUnread =
            state.inboxItems.count { it.unread && it.sessionId in state.pendingInboxDeleteIds }
        CronInboxBadgeStore.publish(
            requestScope,
            supported = true,
            unreadCount = (state.inboxUnreadCount - hiddenUnread).coerceAtLeast(0),
        )
    }

    fun openInboxItem(
        item: InboxItem,
        onOpenChat: (sessionId: String, readOnly: Boolean) -> Unit,
    ) {
        if (item.unread) {
            markInboxItemRead(item.sessionId, read = true)
        }
        onOpenChat(item.sessionId, item.running)
    }

    fun loadCronJobs(forceRefresh: Boolean = false) {
        loadJob =
            safeLaunchSwrLoad(
                cache = jobsCache,
                forceRefresh = forceRefresh,
                currentJob = loadJob,
                onCacheHit = { cached ->
                    _uiState.update { it.copy(isLoading = false, jobs = cached, errorMessage = null) }
                },
                apiCall = { safeApiRead { api.getCronJobs() } },
                onStart = { _uiState.update { it.copy(isLoading = true, errorMessage = null) } },
                onSuccess = { data ->
                    _uiState.update { it.copy(isLoading = false, jobs = data.orEmpty()) }
                },
                onError = { errorMsg ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = "Failed to load cron jobs: $errorMsg",
                        )
                    }
                },
            )
    }

    fun pauseCronJob(id: String) {
        val originalJobs = _uiState.value.jobs
        val requestScope = runCatching { AuthManager.currentDataScope() }.getOrNull()
        _uiState.update { state ->
            state.copy(
                jobs =
                    state.jobs.map {
                        if (it.id == id) it.copy(state = "paused") else it
                    },
            )
        }
        viewModelScope.launch {
            val result =
                withContext(ioDispatcher) {
                    safeApiCall { api.pauseCronJob(id) }
                }
            val currentScope = runCatching { AuthManager.currentDataScope() }.getOrNull()
            if (requestScope != null && currentScope != requestScope) return@launch
            if (result is NetworkResult.Success) {
                if (requestScope != null) {
                    jobsCache.put(requestScope.scopedKey("default"), _uiState.value.jobs)
                }
            } else if (result is NetworkResult.Failure) {
                revertJobs(originalJobs, text(R.string.cron_toast_pause_failed, result.error.message))
                if (requestScope != null) {
                    jobsCache.put(requestScope.scopedKey("default"), _uiState.value.jobs)
                }
            }
        }
    }

    fun resumeCronJob(id: String) {
        val originalJobs = _uiState.value.jobs
        val requestScope = runCatching { AuthManager.currentDataScope() }.getOrNull()
        _uiState.update { state ->
            state.copy(
                jobs =
                    state.jobs.map {
                        if (it.id == id) it.copy(state = "scheduled") else it
                    },
            )
        }
        viewModelScope.launch {
            val result =
                withContext(ioDispatcher) {
                    safeApiCall { api.resumeCronJob(id) }
                }
            val currentScope = runCatching { AuthManager.currentDataScope() }.getOrNull()
            if (requestScope != null && currentScope != requestScope) return@launch
            if (result is NetworkResult.Success) {
                if (requestScope != null) {
                    jobsCache.put(requestScope.scopedKey("default"), _uiState.value.jobs)
                }
            } else if (result is NetworkResult.Failure) {
                revertJobs(originalJobs, text(R.string.cron_toast_resume_failed, result.error.message))
                if (requestScope != null) {
                    jobsCache.put(requestScope.scopedKey("default"), _uiState.value.jobs)
                }
            }
        }
    }

    fun triggerCronJob(id: String) {
        viewModelScope.launch {
            val result =
                withContext(ioDispatcher) {
                    safeApiCall { api.triggerCronJob(id) }
                }
            when (result) {
                is NetworkResult.Success -> {
                    _uiState.update { it.copy(toastMessage = text(R.string.cron_toast_run_started)) }
                }

                is NetworkResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            toastMessage = text(R.string.cron_toast_run_failed, result.error.message),
                        )
                    }
                }
            }
        }
    }

    fun stopCronJob(id: String) {
        val requestScope = runCatching { AuthManager.currentDataScope() }.getOrNull()
        if (_uiState.value.stoppingJobIds.contains(id)) return
        _uiState.update { it.copy(stoppingJobIds = it.stoppingJobIds + id) }
        viewModelScope.launch {
            val result =
                withContext(ioDispatcher) {
                    safeApiCall { api.cancelCronJob(id) }
                }
            val currentScope = runCatching { AuthManager.currentDataScope() }.getOrNull()
            if (requestScope != null && currentScope != requestScope) {
                // Request finished after scope switched; do not clear newer scope's state
                return@launch
            }
            when (result) {
                is NetworkResult.Success -> {
                    val cancelRes = result.data
                    val message =
                        if (cancelRes.cancelled) {
                            getApplication<Application>().getString(R.string.cron_stop_requested)
                        } else {
                            cancelRes.detail
                                ?: getApplication<Application>().getString(
                                    R.string.cron_stop_nothing_to_stop,
                                )
                        }
                    _uiState.update {
                        it.copy(
                            stoppingJobIds = it.stoppingJobIds - id,
                            toastMessage = message,
                        )
                    }
                    loadCronJobs(forceRefresh = true)
                }

                is NetworkResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            stoppingJobIds = it.stoppingJobIds - id,
                            toastMessage =
                                getApplication<Application>().getString(
                                    R.string.cron_stop_failed,
                                    result.error.message,
                                ),
                        )
                    }
                }
            }
        }
    }

    fun deleteCronJob(id: String) {
        val originalJobs = _uiState.value.jobs
        val requestScope = runCatching { AuthManager.currentDataScope() }.getOrNull()
        _uiState.update { state ->
            state.copy(jobs = state.jobs.filter { it.id != id })
        }
        viewModelScope.launch {
            val result =
                withContext(ioDispatcher) {
                    safeApiCall { api.deleteCronJob(id) }
                }
            val currentScope = runCatching { AuthManager.currentDataScope() }.getOrNull()
            if (requestScope != null && currentScope != requestScope) return@launch
            if (result is NetworkResult.Success) {
                if (requestScope != null) {
                    jobsCache.put(requestScope.scopedKey("default"), _uiState.value.jobs)
                }
            } else if (result is NetworkResult.Failure) {
                revertJobs(originalJobs, text(R.string.cron_toast_delete_failed, result.error.message))
                if (requestScope != null) {
                    jobsCache.put(requestScope.scopedKey("default"), _uiState.value.jobs)
                }
            }
        }
    }

    fun requestDeleteJob(job: CronJob) {
        _uiState.update { it.copy(deleteTarget = job) }
    }

    fun dismissDeleteDialog() {
        _uiState.update { it.copy(deleteTarget = null) }
    }

    fun confirmDeleteJob() {
        val target = _uiState.value.deleteTarget ?: return
        _uiState.update { it.copy(deleteTarget = null) }
        deleteCronJob(target.id)
    }

    // ── Editor ──

    fun loadServerZone() {
        viewModelScope.launch {
            val result = withContext(ioDispatcher) { safeApiRead { api.getConfig() } }
            if (result is NetworkResult.Success) {
                val zone = (result.data["timezone"] as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() }
                _uiState.update { it.copy(serverZone = zone) }
            }
        }
    }

    fun openNewJobDialog() {
        _uiState.update { it.copy(editorState = CronJobEditorState(isOpen = true)) }
        loadDeliveryTargets()
    }

    private fun loadDeliveryTargets() {
        viewModelScope.launch {
            val result = withContext(ioDispatcher) { safeApiRead { api.getCronDeliveryTargets() } }
            if (result is NetworkResult.Success) {
                updateEditor { it.copy(deliveryTargets = result.data.targets) }
            }
            // Failure: the editor still offers this bot and "save only".
        }
    }

    fun openEditJobDialog(id: String) {
        _uiState.update {
            it.copy(editorState = CronJobEditorState(isOpen = true, jobId = id, isLoading = true))
        }
        viewModelScope.launch {
            val result = withContext(ioDispatcher) { safeApiRead { api.getCronJob(id) } }
            if (_uiState.value.editorState.jobId != id) return@launch
            when (result) {
                is NetworkResult.Success -> {
                    val job = result.data
                    updateEditor {
                        it.copy(
                            isLoading = false,
                            original = job,
                            name = job.name,
                            nameEdited = true,
                            prompt = job.prompt.orEmpty(),
                            schedule = RoutineSchedule.from(job),
                        )
                    }
                }

                // Without the stored job there is nothing safe to edit.
                is NetworkResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            editorState = CronJobEditorState(),
                            toastMessage = text(R.string.cron_toast_load_failed, result.error.message),
                        )
                    }
                }
            }
        }
        loadDeliveryTargets()
    }

    fun closeEditor() {
        _uiState.update { it.copy(editorState = CronJobEditorState()) }
    }

    fun updatePrompt(value: String) {
        updateEditor {
            it.copy(
                prompt = value,
                name = if (it.nameEdited) it.name else suggestRoutineName(value),
                promptError = false,
            )
        }
    }

    fun updateName(value: String) {
        // Clearing the field hands the name back to the suggestion.
        updateEditor { it.copy(name = value, nameEdited = value.isNotBlank()) }
    }

    fun updateSchedule(schedule: RoutineSchedule) {
        updateEditor { it.copy(schedule = schedule, scheduleError = null) }
    }

    fun updateDeliver(value: String) {
        updateEditor { it.copy(deliver = value) }
    }

    private fun updateEditor(change: (CronJobEditorState) -> CronJobEditorState) {
        _uiState.update {
            if (it.editorState.isOpen) it.copy(editorState = change(it.editorState)) else it
        }
    }

    fun saveEditor() {
        val editor = _uiState.value.editorState
        if (!editor.isOpen || editor.isLoading || editor.isSaving) return
        val original = editor.original
        val worksWithoutPrompt = !original?.script.isNullOrBlank() || !original?.skills.isNullOrEmpty()
        if (editor.prompt.isBlank() && !worksWithoutPrompt) {
            updateEditor { it.copy(promptError = true) }
            return
        }
        val schedule = editor.schedule.takeIf { it != editor.originalSchedule }
        if (schedule is RoutineSchedule.Once && schedule.at.isBefore(serverNow(editor))) {
            updateEditor { it.copy(scheduleError = "") }
            return
        }
        val deliver = editor.effectiveDeliver(_uiState.value.inboxSupported)
        val updates =
            original?.let { job ->
                buildMap<String, Any?> {
                    if (editor.name.isNotBlank() && editor.name != job.name) put("name", editor.name.trim())
                    if (editor.prompt != job.prompt.orEmpty()) put("prompt", editor.prompt)
                    schedule?.toServerString()?.let { put("schedule", it) }
                    if (editor.deliver != null && deliver != (job.deliver ?: DELIVER_LOCAL)) put("deliver", deliver)
                }
            }
        if (updates != null && updates.isEmpty()) {
            closeEditor()
            return
        }
        updateEditor { it.copy(isSaving = true) }

        viewModelScope.launch {
            val result =
                withContext(ioDispatcher) {
                    safeApiCall {
                        if (updates == null) {
                            api.createCronJob(
                                CreateCronJobRequest(
                                    name = editor.name.trim().ifBlank { suggestRoutineName(editor.prompt) },
                                    schedule = checkNotNull(editor.schedule.toServerString()),
                                    prompt = editor.prompt.trim(),
                                    deliver = deliver,
                                ),
                            )
                        } else {
                            api.updateCronJob(
                                checkNotNull(editor.jobId),
                                UpdateCronJobRequest(updates = updates.mapValues { it.value.toJsonElement() }),
                            )
                        }
                    }
                }
            when (result) {
                is NetworkResult.Success -> {
                    closeEditor()
                    loadCronJobs(forceRefresh = true)
                }

                is NetworkResult.Failure -> {
                    val mapped = mapCronSaveError(result.error.message)
                    updateEditor {
                        it.copy(
                            isSaving = false,
                            promptError = mapped is CronSaveError.Prompt,
                            scheduleError = (mapped as? CronSaveError.Schedule)?.line,
                        )
                    }
                    if (mapped == null) {
                        _uiState.update {
                            it.copy(toastMessage = text(R.string.cron_toast_save_failed, result.error.message))
                        }
                    }
                }
            }
        }
    }

    /** When the zone is unknown, defer validation to the server rather than guessing. */
    private fun serverNow(editor: CronJobEditorState): LocalDateTime {
        val zone = editor.original?.timezone?.takeIf { it.isNotBlank() } ?: _uiState.value.serverZone
        val id = zone?.let { runCatching { ZoneId.of(it) }.getOrNull() }
        return id?.let { LocalDateTime.now(it) } ?: LocalDateTime.MIN
    }

    private fun text(
        res: Int,
        vararg args: Any,
    ): String = getApplication<Application>().getString(res, *args)

    override fun clearToast() {
        _uiState.update { it.copy(toastMessage = null) }
    }

    private fun revertJobs(
        originalJobs: List<CronJob>,
        errorMsg: String,
    ) {
        _uiState.update { it.copy(jobs = originalJobs, toastMessage = errorMsg) }
    }
}

/** A save failure that belongs to one form field instead of a toast. */
sealed interface CronSaveError {
    data object Prompt : CronSaveError

    data class Schedule(
        val line: String,
    ) : CronSaveError
}

/** Maps a backend save error to the field it describes; null means show a toast. */
internal fun mapCronSaveError(message: String?): CronSaveError? {
    val text = message.orEmpty().trim()
    return when {
        text.contains("require a prompt, skill, or script", ignoreCase = true) -> {
            CronSaveError.Prompt
        }

        text.contains("Invalid schedule", ignoreCase = true) -> {
            CronSaveError.Schedule(
                text
                    .lineSequence()
                    .first()
                    .trim()
                    .removeSuffix("Use:")
                    .trim()
                    .trimEnd('.'),
            )
        }

        text.contains("is in the past", ignoreCase = true) -> {
            CronSaveError.Schedule("")
        }

        else -> {
            null
        }
    }
}
