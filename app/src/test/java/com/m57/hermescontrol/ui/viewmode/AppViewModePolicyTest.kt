package com.m57.hermescontrol.ui.viewmode

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppViewModePolicyTest {
    private val stored =
        ChatDetailPrefs(
            messageStats = true,
            showModelProvider = true,
            groupConsecutiveTools = false,
            compactChatActivity = false,
        )

    @Test
    fun `simple view hides stats and provider and folds tool steps`() {
        val shown = stored.effective(advanced = false)
        assertFalse(shown.messageStats)
        assertFalse(shown.showModelProvider)
        assertTrue(shown.groupConsecutiveTools)
        assertTrue(shown.compactChatActivity)
    }

    @Test
    fun `advanced view renders exactly the stored preferences`() {
        assertEquals(stored, stored.effective(advanced = true))
    }
}
