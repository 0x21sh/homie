package com.m57.hermescontrol.ui.activity

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.m57.hermescontrol.NavigationController
import com.m57.hermescontrol.data.local.AuthManager
import com.m57.hermescontrol.data.local.DataScope
import com.m57.hermescontrol.data.remote.ApiClient
import com.m57.hermescontrol.data.remote.NetworkResult
import com.m57.hermescontrol.data.remote.safeApiCall
import com.m57.hermescontrol.data.remote.safeApiRead
import com.m57.hermescontrol.data.session.ProfileSwitchCoordinator
import com.m57.hermescontrol.data.ws.ChangeEventHub
import com.m57.hermescontrol.data.ws.ChangeEvents
import com.m57.hermescontrol.data.ws.ConnectionStatus
import com.m57.hermescontrol.data.ws.HermesWsClient
import com.m57.hermescontrol.data.ws.SessionLiveStatusDecoder
import com.m57.hermescontrol.data.ws.WsEvent
import com.m57.hermescontrol.data.ws.contract.ApprovalPendingParams
import com.m57.hermescontrol.data.ws.contract.ApprovalRespondParams
import com.m57.hermescontrol.data.ws.contract.RpcMethods
import com.m57.hermescontrol.data.ws.contract.SessionActiveListParams
import com.m57.hermescontrol.ui.bots.connectionOwner
import com.m57.hermescontrol.widget.StatusWidgets
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull
import java.time.LocalDate
import java.time.ZoneId

private const val ACTIVITY_REFRESH_MS = 5_000L
private const val ACTIVITY_TIMEOUT_MS = 3_000L
private const val ACTIVITY_RESPOND_TIMEOUT_MS = 5_000L
private const val ACTIVITY_SESSION_LIMIT = 60

/**
 * Fork (homie): polls the activity feed of every profile while the screen is visible and refreshes it
 * on turn and approval events, so an answered approval leaves the list and its finished run shows up
 * under “Heute erledigt” without a manual refresh.
 */
@Composable
internal fun rememberActivityFeed(
    scope: DataScope?,
    profiles: List<ActivityProfile>,
    refreshKey: Int,
): ActivityFeed {
    val connection by HermesWsClient.connectionStatus.collectAsStateWithLifecycle()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val profileKey = remember(profiles) { profiles.map { it.name to it.title } }
    var feed by remember(scope, profileKey) { mutableStateOf(ActivityFeed()) }
    LaunchedEffect(scope, profileKey, connection, lifecycle, refreshKey) {
        val owner = scope ?: return@LaunchedEffect
        if (connection != ConnectionStatus.CONNECTED) {
            if (!feed.loaded) feed = ActivityFeed(loaded = false, failed = true)
            return@LaunchedEffect
        }
        val targets = profileKey.map { ActivityProfile(it.first, it.second) }
        val ticks =
            flow {
                while (true) {
                    emit(Unit)
                    delay(ACTIVITY_REFRESH_MS)
                }
            }
        val turnChanges =
            HermesWsClient.events
                .filter { event ->
                    event is WsEvent.GatewayReady ||
                        event is WsEvent.ApprovalRequest ||
                        event is WsEvent.ServerRequestCancelled ||
                        event is WsEvent.ClarifyRequest ||
                        event is WsEvent.ClarifyExpire ||
                        event is WsEvent.MessageStart ||
                        event is WsEvent.MessageComplete ||
                        event is WsEvent.MessageDone
                }.map { Unit }
        val sharedChanges =
            ChangeEventHub.events
                .filter { it.type == ChangeEvents.SESSIONS || it.type == ChangeEvents.CRON }
                .map { Unit }
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            merge(ticks, turnChanges, sharedChanges).conflate().collect {
                val generation = HermesWsClient.connectionGeneration
                val fetched =
                    loadActivityFeed(
                        profiles = targets,
                        nowSeconds = System.currentTimeMillis() / 1000.0,
                        dayStart =
                            LocalDate
                                .now()
                                .atStartOfDay(ZoneId.systemDefault())
                                .toEpochSecond()
                                .toDouble(),
                        activeSessions = { profile ->
                            quiet {
                                SessionLiveStatusDecoder.decodeResponse(
                                    HermesWsClient.callOnSocket(
                                        method = RpcMethods.SESSION_ACTIVE_LIST,
                                        params = SessionActiveListParams(profile = profile),
                                        expectedOwner = owner,
                                        expectedGeneration = generation,
                                        timeoutMs = ACTIVITY_TIMEOUT_MS,
                                        suppressErrorEvent = true,
                                    ),
                                )
                            }
                        },
                        pendingApprovals = { profile, runtimeId ->
                            parsePendingApprovalRows(
                                quiet {
                                    HermesWsClient.callOnSocket(
                                        method = RpcMethods.APPROVAL_PENDING,
                                        params = ApprovalPendingParams(sessionId = runtimeId, profile = profile),
                                        expectedOwner = owner,
                                        expectedGeneration = generation,
                                        timeoutMs = ACTIVITY_TIMEOUT_MS,
                                        suppressErrorEvent = true,
                                    )
                                },
                            )
                        },
                        recentSessions = { profile ->
                            withTimeoutOrNull(ACTIVITY_TIMEOUT_MS) {
                                safeApiRead(retries = 0) {
                                    ApiClient.hermesApi.getSessions(
                                        limit = ACTIVITY_SESSION_LIMIT,
                                        scope = owner,
                                        profile = profile,
                                    )
                                }
                            }.let { result -> (result as? NetworkResult.Success)?.data?.sessions }
                        },
                        cronJobs = { profile ->
                            withTimeoutOrNull(ACTIVITY_TIMEOUT_MS) {
                                safeApiRead(retries = 0) {
                                    ApiClient.hermesApi.getCronJobs(profile = profile, scope = owner)
                                }
                            }.let { result -> (result as? NetworkResult.Success)?.data }
                        },
                    )
                if (AuthManager.currentDataScope() == owner &&
                    HermesWsClient.connectionGeneration == generation
                ) {
                    feed = fetched
                    if (targets.isNotEmpty()) StatusWidgets.publish(owner, fetched)
                }
            }
        }
    }
    return feed
}

