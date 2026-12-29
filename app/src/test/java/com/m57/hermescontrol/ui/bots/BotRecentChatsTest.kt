package com.m57.hermescontrol.ui.bots

import com.m57.hermescontrol.data.model.SessionInfo
import org.junit.Assert.assertEquals
import org.junit.Test

class BotRecentChatsTest {
    @Test
    fun `recent chat choices start with the newest visible conversation and stop at 25`() {
        val history =
            (1..30).map { number -> SessionInfo("chat-$number", started_at = number.toDouble(), pinned = number == 1) }
        val candidates =
            history +
                listOf(
                    SessionInfo("hidden", last_active = 100.0, hidden = true),
                    SessionInfo("automation", last_active = 110.0, source = "cron"),
                    SessionInfo("worker", last_active = 140.0, source = "kanban"),
                    SessionInfo("chat-30", last_active = 120.0, title = "Latest version"),
                    SessionInfo("older-but-recently-used", started_at = 1.0, last_active = 130.0),
                )

        val choices = recentBotChats(candidates)

        assertEquals(25, choices.size)
        assertEquals(listOf("older-but-recently-used", "chat-30", "chat-29"), choices.take(3).map { it.id })
        assertEquals("Latest version", choices[1].title)
        assertEquals("chat-7", choices.last().id)
    }

    @Test
    fun `pinned chats come first and keep recency order among themselves`() {
        val chats =
            listOf(
                SessionInfo("new", last_active = 300.0),
                SessionInfo("pinned-old", last_active = 100.0, pinned = true),
                SessionInfo("old", last_active = 50.0),
                SessionInfo("pinned-new", last_active = 200.0, pinned = true),
            )

        assertEquals(
            listOf("pinned-new", "pinned-old", "new", "old"),
            pinnedFirstRecentChats(chats).map { it.id },
        )
    }
}
