package com.m57.hermescontrol.notification

import android.content.Context
import com.m57.hermescontrol.data.local.DataScope
import com.m57.hermescontrol.data.local.NotificationDeliveryDao
import com.m57.hermescontrol.data.local.NotificationDeliveryEntity
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

/** Runs the real key choice against the real coordinator; only the ledger table is in memory. */
class CompletionDeliveryKeysTest {
    private val states = mutableMapOf<String, String>()
    private val dao =
        mockk<NotificationDeliveryDao>().also { dao ->
            coEvery { dao.insertIgnore(any<NotificationDeliveryEntity>()) } answers {
                val row = firstArg<NotificationDeliveryEntity>()
                if (states.putIfAbsent(row.sourceKey, row.state) == null) 1L else -1L
            }
            coEvery { dao.transitionState(any(), any(), any(), any(), any()) } answers {
                val key = arg<String>(2)
                if (states[key] == arg<String>(3)) {
                    states[key] = arg<String>(4)
                    1
                } else {
                    0
                }
            }
        }
    private val owner = DataScope("gw", "https://agent.example", "default")
    private val coordinator = NotificationDeliveryCoordinator({ dao }, { "epoch" })

    private suspend fun keys(
        latestRow: Int?,
        failed: Boolean = false,
        admissionId: String? = null,
        correlatedRowId: Int? = null,
        beforeMessageId: Int? = null,
    ) = completionDeliveryKeys(SESSION, failed, admissionId, correlatedRowId, beforeMessageId) { latestRow }

    /** Same rule as the service: without a key the notice is posted without asking the ledger. */
    private suspend fun deliver(keys: CompletionDeliveryKeys): DeliveryResult {
        val sourceKey = keys.sourceKey ?: return DeliveryResult.POSTED
        return coordinator.deliver(
            mockk<Context>(),
            NotificationEvent(owner, "epoch", sourceKey, "reply", SESSION),
            { true },
            aliasKeys = keys.aliasKeys,
        ) { true }
    }

    private suspend fun deliverPush(rowId: Int) =
        deliver(CompletionDeliveryKeys(replyMessageRowSourceKey(SESSION, rowId), listOf("connector-event:$rowId")))

    @Test
    fun failedTurnAfterAnAnnouncedReplyStillAlertsInTheOwnChat() =
        runBlocking {
            assertEquals(DeliveryResult.POSTED, deliver(keys(latestRow = 42, admissionId = "a1")))
            assertEquals(DeliveryResult.POSTED, deliver(keys(latestRow = 42, failed = true, admissionId = "a2")))
        }

    @Test
    fun failedTurnAfterAnAnnouncedReplyStillAlertsForAnotherSession() =
        runBlocking {
            assertEquals(DeliveryResult.POSTED, deliver(keys(latestRow = 42)))
            assertEquals(DeliveryResult.POSTED, deliver(keys(latestRow = 42, failed = true)))
        }

    @Test
    fun failedTurnDoesNotSpendTheOldRowKey() =
        runBlocking {
            deliver(keys(latestRow = 42, failed = true, admissionId = "a1"))
            assertEquals(DeliveryResult.POSTED, deliverPush(42))
        }

    @Test
    fun rowAtOrBelowTheTurnBoundaryIsNotUsed() =
        runBlocking {
            assertEquals(null, keys(latestRow = 41, beforeMessageId = 42).sourceKey)
            assertEquals(null, keys(latestRow = 42, beforeMessageId = 42).sourceKey)
            assertEquals(
                replyMessageRowSourceKey(SESSION, 43),
                keys(latestRow = 43, beforeMessageId = 42).sourceKey,
            )
        }

    @Test
    fun replyThatIsNotReadableYetStillAlerts() =
        runBlocking {
            assertEquals(DeliveryResult.POSTED, deliver(keys(latestRow = 42, admissionId = "a1")))
            assertEquals(
                DeliveryResult.POSTED,
                deliver(keys(latestRow = 42, admissionId = "a2", beforeMessageId = 43)),
            )
        }

    @Test
    fun liveConnectionThenPushAlertsOnce() =
        runBlocking {
            assertEquals(DeliveryResult.POSTED, deliver(keys(latestRow = 42, admissionId = "a1")))
            assertEquals(DeliveryResult.ALREADY_OBSERVED, deliverPush(42))
        }

    @Test
    fun pushThenLiveConnectionAlertsOnce() =
        runBlocking {
            assertEquals(DeliveryResult.POSTED, deliverPush(42))
            assertEquals(
                DeliveryResult.ALREADY_OBSERVED,
                deliver(keys(latestRow = null, admissionId = "a1", correlatedRowId = 42, beforeMessageId = 40)),
            )
            assertEquals(DeliveryResult.ALREADY_OBSERVED, deliver(keys(latestRow = 42)))
        }

    private companion object {
        const val SESSION = "chat"
    }
}
