package com.m57.hermescontrol.data.ws

import com.m57.hermescontrol.data.local.DataScope
import com.m57.hermescontrol.data.model.ActiveSessionsResponse
import com.m57.hermescontrol.data.ws.contract.ApprovalPendingParams
import com.m57.hermescontrol.data.ws.contract.RpcMethods
import com.m57.hermescontrol.data.ws.contract.SessionActiveListParams
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

internal data class InboxAttentionItem(
    val profile: CronInboxProfile,
    val sessionId: String,
    val title: String?,
    val lastActivity: Double,
    val approvalId: String?,
    val runtimeSessionId: String? = null,
)

internal data class InboxAttentionSnapshot(
    val items: List<InboxAttentionItem>,
    val incomplete: Boolean = false,
)

internal suspend fun loadInboxAttention(
    profiles: List<CronInboxProfile>,
    list: suspend (profile: String) -> ActiveSessionsResponse?,
    pendingApprovals: suspend (profile: String, runtimeId: String) -> List<String>?,
): InboxAttentionSnapshot =
    coroutineScope {
        val requests = Semaphore(3)
        val snapshots =
            profiles
                .map { profile ->
                    async {
                        val sessions =
                            requests.withPermit { list(profile.name) }
                                ?: return@async InboxAttentionSnapshot(emptyList(), incomplete = true)
                        val waiting = sessions.sessions.filter { it.status == "waiting" }
                        var incomplete = false
                        val items =
                            waiting.flatMap { session ->
                                val storedId =
                                    session.sessionKey?.trim()?.takeIf(String::isNotEmpty)
                                        ?: return@flatMap emptyList()
                                val runtimeId =
                                    session.id?.trim()?.takeIf(String::isNotEmpty)
                                        ?: return@flatMap emptyList()
                                val ids = requests.withPermit { pendingApprovals(profile.name, runtimeId) }
                                if (ids == null) {
                                    incomplete = true
                                    return@flatMap emptyList()
                                }
                                // With no approvals, opening the waiting chat can restore its clarification.
                                ids.ifEmpty { listOf(null) }.map { approvalId ->
                                    InboxAttentionItem(
                                        profile,
                                        storedId,
                                        session.title,
                                        session.lastActive ?: 0.0,
                                        approvalId,
                                        runtimeId,
                                    )
                                }
                            }
                        InboxAttentionSnapshot(items, incomplete)
                    }
                }.awaitAll()
        InboxAttentionSnapshot(
            items =
                snapshots
                    .flatMap { it.items }
                    .distinctBy { Triple(it.profile.name, it.sessionId, it.approvalId) }
                    .sortedByDescending { it.lastActivity },
            incomplete = snapshots.any { it.incomplete },
        )
    }

internal suspend fun readInboxAttention(
    scope: DataScope,
    generation: Int,
    profiles: List<CronInboxProfile>,
): InboxAttentionSnapshot =
    loadInboxAttention(
        profiles = profiles,
        list = { profile ->
            quietAttentionRead {
                SessionLiveStatusDecoder.decodeResponse(
                    HermesWsClient.callOnSocket(
                        method = RpcMethods.SESSION_ACTIVE_LIST,
                        params = SessionActiveListParams(profile = profile),
                        expectedOwner = scope,
                        expectedGeneration = generation,
                        timeoutMs = 3_000,
                        suppressErrorEvent = true,
                    ),
                )
            }
        },
        pendingApprovals = { profile, runtimeId ->
            quietAttentionRead {
                pendingApprovalIds(
                    HermesWsClient.callOnSocket(
                        method = RpcMethods.APPROVAL_PENDING,
                        params = ApprovalPendingParams(sessionId = runtimeId, profile = profile),
                        expectedOwner = scope,
                        expectedGeneration = generation,
                        timeoutMs = 3_000,
                        suppressErrorEvent = true,
                    ),
                )
            }
        },
    )

internal fun pendingApprovalIds(result: JsonElement): List<String>? =
    ((result as? JsonObject)?.get("approvals") as? JsonArray)?.mapNotNull { row ->
        ((row as? JsonObject)?.get("request_id") as? JsonPrimitive)
            ?.takeIf { it.isString }
            ?.content
            ?.takeIf(String::isNotBlank)
    }

private suspend fun <T> quietAttentionRead(read: suspend () -> T): T? =
    try {
        read()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }
