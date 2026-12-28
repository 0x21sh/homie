package com.m57.hermescontrol.voice.live

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * GPT-Live's spoken results (`session.commentary.append`), one reading at a time. Port of the
 * desktop's `voice-live-commentary.ts`.
 *
 * An append that reaches GPT-Live while it is already voicing the previous one is acknowledged
 * but never said, so a Hermes result streamed sentence by sentence lost everything after its first
 * sentence (and a result arriving while the voice still talked was lost whole). An append sent
 * before the voice starts on the previous one joins that reading, so only what arrives once the
 * voice is talking waits here, and goes out as one append when the voice has gone quiet. The
 * vendor has no response lifecycle events for this, so the voice's own output (its transcript and
 * audio) is the signal.
 */
internal class LiveCommentaryQueue(
    private val scope: CoroutineScope,
    private val send: (delegationId: String?, content: String) -> Unit,
    private val nowMs: () -> Long = System::currentTimeMillis,
    private val quietMs: Long = COMMENTARY_QUIET_MS,
    private val startMs: Long = COMMENTARY_START_MS,
    private val pollMs: Long = POLL_MS,
) {
    private data class Queued(
        val delegationId: String?,
        val content: String,
    )

    private class Reading(
        val delegationId: String?,
        var heard: Boolean,
        val since: Long,
    )

    private val lock = Any()
    private val queue = ArrayDeque<Queued>()
    private var reading: Reading? = null
    private var lastVoiceAt = 0L
    private var timer: Job? = null

    /** Hand [content] to the voice now, or once it has finished the reading it is voicing. */
    fun say(
        delegationId: String?,
        content: String,
    ) {
        val sendNow =
            synchronized(lock) {
                if (reading?.heard == true) {
                    queue.addLast(Queued(delegationId, content))
                    false
                } else {
                    startLocked(delegationId)
                    true
                }
            }
        if (sendNow) send(delegationId, content)
        arm()
    }

    /** The voice is producing output (a transcript delta, or audio on its track). */
    fun voiceHeard() {
        synchronized(lock) {
            lastVoiceAt = nowMs()
            reading?.heard = true
        }
    }

    /** A newer delegation took over: what is queued for any other one is never said. */
    fun keepOnly(delegationId: String) {
        synchronized(lock) { queue.removeAll { it.delegationId != delegationId } }
    }

    /** The request changed: discard the rest of the old reading. */
    fun clear() {
        synchronized(lock) { queue.clear() }
    }

    fun dispose() {
        synchronized(lock) {
            queue.clear()
            reading = null
            timer?.cancel()
            timer = null
        }
    }

    internal val queuedCount: Int
        get() = synchronized(lock) { queue.size }

    private fun startLocked(delegationId: String?) {
        val current = reading
        if (current == null || current.delegationId != delegationId) {
            reading = Reading(delegationId, heard = false, since = nowMs())
        }
    }

    private fun arm() {
        synchronized(lock) {
            if (timer?.isActive == true) return
            timer =
                scope.launch {
                    while (isActive) {
                        delay(pollMs)
                        if (!poll()) break
                    }
                }
        }
    }

    /** One tick; false once there is nothing left to watch. */
    private fun poll(): Boolean {
        val next: Queued
        val batchContent: String
        synchronized(lock) {
            val now = nowMs()
            val current = reading
            if (current != null &&
                (if (current.heard) now - lastVoiceAt < quietMs else now - current.since < startMs)
            ) {
                return true
            }
            reading = null
            val head = queue.firstOrNull()
            if (head == null) {
                timer = null
                return false
            }
            // Everything queued for that delegation is one reading.
            val batch = queue.filter { it.delegationId == head.delegationId }
            queue.removeAll { it.delegationId == head.delegationId }
            next = head
            batchContent = batch.joinToString(" ") { it.content }
            startLocked(next.delegationId)
        }
        send(next.delegationId, batchContent)
        return true
    }

    companion object {
        /** Quiet after the voice's last output before its reading counts as over. */
        const val COMMENTARY_QUIET_MS = 700L

        /** A reading the voice never started stops holding the queue after this long. */
        const val COMMENTARY_START_MS = 2_500L
        const val POLL_MS = 100L
    }
}
