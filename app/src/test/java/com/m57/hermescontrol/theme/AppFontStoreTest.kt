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
    fun `standard plus six options are available in order`() {
        assertEquals(
            listOf(
                AppFont.STANDARD,
                AppFont.MONOSPACE,
                AppFont.SANS_SERIF,
                AppFont.MANROPE,
                AppFont.NUNITO,
                AppFont.INTER,
                AppFont.LITERATA,
            ),
            AppFont.entries,
        )
    }

    @Test
    fun `persisted ids resolve and unknown ids fall back to default`() {
        assertEquals(AppFont.STANDARD, AppFont.fromId("standard"))
        assertEquals(AppFont.INTER, AppFont.fromId("Inter"))
        assertEquals(AppFont.LITERATA, AppFont.fromId("Literata"))
        assertEquals(AppFont.NUNITO, AppFont.fromId("Nunito"))
        assertEquals(AppFont.DEFAULT, AppFont.fromId("Comic"))
    }
}
