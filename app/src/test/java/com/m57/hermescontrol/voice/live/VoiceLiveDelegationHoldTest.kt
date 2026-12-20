package com.m57.hermescontrol.voice.live

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * GPT-Live opens `delegation.created` without request text, often before the rest of the user's
 * transcript has arrived. These tests pin the hold that turns that into a prompt (bug: the voice
 * says it will do the work and nothing ever reaches Hermes).
 */
class VoiceLiveDelegationHoldTest {
    private val clock = ManualScheduler()
    private val host = RecordingHost()
    private val lines = mutableListOf<String>()
    private val hold =
        VoiceLiveDelegationHold(
            host = host,
            scheduler = clock,
            log = { lines += it },
        )

    private fun userSays(text: String) {
        val now = clock.now()
        host.transcript +=
            LiveTranscriptFragment(
                speaker = LiveSpeaker.USER,
                text = text,
                startMs = now - 400L,
                endMs = now,
                utterance = hold.openUtterance(),
            )
        hold.heardUser(text)
    }

    private fun voiceSays(text: String) {
        val now = clock.now()
        host.transcript +=
            LiveTranscriptFragment(
                speaker = LiveSpeaker.ASSISTANT,
                text = text,
                startMs = now,
                endMs = now,
            )
        hold.heardVoice(text)
    }

    private fun promptOf(
        context: List<LiveTranscriptFragment>,
        delegatedThrough: LiveTranscriptFragment? = null,
    ): String = LiveVoicePromptBuilder.delegationPrompt(context, delegatedThrough).prompt

    @Test
    fun `delegation opened before the transcript settles still carries the request`() {
        userSays("Prüf bitte die Preise für Tee")
        // GPT-Live opens the delegation on the pause, before the rest of the words land.
        hold.delegationCreated("del-1")
        assertEquals(0, host.delegations.size)

        userSays(" und speicher das als Datei")
        clock.advanceBy(VoiceLiveDelegationHold.DELEGATION_SETTLE_MS)

        assertEquals(1, host.delegations.size)
        val delegation = host.delegations.single()
        assertEquals("del-1", delegation.id)
        assertEquals("Prüf bitte die Preise für Tee und speicher das als Datei", promptOf(delegation.context))
        assertTrue(hold.settled())
    }

    @Test
    fun `hold gives up after its maximum and hands over what it has`() {
        userSays("Recherchiere drei Anbieter")
        hold.delegationCreated("del-2")

        // The user keeps talking, so each fragment re-arms the hold — but only up to its ceiling.
        repeat(9) { index ->
            clock.advanceBy(700L)
            userSays(" und noch etwas Nummer ${index + 1}")
            assertTrue(host.delegations.isEmpty())
        }
        clock.advanceBy(VoiceLiveDelegationHold.DELEGATION_SETTLE_MS)

        assertEquals(1, host.delegations.size)
        assertTrue(promptOf(host.delegations.single().context).startsWith("Recherchiere drei Anbieter"))
    }

    @Test
    fun `a delegation with the utterance already settled is handed over at once`() {
        userSays("Wie warm wird es morgen")
        clock.advanceBy(VoiceLiveDelegationHold.ASIDE_SETTLE_MS)

        hold.delegationCreated("del-3")

        assertEquals(1, host.delegations.size)
        assertEquals("del-3", host.delegations.single().id)
        assertEquals("Wie warm wird es morgen", promptOf(host.delegations.single().context))
    }

    @Test
    fun `promise without a delegation recovers the request after three seconds`() {
        userSays("Such mir ein Rezept für Kürbissuppe")
        clock.advanceBy(VoiceLiveDelegationHold.ASIDE_SETTLE_MS)
        voiceSays("Ja, mach ich, ich schaue mal nach.")
        assertEquals(0, host.delegations.size)

        clock.advanceBy(VoiceLiveDelegationHold.PROMISE_RECOVERY_MS - 1L)
        assertEquals(0, host.delegations.size)

        clock.advanceBy(1L)

        assertEquals(1, host.delegations.size)
        val recovered = host.delegations.single()
        assertEquals("recovered_1", recovered.id)
        assertEquals("Such mir ein Rezept für Kürbissuppe", promptOf(recovered.context))
        assertEquals(listOf("recovered_1"), host.recoveredIds)
        // The vendor never opened this one, so its frames carry no delegation id at all.
        assertNull(hold.wireId("recovered_1"))
    }

    @Test
    fun `a late vendor delegation joins the running recovery instead of submitting twice`() {
        userSays("Bestell bitte zwei Kilo Kaffee")
        clock.advanceBy(VoiceLiveDelegationHold.ASIDE_SETTLE_MS)
        voiceSays("Klar, das mache ich.")
        clock.advanceBy(VoiceLiveDelegationHold.PROMISE_RECOVERY_MS)
        assertEquals(1, host.delegations.size)

        clock.advanceBy(1_000L)
        assertTrue(hold.joinsRecovery("del-late"))

        // No second turn, and the recovered turn's frames now go out under the vendor id.
        assertEquals(1, host.delegations.size)
        assertEquals("del-late", hold.wireId("recovered_1"))
    }

    @Test
    fun `a vendor delegation after the user said something new does not join`() {
        userSays("Bestell bitte zwei Kilo Kaffee")
        clock.advanceBy(VoiceLiveDelegationHold.ASIDE_SETTLE_MS)
        voiceSays("Klar, das mache ich.")
        clock.advanceBy(VoiceLiveDelegationHold.PROMISE_RECOVERY_MS)
        assertEquals(1, host.delegations.size)

        userSays("Nein, lieber drei Kilo")
        assertFalse(hold.joinsRecovery("del-late"))
        assertEquals(1, host.delegations.size)
        assertNull(hold.wireId("recovered_1"))
    }

    @Test
    fun `an answer without a promise never recovers`() {
        userSays("Wie spät ist es in Tokio")
        clock.advanceBy(VoiceLiveDelegationHold.ASIDE_SETTLE_MS)
        voiceSays("In Tokio ist es jetzt kurz nach Mitternacht.")

        clock.advanceBy(VoiceLiveDelegationHold.PROMISE_RECOVERY_MS)

        assertTrue(host.delegations.isEmpty())
        assertTrue(host.recoveredIds.isEmpty())
    }

    @Test
    fun `an utterance during a running task is handed to it as an aside`() {
        userSays("Plan die Reise nach Rom")
        clock.advanceBy(VoiceLiveDelegationHold.ASIDE_SETTLE_MS)
        hold.delegationCreated("del-task")
        clock.advanceBy(VoiceLiveDelegationHold.DELEGATION_SETTLE_MS)
        assertEquals(1, host.delegations.size)
        host.active = "del-task"

        userSays("Nimm doch Paris")
        clock.advanceBy(VoiceLiveDelegationHold.ASIDE_SETTLE_MS)

        assertEquals(2, host.delegations.size)
        val aside = host.delegations.last()
        assertEquals("del-task", aside.id)
        assertEquals(VoiceLiveDelegationAction.ASIDE, aside.options?.action)
        assertEquals("Nimm doch Paris", aside.options?.request)
    }

    @Test
    fun `dispose drops a held delegation`() {
        userSays("Mach mir eine Liste")
        hold.delegationCreated("del-9")
        hold.dispose()
        clock.advanceBy(VoiceLiveDelegationHold.DELEGATION_HOLD_MAX_MS * 2L)

        assertTrue(host.delegations.isEmpty())
    }

    private data class RecordedDelegation(
        val id: String,
        val context: List<LiveTranscriptFragment>,
        val options: VoiceLiveDelegationOptions?,
    )

    private inner class RecordingHost : DelegationHoldHost {
        val transcript = mutableListOf<LiveTranscriptFragment>()
        val delegations = mutableListOf<RecordedDelegation>()
        val recoveredIds = mutableListOf<String>()
        var active: String? = null

        override fun activeDelegationId(): String? = active

        override fun asideExpired() = Unit

        override fun delegationRecovered(id: String) {
            recoveredIds += id
            active = id
        }

        override fun finalized(): Boolean = false

        override fun contextWindow(): List<LiveTranscriptFragment> =
            LiveVoicePromptBuilder.contextWindow(transcript.toList())

        override fun onDelegation(
            id: String,
            context: List<LiveTranscriptFragment>,
            options: VoiceLiveDelegationOptions?,
        ) {
            delegations += RecordedDelegation(id, context, options)
            active = id
        }
    }

    /** Virtual clock: callbacks run only when [advanceBy] reaches their deadline, in order. */
    private class ManualScheduler : HoldScheduler {
        private var current = 1_000_000L
        private var sequence = 0L
        private val queue = mutableListOf<Task>()

        private class Task(
            val at: Long,
            val order: Long,
            var cancelled: Boolean = false,
            val block: () -> Unit,
        )

        override fun now(): Long = current

        override fun after(
            delayMs: Long,
            block: () -> Unit,
        ): HoldTimer {
            val task = Task(at = current + delayMs, order = sequence++, block = block)
            queue += task
            return HoldTimer { task.cancelled = true }
        }

        fun advanceBy(deltaMs: Long) {
            val target = current + deltaMs
            while (true) {
                val next =
                    queue
                        .filter { !it.cancelled && it.at <= target }
                        .minWithOrNull(compareBy({ it.at }, { it.order })) ?: break
                queue.remove(next)
                current = maxOf(current, next.at)
                next.block()
            }
            current = target
            queue.removeAll { it.cancelled }
        }
    }
}