/** Answers one approval from the activity card: `once` for allow, `deny` for deny. */
internal suspend fun respondActivityApproval(
    scope: DataScope,
    approval: ActivityApproval,
    allow: Boolean,
): Boolean {
    val requestId = approval.requestId ?: return false
    val generation = HermesWsClient.connectionGeneration
    val result =
        quiet {
            HermesWsClient.callOnSocket(
                method = RpcMethods.APPROVAL_RESPOND,
                params =
                    ApprovalRespondParams(
                        sessionId = approval.runtimeSessionId,
                        choice = if (allow) "once" else "deny",
                        all = false,
                        requestId = requestId,
                    ),
                expectedOwner = scope,
                expectedGeneration = generation,
                timeoutMs = ACTIVITY_RESPOND_TIMEOUT_MS,
                suppressErrorEvent = true,
            )
        } ?: return false
    return isApprovalAnswered(result)
}

/** Pauses or resumes a routine/watch from the activity card, without touching the active bot. */
internal suspend fun setActivityTaskPaused(
    scope: DataScope,
    task: ActivityTask,
    paused: Boolean,
): Boolean {
    val generation = HermesWsClient.connectionGeneration
    val result =
        quiet {
            safeApiCall {
                if (paused) {
                    ApiClient.hermesApi.pauseCronJob(
                        id = task.jobId,
                        profile = task.profileName,
                        scope = scope,
                    )
                } else {
                    ApiClient.hermesApi.resumeCronJob(
                        id = task.jobId,
                        profile = task.profileName,
                        scope = scope,
                    )
                }
            }
        }
    return result is NetworkResult.Success &&
        AuthManager.currentDataScope()?.connectionOwner() == scope.connectionOwner() &&
        HermesWsClient.connectionGeneration == generation
}

/** True when the gateway resolved the approval now or already answered it (the card is gone). */
internal fun isApprovalAnswered(result: JsonElement?): Boolean {
    val obj = result as? JsonObject ?: return false
    val resolved =
        (obj["resolved"] as? JsonPrimitive)?.let { it.intOrNull ?: if (it.booleanOrNull == true) 1 else 0 } ?: 0
    val status = (obj["status"] as? JsonPrimitive)?.content
    return resolved > 0 || status == "resolved" || status == "already_resolved"
}

/** Switches to [profileName] and opens [sessionId], optionally focused on [approvalId]. */
internal suspend fun openActivityTarget(
    scope: DataScope,
    profileName: String,
    sessionId: String,
    approvalId: String? = null,
): Boolean {
    if (AuthManager.currentDataScope()?.connectionOwner() != scope.connectionOwner()) return false
    val result = ProfileSwitchCoordinator.switchProfile(profileName, expectedConnection = scope.connectionOwner())
    val target = AuthManager.currentDataScope()
    if (result !is NetworkResult.Success ||
        target?.connectionOwner() != scope.connectionOwner() ||
        target.activeProfileId != profileName
    ) {
        return false
    }
    if (approvalId != null) {
        NavigationController.openChatAttention(sessionId, target, approvalId)
    } else {
        NavigationController.openChatSession(sessionId, scope = target)
    }
    return true
}

private suspend fun <T> quiet(read: suspend () -> T): T? =
    try {
        read()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }
