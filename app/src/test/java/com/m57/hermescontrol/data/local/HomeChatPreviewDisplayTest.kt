package com.m57.hermescontrol.data.local

import android.content.Context
import com.m57.hermescontrol.profilelock.FakeSharedPreferences
import io.mockk.every
import io.mockk.mockk
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeChatPreviewDisplayTest {
    private val prefs = FakeSharedPreferences()
    private val context =
        mockk<Context> { every { getSharedPreferences("homie_home_chat_preview", Context.MODE_PRIVATE) } returns prefs }

    @After
    fun tearDown() = HomeChatPreviewDisplay.resetForTest()

    /** What a bot row shows under the name with the switch in its current state. */
    private fun rowText() = homeRowPreviewText(HomeChatPreviewDisplay.visible.value, "Hallo Welt.", "Beschreibung")

    @Test
    fun `fresh install starts off, shows no preview and stores nothing`() {
        HomeChatPreviewDisplay.init(context)

        assertFalse(HomeChatPreviewDisplay.visible.value)
        assertEquals("", rowText())
        // A stored default would look like a choice of the user.
        assertTrue(prefs.values.isEmpty())
    }

    @Test
    fun `stored on is kept and shows the preview`() {
        prefs.values[HomeChatPreviewDisplay.KEY] = true

        HomeChatPreviewDisplay.init(context)

        assertEquals("Hallo Welt.", rowText())
        assertEquals(true, prefs.values[HomeChatPreviewDisplay.KEY])
    }

    @Test
    fun `stored off is kept and shows no preview`() {
        prefs.values[HomeChatPreviewDisplay.KEY] = false

        HomeChatPreviewDisplay.init(context)

        assertEquals("", rowText())
        assertEquals(false, prefs.values[HomeChatPreviewDisplay.KEY])
    }

    @Test
    fun `switching takes effect at once and survives a restart`() {
        HomeChatPreviewDisplay.init(context)

        HomeChatPreviewDisplay.setVisible(true)
        assertEquals("Hallo Welt.", rowText())
        HomeChatPreviewDisplay.resetForTest()
        HomeChatPreviewDisplay.init(context)
        assertEquals("Hallo Welt.", rowText())

        HomeChatPreviewDisplay.setVisible(false)
        assertEquals("", rowText())
        HomeChatPreviewDisplay.resetForTest()
        HomeChatPreviewDisplay.init(context)
        assertEquals("", rowText())
    }

    @Test
    fun `off shows only the name, even when a preview exists`() {
        assertEquals("", homeRowPreviewText(false, "Hallo Welt.", "Beschreibung"))
    }

    @Test
    fun `on shows the session preview`() {
        assertEquals("Hallo Welt.", homeRowPreviewText(true, "Hallo Welt.", "Beschreibung"))
    }

    @Test
    fun `on falls back to the description when no preview exists`() {
        assertEquals("Beschreibung", homeRowPreviewText(true, " ", "Beschreibung"))
        assertEquals("Beschreibung", homeRowPreviewText(true, null, "Beschreibung"))
    }
}
