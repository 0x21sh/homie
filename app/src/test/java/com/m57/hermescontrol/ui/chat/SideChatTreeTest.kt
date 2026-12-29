package com.m57.hermescontrol.ui.chat

import com.m57.hermescontrol.data.model.SessionInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SideChatTreeTest {
    private val root = SessionInfo(id = "main", title = "Alfred", last_active = 100.0)
    private val steuer =
        SessionInfo(
            id = "side-1",
            title = "Steuer 2025",
            parent_session_id = "main",
            branchedFrom = "main",
            last_active = 200.0,
        )
    private val reise =
        SessionInfo(
            id = "side-2",
            title = "Reise März",
            parent_session_id = "main",
            branchedFrom = "main",
            last_active = 150.0,
        )

    @Test
    fun `build lists branch children of the main chat newest first`() {
        val tabs = SideChatTree.build(listOf(root, steuer, reise), "main", "Side-Chat")

        assertEquals("main", tabs.rootSessionId)
        assertEquals(listOf("side-1", "side-2"), tabs.sideChats.map { it.id })
        assertEquals(listOf("Steuer 2025", "Reise März"), tabs.sideChats.map { it.title })
        assertFalse(tabs.isFull)
    }

    @Test
    fun `build walks from a side chat up to its main chat`() {
        val tabs = SideChatTree.build(listOf(root, steuer, reise), "side-1", "Side-Chat")

        assertEquals("main", tabs.rootSessionId)
        assertEquals(2, tabs.sideChats.size)
    }

    @Test
    fun `build keeps unrelated chats and non-branch resets out of the strip`() {
        val other = SessionInfo(id = "unrelated", title = "Other bot", last_active = 300.0)
        val reset =
            SessionInfo(
                id = "rotated",
                title = "Rotated",
                parent_session_id = "main",
                resetFrom = "main",
                last_active = 400.0,
            )
        val archived =
            SessionInfo(
                id = "archived-side",
                title = "Archived",
                parent_session_id = "main",
                branchedFrom = "main",
                archived = true,
                last_active = 500.0,
            )
        val tabs =
            SideChatTree.build(
                listOf(root, steuer, other, reset, archived),
                "main",
                "Side-Chat",
            )

        assertEquals(listOf("side-1"), tabs.sideChats.map { it.id })
    }

    @Test
    fun `build caps the strip at three side chats`() {
        val children =
            (1..4).map { index ->
                SessionInfo(
                    id = "side-$index",
                    title = "Side-Chat $index",
                    parent_session_id = "main",
                    branchedFrom = "main",
                    last_active = 100.0 + index,
                )
            }
        val tabs = SideChatTree.build(listOf(root) + children, "main", "Side-Chat")

        assertEquals(3, tabs.sideChats.size)
        assertEquals(listOf("side-4", "side-3", "side-2"), tabs.sideChats.map { it.id })
        assertTrue(tabs.isFull)
    }

    @Test
    fun `build falls back to the untitled label when the title is blank`() {
        val untitled =
            SessionInfo(
                id = "side-1",
                title = "  ",
                parent_session_id = "main",
                branchedFrom = "main",
                last_active = 200.0,
            )
        val tabs = SideChatTree.build(listOf(root, untitled), "main", "Side-Chat")

        assertEquals("Side-Chat", tabs.sideChats.single().title)
    }

    @Test
    fun `build includes branch children when the main row is not in the page`() {
        val tabs = SideChatTree.build(listOf(steuer), "main", "Side-Chat")

        assertEquals("main", tabs.rootSessionId)
        assertEquals(listOf("side-1"), tabs.sideChats.map { it.id })
    }

    @Test
    fun `build resolves a lineage root alias used by branch children`() {
        val tip =
            SessionInfo(
                id = "main-tip",
                title = "Alfred",
                parent_session_id = "main",
                lineageRootId = "main",
                last_active = 120.0,
            )
        val branch =
            SessionInfo(
                id = "side-1",
                title = "Steuer 2025",
                parent_session_id = "main",
                branchedFrom = "main",
                last_active = 200.0,
            )
        val tabs = SideChatTree.build(listOf(tip, branch), "side-1", "Side-Chat")

        assertEquals("main-tip", tabs.rootSessionId)
        assertEquals(listOf("side-1"), tabs.sideChats.map { it.id })
    }

    @Test
    fun `build returns empty state without a current session`() {
        val tabs = SideChatTree.build(listOf(root, steuer), null, "Side-Chat")

        assertEquals(null, tabs.rootSessionId)
        assertTrue(tabs.sideChats.isEmpty())
    }
}
