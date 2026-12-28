package com.m57.hermescontrol.voice.live

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LiveCommentaryQueueTest {
    private fun TestScope.queue(sent: MutableList<Pair<String?, String>>) =
        LiveCommentaryQueue(
            scope = backgroundScope,
            send = { id, content -> sent += id to content },
            nowMs = { testScheduler.currentTime },
        )

    @Test
    fun `result sentences arriving while the voice reads are sent once it goes quiet`() =
        runTest {
            val sent = mutableListOf<Pair<String?, String>>()
            val q = queue(sent)

            q.say("d1", "It is nine.")
            assertEquals(listOf("d1" to "It is nine."), sent)

            q.voiceHeard() // the voice starts reading
            q.say("d1", "You have two todos.")
            q.say("d1", "Both are due today.")
            assertEquals(1, sent.size) // held: GPT-Live drops appends made while it talks

            advanceTimeBy(300)
            q.voiceHeard()
            advanceTimeBy(300)
            runCurrent()
            assertEquals(1, sent.size) // still talking

            advanceTimeBy(1_000)
            runCurrent()
            assertEquals(listOf("d1" to "It is nine.", "d1" to "You have two todos. Both are due today."), sent)
            assertEquals(0, q.queuedCount)
        }

    @Test
    fun `appends before the voice starts join the reading in flight`() =
        runTest {
            val sent = mutableListOf<Pair<String?, String>>()
            val q = queue(sent)
            q.say("d1", "One.")
            q.say("d1", "Two.")
            assertEquals(listOf("d1" to "One.", "d1" to "Two."), sent)
        }

    @Test
    fun `a newer delegation drops what is queued for older ones`() =
        runTest {
            val sent = mutableListOf<Pair<String?, String>>()
            val q = queue(sent)
            q.say("d1", "Old start.")
            q.voiceHeard()
            q.say("d1", "Old rest.")
            q.keepOnly("d2")
            q.say("d2", "New answer.")
            advanceTimeBy(2_000)
            runCurrent()
            assertEquals(listOf("d1" to "Old start.", "d2" to "New answer."), sent)
        }

    @Test
    fun `an unheard reading stops holding the queue after the start timeout`() =
        runTest {
            val sent = mutableListOf<Pair<String?, String>>()
            val q = queue(sent)
            q.say("d1", "Never voiced.")
            q.clear()
            advanceTimeBy(LiveCommentaryQueue.COMMENTARY_START_MS + 200)
            runCurrent()
            q.say("d1", "Next.")
            assertEquals(listOf("d1" to "Never voiced.", "d1" to "Next."), sent)
        }
}
