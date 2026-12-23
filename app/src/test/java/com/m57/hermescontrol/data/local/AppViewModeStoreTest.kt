package com.m57.hermescontrol.data.local

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppViewModeStoreTest {
    /** Stands in for SharedPreferences: stores the raw id like the real store does. */
    private class FakePersistence(
        var raw: String? = null,
    ) : AppViewModePersistence {
        override fun load() = AppViewMode.fromId(raw)

        override fun save(mode: AppViewMode) {
            raw = mode.id
        }
    }

    @After
    fun reset() {
        AppViewModeStore.attach(FakePersistence())
    }

    @Test
    fun `fresh install starts in the simple view`() {
        AppViewModeStore.attach(FakePersistence())
        assertEquals(AppViewMode.SIMPLE, AppViewModeStore.mode.value)
        assertFalse(AppViewModeStore.isAdvanced())
    }

    @Test
    fun `advanced survives a restart`() {
        val disk = FakePersistence()
        AppViewModeStore.attach(disk)
        AppViewModeStore.setAdvanced(true)
        assertEquals("advanced", disk.raw)

        AppViewModeStore.attach(FakePersistence(disk.raw))
        assertTrue(AppViewModeStore.isAdvanced())
    }

    @Test
    fun `unknown stored id falls back to simple`() {
        AppViewModeStore.attach(FakePersistence("expert"))
        assertEquals(AppViewMode.SIMPLE, AppViewModeStore.mode.value)
    }

    @Test
    fun `view mode does not touch the apps Simple Mode`() {
        val before = SimpleModeStore.config.value
        AppViewModeStore.setAdvanced(true)
        AppViewModeStore.setAdvanced(false)
        assertEquals(before, SimpleModeStore.config.value)
    }
}
