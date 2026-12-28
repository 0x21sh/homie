package com.m57.hermescontrol.voice.live

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** A scheduled hold callback; [cancel] is safe on a timer that already fired. */
fun interface HoldTimer {
    fun cancel()
}

/** Timer source for [VoiceLiveDelegationHold]. Tests substitute a manual clock and queue. */
interface HoldScheduler {
    fun now(): Long

    /** Run [block] once after [delayMs] (0 = as soon as possible). */
    fun after(
        delayMs: Long,
        block: () -> Unit,
    ): HoldTimer
}

/** Production [HoldScheduler]: the call's coroutine scope and wall-clock time. */
class CoroutineHoldScheduler(
    private val scope: CoroutineScope,
) : HoldScheduler {
    override fun now(): Long = System.currentTimeMillis()

    override fun after(
        delayMs: Long,
        block: () -> Unit,
    ): HoldTimer {
        val job: Job =
            scope.launch {
                if (delayMs > 0L) delay(delayMs)
                block()
            }
        return HoldTimer { job.cancel() }
    }
}

/** What the hold reads from — and hands delegations to — the GPT-Live session that owns it. */
interface DelegationHoldHost {
    /** The delegation Hermes is answering now; an unclaimed utterance goes to it as an `aside`. */
    fun activeDelegationId(): String?

    /** The uncertain reading of an aside was dropped; the session stops holding its speech back. */
    fun asideExpired()

    /** A hand-off the voice promised and never opened now runs as [id] (`recovered_*`). */
    fun delegationRecovered(id: String)

    /** The session closed: nothing more is handed to the hold. */
    fun finalized(): Boolean

    /** The recent transcript window, newest last. */
    fun contextWindow(): List<LiveTranscriptFragment>

    /** Hand a settled request to Hermes. */
    fun onDelegation(
        id: String,
        context: List<LiveTranscriptFragment>,
        options: VoiceLiveDelegationOptions?,
    )
}

/**
 * GPT-Live utterance tracking and the delegation hold, ported from the desktop's
 * `apps/desktop/src/lib/voice-live-utterance-hold.ts`.
 *
 * GPT-Live opens its hand-off on a short pause, and its `delegation.created` event carries no request
 * text, so the request has to be read off the transcript — which trails the audio. This class keeps
 * the user's utterance open until it settles, holds a delegation opened while they may still be
 * talking (1.5 s quiet, at most 8 s), and recovers a hand-off the voice only promised in words
 * (3 s after its last word, `recovered_N`, joined by a late vendor delegation within 5 s).
 */
class VoiceLiveDelegationHold(
    private val host: DelegationHoldHost,
    private val scheduler: HoldScheduler,
    private val log: (String) -> Unit = {},
    private val asideSettleMs: Long = ASIDE_SETTLE_MS,
    private val delegationSettleMs: Long = DELEGATION_SETTLE_MS,
    private val delegationHoldMaxMs: Long = DELEGATION_HOLD_MAX_MS,
    private val promiseRecoveryMs: Long = PROMISE_RECOVERY_MS,
    private val recoveryJoinMs: Long = RECOVERY_JOIN_MS,
    private val promisesWork: (String) -> Boolean = LiveVoicePromptBuilder::promisesWork,
    private val isRequestWords: (String) -> Boolean = LiveVoicePromptBuilder::isRequestWords,
) {
    private val lock = Any()

    /** The user's open utterance so far, its number, and its settle timer. */
    private val utterance = StringBuilder()
    private var utteranceId = 0
    private var utteranceTimer: HoldTimer? = null
    private val asideTimers = mutableSetOf<HoldTimer>()
    private var lastUserAt = 0L

    /** The newest utterance nobody claimed, and what the voice said since the user last spoke. */
    private var unclaimed: Int? = null
    private val replySinceUser = StringBuilder()
    private var recoveryTimer: HoldTimer? = null
    private var recoveredCount = 0

    private class RecoveryJoin(
        val at: Long,
        val id: String,
    ) {
        val said = StringBuilder()
    }

    private var recoveredJoin: RecoveryJoin? = null
    private val recoveredWire = mutableMapOf<String, String>()

    private class HeldDelegation(
        var id: String,
        val since: Long,
        var timer: HoldTimer?,
        val utterance: Int,
    )

    private var held: HeldDelegation? = null

    /** A settle or aside decision is still pending: speech queued behind it must wait. */
    val pending: Boolean
        get() = synchronized(lock) { utteranceTimer != null || asideTimers.isNotEmpty() }

    /** Every word the user said is already in [DelegationHoldHost.contextWindow]. */
    fun settled(): Boolean = synchronized(lock) { utteranceTimer == null && utterance.isEmpty() }

    /** The number of the utterance a user fragment belongs to: the open one, else a new one. */
    fun openUtterance(): Int =
        synchronized(lock) {
            if (utterance.isEmpty() && utteranceTimer == null) {
                utteranceId += 1
            }
            utteranceId
        }

    /** A transcript fragment of the user's words. */
    fun heardUser(text: String) {
        synchronized(lock) {
            lastUserAt = scheduler.now()

            // A late fragment of the same request keeps the voice's reply; a new utterance ends it.
            if (utterance.isEmpty() && utteranceTimer == null) {
                unclaimed = null
                replySinceUser.setLength(0)
            }

            clearRecoveryLocked()
            utterance.append(text)
            recoveredJoin?.said?.append(text)

            utteranceTimer?.cancel()
            utteranceTimer = scheduler.after(asideSettleMs) { settleUtterance() }
        }
    }

    /** The voice's own words — never text it was handed to read. */
    fun heardVoice(text: String) {
        synchronized(lock) { replySinceUser.append(text) }
        armRecovery()
    }

    /** A status question can settle before a correction: only replacing the reading retires them. */
    fun releaseAsides() {
        val timers = synchronized(lock) { asideTimers.toList().also { asideTimers.clear() } }
        timers.forEach { it.cancel() }
    }

    /**
     * GPT-Live treats a correction to the task it delegated as the client's to apply, so an utterance
     * that settles with no delegation while a task is active goes to that task as an `aside`.
     */
    private fun settleUtterance() {
        val snapshot =
            synchronized(lock) {
                if (held != null) {
                    // The delegation hold owns the utterance; its own timer closes it.
                    null
                } else {
                    SettledUtterance(
                        number = utteranceId,
                        request = closeUtteranceLocked(),
                        activeDelegationId = host.activeDelegationId(),
                    )
                }
            } ?: return

        val request = snapshot.request
        if (request.isEmpty()) return

        val active = snapshot.activeDelegationId
        if (active != null && !host.finalized()) {
            // Discard the uncertain reading after the maximum hold, as the desktop does.
            val timer = scheduler.after(delegationHoldMaxMs) { host.asideExpired() }
            synchronized(lock) { asideTimers += timer }
            log("aside id=$active utterance=${snapshot.number} chars=${request.length} outcome=sent")
            try {
                host.onDelegation(
                    active,
                    host.contextWindow(),
                    VoiceLiveDelegationOptions(
                        request = request,
                        action = VoiceLiveDelegationAction.ASIDE,
                        utterance = snapshot.number,
                    ),
                )
            } finally {
                timer.cancel()
                synchronized(lock) { asideTimers -= timer }
            }
            return
        }

        synchronized(lock) { unclaimed = snapshot.number }
        armRecovery()
    }

    /** One check, [promiseRecoveryMs] after the voice's last word: work promised and never handed off? */
    private fun armRecovery() {
        synchronized(lock) {
            clearRecoveryLocked()
            val utterance = unclaimed ?: return
            if (replySinceUser.isBlank()) return
            recoveryTimer = scheduler.after(promiseRecoveryMs) { recover(utterance) }
        }
    }

    private fun recover(expected: Int) {
        val outcome =
            synchronized(lock) {
                recoveryTimer = null
                val number = unclaimed
                when {
                    number != expected -> {
                        Recovered(null, 0)
                    }

                    host.activeDelegationId() != null -> {
                        Recovered(null, 0)
                    }

                    !promisesWork(replySinceUser.toString()) -> {
                        Recovered(null, replySinceUser.length)
                    }

                    else -> {
                        val words = replySinceUser.length
                        unclaimed = null
                        recoveredCount += 1
                        val id = RECOVERED_PREFIX + recoveredCount
                        recoveredJoin = RecoveryJoin(scheduler.now(), id)
                        Recovered(id, words)
                    }
                }
            }

        val id = outcome.id
        if (id == null) {
            log("recovery utterance=$expected outcome=skipped reason=no_promise words=${outcome.words}")
            return
        }
        if (host.finalized()) {
            log("recovery id=$id utterance=$expected outcome=skipped reason=finalized")
            return
        }
        log("recovery id=$id utterance=$expected outcome=recovered words=${outcome.words}")
        host.delegationRecovered(id)
        host.onDelegation(
            id,
            requestContext(host.contextWindow(), expected),
            VoiceLiveDelegationOptions(utterance = expected),
        )
    }

    private fun clearRecoveryLocked() {
        recoveryTimer?.cancel()
        recoveryTimer = null
    }

    /**
     * GPT-Live opened, late, the hand-off a recovery already submitted: the running turn answers it
     * and its frames then carry the vendor's id.
     */
    fun joinsRecovery(id: String): Boolean =
        synchronized(lock) {
            val recovered = recoveredJoin
            when {
                recovered == null -> {
                    false
                }

                scheduler.now() - recovered.at > recoveryJoinMs -> {
                    false
                }

                host.activeDelegationId() != recovered.id -> {
                    false
                }

                isRequestWords(recovered.said.toString()) -> {
                    false
                }

                else -> {
                    recoveredWire[recovered.id] = id
                    log("join id=${recovered.id} vendorId=$id outcome=joined")
                    true
                }
            }
        }

    /** The `delegation_id` a frame carries: a recovered hand-off runs as the session's own (null). */
    fun wireId(delegationId: String?): String? {
        if (delegationId == null || !delegationId.startsWith(RECOVERED_PREFIX)) return delegationId
        return synchronized(lock) { recoveredWire[delegationId] }
    }

    /** GPT-Live opened a delegation (possibly while the user may still be talking). */
    fun delegationCreated(id: String) {
        releaseAsides()
        val started =
            synchronized(lock) {
                unclaimed = null
                clearRecoveryLocked()

                val current = held
                val now = scheduler.now()
                when {
                    current != null -> {
                        current.id = id
                        true
                    }

                    now - lastUserAt < delegationSettleMs -> {
                        held = HeldDelegation(id = id, since = now, timer = null, utterance = utteranceId)
                        log("hold id=$id quietMs=${now - lastUserAt} outcome=held")
                        true
                    }

                    else -> {
                        openDelegationLocked(id, host.contextWindow(), source = "vendor", holdMs = 0L)
                        false
                    }
                }
            }

        if (started) {
            synchronized(lock) { armDelegationHoldLocked() }
        }
    }

    private fun armDelegationHoldLocked() {
        val current = held ?: return
        current.timer?.cancel()
        val now = scheduler.now()
        val wait =
            minOf(
                delegationSettleMs - (now - lastUserAt),
                delegationHoldMaxMs - (now - current.since),
            ).coerceAtLeast(0L)

        current.timer =
            scheduler.after(wait) {
                synchronized(lock) {
                    val stillHeld = held
                    when {
                        stillHeld == null -> {
                            Unit
                        }

                        scheduler.now() - lastUserAt < delegationSettleMs &&
                            scheduler.now() - stillHeld.since < delegationHoldMaxMs -> {
                            // Still talking: keep holding, and let their next words join the request.
                            armDelegationHoldLocked()
                        }

                        else -> {
                            held = null
                            openDelegationLocked(
                                stillHeld.id,
                                requestContext(host.contextWindow(), stillHeld.utterance),
                                source = "vendor",
                                holdMs = scheduler.now() - stillHeld.since,
                            )
                        }
                    }
                }
            }
    }

    /** The delegation owns what the user just said: words after it are a new utterance. */
    private fun openDelegationLocked(
        id: String,
        context: List<LiveTranscriptFragment>,
        source: String,
        holdMs: Long,
    ) {
        if (host.finalized()) return
        val number = utteranceId
        closeUtteranceLocked()
        log("open id=$id source=$source utterance=$number holdMs=$holdMs fragments=${context.size}")
        host.onDelegation(id, context, VoiceLiveDelegationOptions(utterance = number))
    }

    /** End the open utterance; returns its text (the settle reads it). Caller holds [lock]. */
    private fun closeUtteranceLocked(): String {
        utteranceTimer?.cancel()
        utteranceTimer = null
        val text = utterance.toString().replace(WHITESPACE, " ").trim()
        utterance.setLength(0)
        return text
    }

    /** The session closed: drop the open utterance's settle and any held delegation. */
    fun dispose() {
        releaseAsides()
        val timers =
            synchronized(lock) {
                val out = mutableListOf<HoldTimer>()
                clearRecoveryLocked()
                utteranceTimer?.let { out += it }
                utteranceTimer = null
                held?.timer?.let { out += it }
                held = null
                utterance.setLength(0)
                out
            }
        timers.forEach { it.cancel() }
    }

    private class SettledUtterance(
        val number: Int,
        val request: String,
        val activeDelegationId: String?,
    )

    private class Recovered(
        val id: String?,
        val words: Int,
    )

    companion object {
        /** Quiet after the user's last fragment before their utterance counts as finished. */
        const val ASIDE_SETTLE_MS: Long = 1_500L

        /** A delegation that arrives while the user may still be talking waits for this much quiet. */
        const val DELEGATION_SETTLE_MS: Long = 1_500L
        const val DELEGATION_HOLD_MAX_MS: Long = 8_000L

        /** A line that promised work and is followed by this much quiet never handed off. */
        const val PROMISE_RECOVERY_MS: Long = 3_000L

        /** A hand-off this soon after a recovery, with nothing new said, is that same request. */
        const val RECOVERY_JOIN_MS: Long = 5_000L

        /** The id a recovered hand-off runs under; the vendor never opened it, so it never goes on the wire. */
        const val RECOVERED_PREFIX: String = "recovered_"

        private val WHITESPACE = Regex("\\s+")

        /**
         * The request is the user's words, all of them, from where their utterance began: what the
         * voice said inside it is not part of the request.
         */
        fun requestContext(
            fragments: List<LiveTranscriptFragment>,
            utterance: Int,
        ): List<LiveTranscriptFragment> {
            val start = fragments.indexOfFirst { it.speaker == LiveSpeaker.USER && it.utterance == utterance }
            if (start < 0) return fragments
            return fragments.subList(0, start) +
                fragments.subList(start, fragments.size).filter { it.speaker == LiveSpeaker.USER }
        }
    }
}
