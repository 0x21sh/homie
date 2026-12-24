package com.m57.hermescontrol.data.local

import org.junit.Assert.assertEquals
import org.junit.Test

class HomeChatPreviewDisplayTest {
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
