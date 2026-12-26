package com.m57.hermescontrol.ui.chat

import android.util.Log
import com.m57.hermescontrol.data.local.DataScope
import com.m57.hermescontrol.data.model.AccountUsageResponse
import com.m57.hermescontrol.data.model.SessionDetailResponse
import com.m57.hermescontrol.data.model.UsageSnapshotResponse
import com.m57.hermescontrol.data.model.parseSlashUsageAccountUsage
import com.m57.hermescontrol.data.remote.NetworkResult
import com.m57.hermescontrol.data.remote.safeApiRead
import com.m57.hermescontrol.data.ws.ConnectionStatus
import com.m57.hermescontrol.data.ws.HermesWsClient
import com.m57.hermescontrol.data.ws.contract.RpcMethods
import com.m57.hermescontrol.data.ws.contract.SessionIdParams
import com.m57.hermescontrol.data.ws.contract.SlashExecParams
import retrofit2.Response
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import java.util.concurrent.atomic.AtomicLong

private const val ACCOUNT_USAGE_TAG = "ChatAccountUsage"
private const val ACCOUNT_USAGE_REFRESH_MS = 30_000L

/**
 * Fetches and caches account-level usage and per-session billing detail for
 * the active chat session without reaching into global auth or API singletons.
 */
internal class ChatAccountUsageDelegate(
    private val scope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher,
    private val wsClient: HermesWsClient,
    private val uiState: MutableStateFlow<ChatUiState>,
    private val currentDataScope: () -> DataScope?,
    private val activeProfileId: () -> String?,
    private val getRuntimeSessionId: () -> String?,
    private val getSessionGeneration: () -> Long,
    private val getSessionDetail: suspend (sessionId: String, profile: String?) -> Response<SessionDetailResponse>,
    private val nowMs: () -> Long = System::currentTimeMillis,
) {
    private var accountUsageJob: Job? = null
    private var accountUsageLastFetchKey: String? = null
    private var accountUsageLastFetchMs: Long = 0L
    private val accountUsageRequestSequence = AtomicLong(0L)

    private data class AccountUsageDetail(
        val costUsd: Double?,
        val costStatus: String?,
        val provider: String?,
    )

    private suspend fun fetchAccountUsage(runtimeId: String): AccountUsageResponse? {
        if (wsClient.sessionAuthority) {
            try {
                return wsClient.call(
                    RpcMethods.SESSION_ACCOUNT_USAGE,
                    SessionIdParams(runtimeId),
                    suppressErrorEvent = true,
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: HermesWsClient.HermesRpcException) {
                if (e.code != -32601) {
                    Log.d(ACCOUNT_USAGE_TAG, "account usage: session.account_usage failed (code=${e.code})")
                    return null
                }
                Log.d(
                    ACCOUNT_USAGE_TAG,
                    "account usage: session.account_usage unsupported (-32601), falling back to slash.exec",
                )
            } catch (e: Exception) {
                Log.d(ACCOUNT_USAGE_TAG, "account usage: session.account_usage failed: ${e.message}")
                return null
            }
        }
        return try {
            val result =
                wsClient.call(
                    RpcMethods.SLASH_EXEC,
                    SlashExecParams(sessionId = runtimeId, command = "usage"),
                    suppressErrorEvent = true,
                )
            val output = (result as? JsonObject)?.get("output")?.jsonPrimitive?.contentOrNull
            if (output == null) {
                Log.d(ACCOUNT_USAGE_TAG, "account usage: slash.exec /usage returned no output")
                return null
            }
            parseSlashUsageAccountUsage(output) ?: run {
                Log.d(ACCOUNT_USAGE_TAG, "account usage: slash.exec /usage had no account block for active route")
                AccountUsageResponse()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.d(ACCOUNT_USAGE_TAG, "account usage: slash.exec /usage failed: ${e.message}")
            null
        }
    }

    fun refreshAccountUsage() {
        val state = uiState.value
        val sessionId = state.currentSessionId ?: return
        val runtimeId = getRuntimeSessionId() ?: return
        if (wsClient.connectionStatus.value != ConnectionStatus.CONNECTED || !state.isSessionReady ||
            state.isAgentTyping
        ) {
            return
        }

        val dataScope = currentDataScope()
        val profile = dataScope?.activeProfileId ?: activeProfileId()
        val capturedGeneration = getSessionGeneration()
        val key =
            listOf(
                dataScope?.toString().orEmpty(),
                sessionId,
                runtimeId,
                capturedGeneration.toString(),
                state.currentSessionModel.orEmpty(),
                state.sessionUsage
                    ?.apiCalls
                    ?.toString()
                    .orEmpty(),
            ).joinToString("\u001f")
        val now = nowMs()
        if (key == accountUsageLastFetchKey && now - accountUsageLastFetchMs < ACCOUNT_USAGE_REFRESH_MS) return

        accountUsageLastFetchKey = key
        accountUsageLastFetchMs = now
        accountUsageJob?.cancel()
        val requestSequence = accountUsageRequestSequence.incrementAndGet()
        accountUsageJob =
            scope.launch(ioDispatcher) {
                val accountDeferred = async { fetchAccountUsage(runtimeId) }
                val detailDeferred =
                    async {
                        try {
                            when (
                                val detailResult =
                                    safeApiRead {
                                        getSessionDetail(sessionId, profile)
                                    }
                            ) {
                                is NetworkResult.Success -> {
                                    val detail = detailResult.data
                                    val actual = detail.actual_cost_usd?.takeIf { it.isFinite() && it >= 0.0 }
                                    val estimated = detail.estimated_cost_usd?.takeIf { it.isFinite() && it > 0.0 }
                                    val (costUsd, costStatus) =
                                        when {
                                            actual != null -> actual to "actual"
                                            estimated != null -> estimated to "estimated"
                                            else -> null to null
                                        }
                                    val provider = detail.billing_provider?.trim()?.takeIf { it.isNotBlank() }
                                    if (costUsd != null || provider != null) {
                                        AccountUsageDetail(
                                            costUsd = costUsd,
                                            costStatus = costStatus,
                                            provider = provider,
                                        )
                                    } else {
                                        null
                                    }
                                }

                                is NetworkResult.Failure -> {
                                    null
                                }
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            null
                        }
                    }
                val accountResult = accountDeferred.await()
                val detailInfo = detailDeferred.await()
                if (accountResult == null && detailInfo == null) return@launch
                uiState.update { current ->
                    if (
                        requestSequence != accountUsageRequestSequence.get() ||
                        current.currentSessionId != sessionId ||
                        getRuntimeSessionId() != runtimeId ||
                        getSessionGeneration() != capturedGeneration ||
                        currentDataScope() != dataScope
                    ) {
                        current
                    } else {
                        val updatedUsage =
                            if (detailInfo != null) {
                                val base = current.sessionUsage ?: UsageSnapshotResponse()
                                base.copy(
                                    provider = detailInfo.provider ?: base.provider,
                                    costUsd = detailInfo.costUsd ?: base.costUsd,
                                    costStatus = detailInfo.costStatus ?: base.costStatus,
                                )
                            } else {
                                current.sessionUsage
                            }
                        current.copy(
                            accountUsage = accountResult ?: current.accountUsage,
                            sessionUsage = updatedUsage,
                        )
                    }
                }
            }
    }

    fun cancelAccountUsageRefresh() {
        accountUsageJob?.cancel()
        accountUsageJob = null
        accountUsageLastFetchKey = null
        accountUsageLastFetchMs = 0L
        accountUsageRequestSequence.incrementAndGet()
    }
}
