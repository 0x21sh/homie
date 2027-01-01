package com.m57.hermescontrol.ui.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.m57.hermescontrol.data.local.AuthManager
import com.m57.hermescontrol.data.local.DataScope
import com.m57.hermescontrol.data.model.LiveSessionSnapshot
import com.m57.hermescontrol.data.model.ProfileInfo
import com.m57.hermescontrol.data.model.SessionInfo
import com.m57.hermescontrol.data.model.SessionLiveStatus
import com.m57.hermescontrol.data.remote.ApiClient
import com.m57.hermescontrol.data.remote.NetworkResult
import com.m57.hermescontrol.data.remote.safeApiRead
import com.m57.hermescontrol.data.session.ChatReadCursorStore
import com.m57.hermescontrol.data.session.INTERNAL_RUN_SOURCES_QUERY
import com.m57.hermescontrol.data.session.SessionReadMarker
import com.m57.hermescontrol.data.session.UnreadTrackingBaseline
import com.m57.hermescontrol.data.session.isInternalRun
import com.m57.hermescontrol.data.session.isUntrackedSessionUnread
import com.m57.hermescontrol.data.session.sharedStatusOf
import com.m57.hermescontrol.data.ws.ChangeEventHub
import com.m57.hermescontrol.data.ws.ChangeEvents
import com.m57.hermescontrol.data.ws.ConnectionStatus
import com.m57.hermescontrol.data.ws.HermesWsClient
import com.m57.hermescontrol.data.ws.SessionLiveStatusDecoder
import com.m57.hermescontrol.data.ws.WsEvent
import com.m57.hermescontrol.data.ws.contract.RpcMethods
import com.m57.hermescontrol.data.ws.contract.SessionActiveListParams
import com.m57.hermescontrol.ui.bots.connectionOwner
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeoutOrNull

private const val BOT_STATUS_REFRESH_MS = 5_000L
private const val BOT_STATUS_TIMEOUT_MS = 3_000L
private const val BOT_STATUS_SESSION_LIMIT = 20

internal data class HomeBotStatus(
    val working: Set<String> = emptySet(),
    /** Unread chats per profile; profiles without any are absent. */
    val unreadChats: Map<String, Int> = emptyMap(),
    /** Chats of a profile blocked on the user (open approval or question); absent when none. */
    val waitingChats: Map<String, Int> = emptyMap(),
) {
    val unread: Set<String> get() = unreadChats.keys
}

/** One profile's poll result: working, finished-and-unread, blocked-on-the-user. */
internal data class HomeBotProbe(
    val working: Boolean = false,
    val unread: Int = 0,
    val waiting: Int = 0,
)

@Composable
internal fun rememberHomeBotStatuses(
    rosterOwner: DataScope?,
    profiles: List<ProfileInfo>,
): HomeBotStatus {
    val dataScope by AuthManager.dataScopeFlow.collectAsStateWithLifecycle()
    val connection by HermesWsClient.connectionStatus.collectAsStateWithLifecycle()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val appContext = LocalContext.current.applicationContext
    val untrackedSince = remember(appContext) { UnreadTrackingBaseline.since(appContext) }
    var status by remember(dataScope, connection, rosterOwner, profiles) { mutableStateOf(HomeBotStatus()) }

    LaunchedEffect(dataScope, connection, rosterOwner, profiles, lifecycle) {
        val scope = dataScope ?: return@LaunchedEffect
        if (rosterOwner != scope.connectionOwner() || profiles.isEmpty()) {
            return@LaunchedEffect
        }
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            status = HomeBotStatus()
            val ticks =
                flow {
                    while (true) {
                        emit(Unit)
                        delay(BOT_STATUS_REFRESH_MS)
                    }
                }
            val turnChanges =
                HermesWsClient.events
                    .filter {
                        it is WsEvent.GatewayReady || it is WsEvent.MessageStart ||
                            it is WsEvent.MessageComplete || it is WsEvent.MessageDone
                    }.map { Unit }
            val sharedChanges = ChangeEventHub.events.filter { it.type == ChangeEvents.SESSIONS }.map { Unit }
            val localReadChanges = SessionReadMarker.shared.localReads.map { Unit }
            val cursorChanges = ChatReadCursorStore.caughtUp.map { Unit }
            merge(ticks, turnChanges, sharedChanges, localReadChanges, cursorChanges).conflate().collect {
                val generation = HermesWsClient.connectionGeneration

                suspend fun fetch(profile: String?): LiveSessionSnapshot? =
                    SessionLiveStatusDecoder.decodeSnapshot(
                        HermesWsClient.callOnSocket(
                            method = RpcMethods.SESSION_ACTIVE_LIST,
                            params = SessionActiveListParams(profile = profile),
                            expectedOwner = scope,
                            expectedGeneration = generation,
                            timeoutMs = BOT_STATUS_TIMEOUT_MS,
                            suppressErrorEvent = true,
                        ),
                    )

                val haveSocket = connection == ConnectionStatus.CONNECTED
                val scopedSocket = haveSocket && HermesWsClient.sessionAuthority
                val legacy = if (haveSocket && !scopedSocket) quietSnapshot { fetch(null) } else null
                val legacyWorking = workingHomeBotsFromUnscopedSnapshot(profiles, legacy)
                val readsSnapshot = SessionReadMarker.shared.localReads.value
                val cursorReads = ChatReadCursorStore.caughtUp.value
                val byName = profiles.associateBy { it.name }
                val fetched =
                    fetchHomeBotStatuses(profiles.map { it.name }) { profile ->
                        val snapshot = if (scopedSocket) quietSnapshot { fetch(profile) } else legacy
                        val sharedSessions = readSharedBotSessions(scope, profile).orEmpty()
                        val socketWorking =
                            if (scopedSocket) {
                                profileOwnsWorkingSession(byName[profile], sharedSessions, snapshot)
                            } else {
                                profile in legacyWorking
                            }
                        val isWorking = socketWorking || hasSharedBotWork(sharedSessions, snapshot)
                        val chats =
                            withoutInternalRuns(sharedSessions, BOT_STATUS_SESSION_LIMIT) {
                                readSharedBotSessions(scope, profile, INTERNAL_RUN_SOURCES_QUERY)
                            }
                        val botScope = scope.copy(activeProfileId = profile)
                        val reads = readsSnapshot.toMutableMap()
                        for (chat in chats) {
                            val cursorRead = cursorReads[botScope.persistentKey(chat.id)] ?: continue
                            reads[chat.id] = maxOf(reads[chat.id] ?: cursorRead, cursorRead)
                        }
                        HomeBotProbe(
                            working = isWorking,
                            unread = countSharedUnread(chats, reads, untrackedSince = untrackedSince),
                            waiting = countWaitingSessions(chats, snapshot),
                        )
                    }
                if (AuthManager.currentDataScope() == scope &&
                    (!haveSocket || HermesWsClient.connectionGeneration == generation)
                ) {
                    status = fetched
                }
            }
        }
    }
    return status
}

/** Resolves each profile to "is working" and its number of unread chats. */
internal suspend fun fetchHomeBotStatuses(
    profiles: List<String>,
    resolve: suspend (profile: String) -> HomeBotProbe,
): HomeBotStatus =
    coroutineScope {
        val requests = Semaphore(4)
        val working = mutableSetOf<String>()
        val unreadChats = mutableMapOf<String, Int>()
        val waitingChats = mutableMapOf<String, Int>()
        profiles
            .map { profile ->
                async {
                    requests.withPermit { profile to resolve(profile) }
                }
            }.awaitAll()
            .forEach { (profile, result) ->
                if (result.working) working.add(profile)
                if (result.unread > 0) unreadChats[profile] = result.unread
                if (result.waiting > 0) waitingChats[profile] = result.waiting
            }
        HomeBotStatus(working = working, unreadChats = unreadChats, waitingChats = waitingChats)
    }

/** Chats whose live session is blocked on the user (approval or question). No snapshot, no count. */
internal fun countWaitingSessions(
    sessions: List<SessionInfo>,
    snapshot: LiveSessionSnapshot?,
): Int {
    val statuses = snapshot?.statusByStoredId ?: return 0
    return sessions.count { session -> statuses[session.id]?.isWaiting == true }
}

/** One live turn is enough to mark its owning profile as working, even in an older chat. */
internal suspend fun fetchWorkingHomeBots(
    profiles: List<String>,
    isWorking: suspend (profile: String) -> Boolean,
): Set<String> =
    coroutineScope {
        val requests = Semaphore(4)
        profiles
            .map { profile ->
                async {
                    requests.withPermit {
                        profile.takeIf { isWorking(profile) }
                    }
                }
            }.awaitAll()
            .filterNotNull()
            .toSet()
    }

private suspend fun readSharedBotSessions(
    scope: DataScope,
    profile: String,
    excludeSources: String? = null,
): List<SessionInfo>? {
    val result =
        withTimeoutOrNull(BOT_STATUS_TIMEOUT_MS) {
            safeApiRead(retries = 0) {
                ApiClient.hermesApi.getSessions(
                    limit = BOT_STATUS_SESSION_LIMIT,
                    excludeSources = excludeSources,
                    scope = scope,
                    profile = profile,
                )
            }
        }
    return (result as? NetworkResult.Success)?.data?.sessions
}

/**
 * The chats among the [newest] sessions. Internal runs can fill a whole page and push unread chats off it;
 * only then [reload] asks for a page without them. The unfiltered page stays the source for work in progress.
 */
internal suspend fun withoutInternalRuns(
    newest: List<SessionInfo>,
    limit: Int,
    reload: suspend () -> List<SessionInfo>?,
): List<SessionInfo> {
    val chats = newest.filterNot { it.isInternalRun }
    return if (newest.size < limit || chats.size == newest.size) chats else reload() ?: chats
}

/** Includes work visible to the shared session database, such as a turn on another surface. */
internal fun hasSharedBotWork(
    sessions: List<SessionInfo>,
    snapshot: LiveSessionSnapshot?,
    nowSeconds: Double = System.currentTimeMillis() / 1_000.0,
): Boolean =
    sessions.any { session ->
        snapshot?.statusByStoredId?.get(session.id)?.isWaiting != true &&
            sharedStatusOf(session, localReadAt = null, nowSeconds = nowSeconds) == SessionLiveStatus.WORKING
    }

/**
 * True when any shared session for this profile is finished and unread on this phone. Only chats the
 * user can read count: an unread flag on a hidden or archived session or on an internal run
 * ([isInternalRun]) would leave a dot with nothing to read behind it. Cron runs filed into the
 * inbox show as the dot on the inbox button ([homeInboxUnread]).
 */
internal fun hasSharedUnread(
    sessions: List<SessionInfo>,
    localReads: Map<String, Double>,
    nowSeconds: Double = System.currentTimeMillis() / 1_000.0,
    untrackedSince: Double? = null,
): Boolean =
    sessions.any { session ->
        session.hidden != true &&
            session.archived != true &&
            (
                sharedStatusOf(session, localReadAt = localReads[session.id], nowSeconds = nowSeconds) ==
                    SessionLiveStatus.DONE ||
                    (
                        sharedStatusOf(session, localReadAt = null, nowSeconds = nowSeconds) == null &&
                            isUntrackedSessionUnread(session, localReads[session.id], untrackedSince)
                    )
            )
    }

/** How many chats of this profile are finished and unread, by the rule of [hasSharedUnread]. */
internal fun countSharedUnread(
    sessions: List<SessionInfo>,
    localReads: Map<String, Double>,
    nowSeconds: Double = System.currentTimeMillis() / 1_000.0,
    untrackedSince: Double? = null,
): Int = sessions.count { hasSharedUnread(listOf(it), localReads, nowSeconds, untrackedSince) }

/**
 * A gateway may answer a profile-scoped request with the whole process' active sessions. Only a
 * WORKING id that belongs to this profile (its shared sessions or its roster session ids) counts,
 * so another profile's turn never lights up this one.
 */
internal fun profileOwnsWorkingSession(
    profile: ProfileInfo?,
    sessions: List<SessionInfo>,
    snapshot: LiveSessionSnapshot?,
): Boolean {
    val working = snapshot?.statusByStoredId.orEmpty().filterValues { it == SessionLiveStatus.WORKING }
    if (working.isEmpty()) return false
    val owned =
        sessions.mapTo(mutableSetOf()) { it.id } +
            listOfNotNull(
                profile?.canonical_session?.id,
                profile?.canonical_session?.resolved_id,
                profile?.last_session?.id,
                profile?.worker_session?.id,
            )
    return owned.any(working::containsKey)
}

/** Legacy gateways may return a process-wide list. Match stored IDs before attributing work. */
internal fun workingHomeBotsFromUnscopedSnapshot(
    profiles: List<ProfileInfo>,
    snapshot: LiveSessionSnapshot?,
): Set<String> {
    val working = snapshot?.statusByStoredId.orEmpty().filterValues { it == SessionLiveStatus.WORKING }
    return profiles
        .filter { profile ->
            listOfNotNull(
                profile.canonical_session?.id,
                profile.canonical_session?.resolved_id,
                profile.last_session?.id,
                profile.worker_session?.id,
            ).any(working::containsKey)
        }.mapTo(mutableSetOf()) { it.name }
}

private suspend fun quietSnapshot(fetch: suspend () -> LiveSessionSnapshot?): LiveSessionSnapshot? =
    try {
        fetch()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }
