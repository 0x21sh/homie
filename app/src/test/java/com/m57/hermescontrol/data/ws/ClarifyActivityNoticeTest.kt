package com.m57.hermescontrol.data.ws

import com.m57.hermescontrol.data.local.DataScope
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ClarifyActivityNoticeTest {
    @Test
    fun renewalOnlyAppliesToItsWaitingQuestionOnTheCurrentSocket() {
        val owner = DataScope("home", "https://example.test", "bot", 12)
        val notice = ClarifyActivityNotice(owner, generation = 3, runtimeSessionId = "runtime-id", reportedAt = 200L)

        fun visible(
            scope: DataScope = owner,
            generation: Int = 3,
            session: String = "runtime-id",
            approval: String? = null,
            now: Long = 201L,
        ) = notice.remainingMs(scope, generation, session, approval, now) > 0

        assertTrue(visible())
        assertFalse(visible(approval = "approval-id"))
        assertFalse(visible(session = "different-session"))
        assertFalse(visible(scope = owner.copy(activeProfileId = "other-bot")))
        assertFalse(visible(scope = owner.copy(inMemoryAuthGeneration = 13)))
        assertFalse(visible(generation = 4))
        assertFalse(visible(now = 20_000L))
    }
}
