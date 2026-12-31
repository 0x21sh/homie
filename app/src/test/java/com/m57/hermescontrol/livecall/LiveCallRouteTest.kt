package com.m57.hermescontrol.livecall

import com.m57.hermescontrol.data.local.DataScope
import com.m57.hermescontrol.data.model.ProfileInfo
import com.m57.hermescontrol.shortcuts.shortcutScopeId
import com.m57.hermescontrol.ui.bots.connectionOwner
import com.m57.hermescontrol.ui.chat.ChatUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveCallRouteTest {
    private val current = DataScope("home", "https://example.test", "last")
    private val bots = listOf(ProfileInfo("last"), ProfileInfo("chosen"))
    private val widget = WidgetBot(shortcutScopeId(current.connectionOwner()), "chosen", "Chosen")

    @Test
    fun `missing widget bot or another gateway never falls back to the current bot`() {
        assertNull(resolveCallBot(current, widget, bots.take(1)))
        assertNull(resolveCallBot(current.copy(baseUrl = "https://other.test"), widget, bots))
        assertNull(resolveCallBot(current.copy(connectionProfileId = "other"), widget, bots))
        assertEquals("chosen", resolveCallBot(current, widget, bots)?.name)
        assertEquals("last", resolveCallBot(current, null, bots)?.name)
    }

    @Test
    fun `old session or a new login cannot receive a pending call`() {
        val target = CallTarget(current, "recent")
        val ready = ChatUiState(composerScope = current, currentSessionId = "recent", isSessionReady = true)
        assertTrue(target.matches(ready, current))
        assertFalse(target.matches(ready, current.copy(inMemoryAuthGeneration = 2)))
        assertFalse(target.matches(ready.copy(currentSessionId = "old"), current))
        assertFalse(target.matches(ready.copy(composerScope = current.copy(activeProfileId = "other")), current))
        assertFalse(target.matches(ready.copy(isSessionReady = false), current))
        val draft = ready.copy(currentSessionId = null, isSessionReady = false, isDraftSession = true)
        assertFalse(target.matches(draft, current))
        assertTrue(CallTarget(current, null).matches(draft, current))
    }
}
