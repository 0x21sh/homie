package com.m57.hermescontrol.theme

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test

class AppFontStoreTest {
    @After
    fun resetStore() {
        AppFontStore.setFont(AppFont.DEFAULT)
    }

    @Test
    fun `setting a font publishes it`() {
        assertEquals(AppFont.DEFAULT, AppFontStore.font.value)
        AppFontStore.setFont(AppFont.NUNITO)
        assertEquals(AppFont.NUNITO, AppFontStore.font.value)
    }

    @Test
    fun `all four options are available in order`() {
        assertEquals(
            listOf(AppFont.MONOSPACE, AppFont.SANS_SERIF, AppFont.MANROPE, AppFont.NUNITO),
            AppFont.entries,
        )
    }
}
