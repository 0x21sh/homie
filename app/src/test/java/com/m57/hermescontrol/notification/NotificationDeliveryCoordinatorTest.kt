package com.m57.hermescontrol.notification

import android.content.Context
import com.m57.hermescontrol.data.local.DataScope
import com.m57.hermescontrol.data.local.NotificationDeliveryDao
import com.m57.hermescontrol.data.local.NotificationDeliveryEntity
import com.m57.hermescontrol.data.local.NotificationDeliveryState
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationDeliveryCoordinatorTest {
    private val dao = mockk<NotificationDeliveryDao>()
    private val context = mockk<Context>()
    private val owner = DataScope("phone-gateway", "https://agent.example", "default")
    private val event =
        NotificationEvent(owner, "epoch", replyCompletionSourceKey("chat", "admission"), "reply", "chat")
    private var epoch: String? = "epoch"
    private val dispatcher = NotificationDeliveryCoordinator({ dao }, { epoch })
    private var state: String? = null

    init {
        coEvery { dao.insertIgnore(any<NotificationDeliveryEntity>()) } answers {
            if (state == null) {
                state = firstArg<NotificationDeliveryEntity>().state
                1L
            } else {
                -1L
            }
        }
        coEvery { dao.transitionState(event.scopeKey, event.enrollment, event.sourceKey, any(), any()) } answers {
            if (state == arg<String>(3)) {
                state = arg<String>(4)
                1
            } else {
                0
            }
        }
    }

    @Test
    fun liveAndReceiptDoNotBothPost() =
        runBlocking {
            var posts = 0
            val result =
                List(2) {
                    async {
                        dispatcher.deliver(context, event, { true }) {
                            ++posts
                            true
                        }
                    }
                }.map { it.await() }.toSet()
            assertEquals(setOf(DeliveryResult.POSTED, DeliveryResult.ALREADY_OBSERVED), result)
            assertEquals(1, posts)
        }

    @Test
    fun revokedOwnerCannotPostOrRecordTheEvent() =
        runBlocking {
            epoch = "replacement"
            assertEquals(
                DeliveryResult.SUPPRESSED,
                dispatcher.deliver(context, event, { true }) { error("must not post") },
            )
            assertEquals(null, state)
        }

    @Test
    fun retiredEnrollmentCancelsCardsAndPurgesOnlyThatEnrollment() =
        runBlocking {
            coEvery { dao.purgeEnrollment("old") } returns Unit
            var cardsCancelled = false
            dispatcher.retireEnrollment(context, "old") { cardsCancelled = true }
            assertTrue(cardsCancelled)
            coVerify(exactly = 1) { dao.purgeEnrollment("old") }
            coVerify(exactly = 0) { dao.purgeEnrollment("epoch") }
        }

    @Test
    fun mutedBotSuppressesActivityButStillAlertsApprovalRequests() =
        runBlocking {
            val mutedOwner = owner
            val muted =
                NotificationDeliveryCoordinator(
                    { dao },
                    { epoch },
                ) { eventOwner, kind ->
                    eventOwner == mutedOwner && !isBotNotificationMuteExemptKind(kind)
                }
            var posts = 0
            assertEquals(
                DeliveryResult.SUPPRESSED,
                muted.deliver(context, event, { true }) {
                    posts++
                    true
                },
            )
            assertEquals(NotificationDeliveryState.SUPPRESSED, state)
            assertEquals(0, posts)

            // A later replay of the muted event stays deduplicated instead of surfacing after unmute.
            assertEquals(
                DeliveryResult.ALREADY_OBSERVED,
                muted.deliver(context, event, { true }) {
                    posts++
                    true
                },
            )
            assertEquals(0, posts)

            val approvalEvent = event.copy(kind = "approval", sourceKey = "approval-request")
            var approvalState: String? = null
            val approvalDao =
                mockk<NotificationDeliveryDao>().apply {
                    coEvery { insertIgnore(any<NotificationDeliveryEntity>()) } answers {
                        if (approvalState == null) {
                            approvalState = firstArg<NotificationDeliveryEntity>().state
                            1L
                        } else {
                            -1L
                        }
                    }
                    coEvery {
                        transitionState(
                            approvalEvent.scopeKey,
                            approvalEvent.enrollment,
                            approvalEvent.sourceKey,
                            any(),
                            any(),
                        )
                    } answers {
                        if (approvalState == arg<String>(3)) {
                            approvalState = arg<String>(4)
                            1
                        } else {
                            0
                        }
                    }
                }
            val approvalCoordinator =
                NotificationDeliveryCoordinator(
                    { approvalDao },
                    { epoch },
                ) { eventOwner, kind ->
                    eventOwner == mutedOwner && !isBotNotificationMuteExemptKind(kind)
                }
            assertEquals(
                DeliveryResult.POSTED,
                approvalCoordinator.deliver(context, approvalEvent, { true }) {
                    posts++
                    true
                },
            )
            assertEquals(1, posts)
        }

    @Test
    fun approvalKindsAreExemptButNormalKindsAreNot() {
        assertTrue(isBotNotificationMuteExemptKind("approval"))
        assertTrue(isBotNotificationMuteExemptKind("clarify"))
        assertTrue(isBotNotificationMuteExemptKind("question"))
        assertTrue(isBotNotificationMuteExemptKind("credential"))
        assertTrue(isBotNotificationMuteExemptKind("approval_request"))
        assertFalse(isBotNotificationMuteExemptKind("reply"))
        assertFalse(isBotNotificationMuteExemptKind("cron:ok:rev"))
        assertFalse(isBotNotificationMuteExemptKind("kanban"))
    }

    @Test
    fun crashAfterClaimDoesNotRecreateMissingCard() =
        runBlocking {
            state = NotificationDeliveryState.CLAIMED
            assertEquals(
                DeliveryResult.ALREADY_OBSERVED,
                dispatcher.deliver(context, event, { true }) { error("must not post") },
            )
            assertEquals(NotificationDeliveryState.AMBIGUOUS, state)
        }
}
