package com.m57.hermescontrol.notification

import android.content.Context
import android.util.Log
import com.m57.hermescontrol.data.local.AuthManager
import com.m57.hermescontrol.data.local.DataScope
import com.m57.hermescontrol.data.local.HermesDatabase
import com.m57.hermescontrol.data.local.NotificationDeliveryDao
import com.m57.hermescontrol.data.local.NotificationDeliveryEntity
import com.m57.hermescontrol.data.local.NotificationDeliveryState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal data class NotificationEvent(
    val owner: DataScope,
    val enrollment: String,
    val sourceKey: String,
    val kind: String,
    val destinationKey: String,
    val observedAt: Long = System.currentTimeMillis(),
) {
    val scopeKey: String get() = owner.persistentKey("notifications")

    fun toLedgerRow() =
        NotificationDeliveryEntity(
            scopeKey,
            enrollment,
            sourceKey,
            kind,
            destinationKey,
            observedAt,
            NotificationDeliveryState.PENDING,
        )
}

internal enum class DeliveryResult {
    POSTED,
    ALREADY_OBSERVED,
    SUPPRESSED,
    UNAVAILABLE,
}

/** No network work inside the lock. Claim and post are serialized across the app's producers. */
internal class NotificationDeliveryCoordinator(
    private val store: suspend (Context) -> NotificationDeliveryDao,
    private val enrollment: (DataScope) -> String?,
    private val isMuted: (DataScope, String) -> Boolean = { _, _ -> false },
) {
    private val dispatch = Mutex()

    suspend fun deliver(
        context: Context,
        event: NotificationEvent,
        isEligible: () -> Boolean,
        alreadyActive: () -> Boolean = { false },
        aliasKeys: List<String> = emptyList(),
        post: () -> Boolean,
    ): DeliveryResult =
        dispatch.withLock {
            try {
                if (enrollment(event.owner) != event.enrollment ||
                    !isEligible()
                ) {
                    return@withLock DeliveryResult.SUPPRESSED
                }
                val dao = store(context)
                if (enrollment(event.owner) != event.enrollment ||
                    !isEligible()
                ) {
                    return@withLock DeliveryResult.SUPPRESSED
                }
                val allKeys = (listOf(event.sourceKey) + aliasKeys.filter { it.isNotBlank() }).distinct()
                allKeys.forEach { key ->
                    dao.insertIgnore(event.copy(sourceKey = key).toLedgerRow())
                }

                suspend fun transition(
                    key: String,
                    from: String,
                    to: String,
                ): Boolean = dao.transitionState(event.scopeKey, event.enrollment, key, from, to) == 1

                val claimedKeys = mutableListOf<String>()
                val alreadyObservedKeys = mutableListOf<String>()
                for (key in allKeys) {
                    if (transition(key, NotificationDeliveryState.PENDING, NotificationDeliveryState.CLAIMED)) {
                        claimedKeys.add(key)
                    } else {
                        alreadyObservedKeys.add(key)
                    }
                }

                if (alreadyObservedKeys.isNotEmpty()) {
                    // A previous process or another transport already claimed/posted one of the
                    // shared identities. Recover any already-claimed key and suppress newly claimed
                    // aliases so they don't stay stuck in CLAIMED.
                    val recoveredState =
                        if (alreadyActive()) NotificationDeliveryState.POSTED else NotificationDeliveryState.AMBIGUOUS
                    alreadyObservedKeys.forEach { key ->
                        transition(key, NotificationDeliveryState.CLAIMED, recoveredState)
                    }
                    claimedKeys.forEach { key ->
                        transition(key, NotificationDeliveryState.CLAIMED, NotificationDeliveryState.SUPPRESSED)
                    }
                    return@withLock DeliveryResult.ALREADY_OBSERVED
                }

                val posted =
                    if (enrollment(event.owner) != event.enrollment ||
                        !isEligible() ||
                        isMuted(event.owner, event.kind)
                    ) {
                        false
                    } else {
                        try {
                            post()
                        } catch (_: SecurityException) {
                            false
                        }
                    }
                val finalState =
                    if (posted) NotificationDeliveryState.POSTED else NotificationDeliveryState.SUPPRESSED
                claimedKeys.forEach { key ->
                    transition(key, NotificationDeliveryState.CLAIMED, finalState)
                }
                if (posted) DeliveryResult.POSTED else DeliveryResult.SUPPRESSED
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("NotificationDelivery", "Delivery unavailable: " + e.javaClass.simpleName)
                DeliveryResult.UNAVAILABLE
            }
        }

    /** Order a checkpoint transaction against sign-in retirement, without doing network work under the lock. */
    suspend fun recordIfCurrent(
        owner: DataScope,
        epoch: String,
        isEligible: () -> Boolean,
        record: suspend () -> Unit,
    ): Boolean =
        dispatch.withLock {
            if (enrollment(owner) != epoch || !isEligible()) return@withLock false
            record()
            true
        }

    internal suspend fun retireEnrollment(
        context: Context,
        epoch: String,
        cancelCards: () -> Unit,
    ) {
        dispatch.withLock {
            cancelCards()
            store(context).purgeEnrollment(epoch)
        }
    }

    companion object {
        val process =
            NotificationDeliveryCoordinator(
                { HermesDatabase.get(it).notificationDeliveryDao() },
                AuthManager::notificationEnrollment,
                ::isBotNotificationMutedForEvent,
            )
    }
}

/**
 * A muted bot suppresses ordinary activity alerts (replies, completions, cron,
 * Kanban, push deliveries) but never pending decisions: approvals, clarify and
 * credential requests still deserve attention.
 */
internal fun isBotNotificationMutedForEvent(
    owner: DataScope,
    kind: String,
): Boolean = !isBotNotificationMuteExemptKind(kind) && AuthManager.isBotNotificationMuted(owner)

internal fun isBotNotificationMuteExemptKind(kind: String): Boolean {
    val normalized = kind.substringBefore(':').trim().lowercase()
    if (normalized.isEmpty()) return false
    return ATTENTION_NOTIFICATION_KINDS.any { normalized.contains(it) }
}

private val ATTENTION_NOTIFICATION_KINDS =
    listOf(
        "approval",
        "clarify",
        "question",
        "request",
        "credential",
        "permission",
        "sudo",
        "secret",
        "vault",
    )

internal fun replyCompletionSourceKey(
    sessionId: String,
    admissionId: String,
): String = "reply:${sessionId.length}:$sessionId:$admissionId"

internal fun replyMessageRowSourceKey(
    sessionId: String,
    serverMessageId: Int,
): String = "reply-row:${sessionId.length}:$sessionId:$serverMessageId"
