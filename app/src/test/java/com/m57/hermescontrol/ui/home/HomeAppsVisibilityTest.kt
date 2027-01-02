package com.m57.hermescontrol.ui.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeAppsVisibilityTest {
    @Test
    fun `unchosen apps fold below and order is kept`() {
        val tiles = listOf("screen_inbox", "screen_logs", "screen_settings", "screen_keys")
        val split = splitHomeApps(tiles, setOf("screen_settings", "screen_inbox")) { it }
        assertEquals(listOf("screen_inbox", "screen_settings"), split.visible)
        assertEquals(listOf("screen_logs", "screen_keys"), split.folded)
    }

    @Test
    fun `by default inbox and models fold below settings, profile settings, kanban and groups`() {
        val tiles =
            listOf(
                "screen_inbox",
                "screen_settings",
                "home_apps_profile_settings",
                "screen_kanban",
                "group_list_title",
                "screen_models",
            )
        val split = splitHomeApps(tiles, HOME_APPS_DEFAULT_VISIBLE.toSet()) { it }
        assertEquals(
            listOf("screen_settings", "home_apps_profile_settings", "screen_kanban", "group_list_title"),
            split.visible,
        )
        assertEquals(listOf("screen_inbox", "screen_models"), split.folded)
    }

    @Test
    fun `hiding the last available visible app is refused`() {
        val available = listOf("screen_inbox", "screen_logs")
        // A stale id of an app that is not offered right now does not count as visible.
        assertNull(toggledHomeApp(setOf("screen_inbox", "gone"), "screen_inbox", available))
        assertEquals(
            setOf("screen_inbox", "screen_logs"),
            toggledHomeApp(setOf("screen_inbox"), "screen_logs", available),
        )
    }

    @Test
    fun `fresh install shows the defaults and a saved choice survives a restart`() {
        val saved = FakePersistence(null)
        HomeAppsVisibilityStore.attach(saved)
        assertEquals(HOME_APPS_DEFAULT_VISIBLE.toSet(), HomeAppsVisibilityStore.visible.value)

        assertTrue(HomeAppsVisibilityStore.toggle("screen_kanban", HOME_APPS_DEFAULT_VISIBLE))
        HomeAppsVisibilityStore.attach(FakePersistence(saved.stored))
        assertFalse("screen_kanban" in HomeAppsVisibilityStore.visible.value)
        assertTrue("screen_settings" in HomeAppsVisibilityStore.visible.value)
    }

    @Test
    fun `a saved choice with inbox and models is kept`() {
        val chosen = setOf("screen_inbox", "screen_settings", "screen_models")
        HomeAppsVisibilityStore.attach(FakePersistence(chosen))
        assertEquals(chosen, HomeAppsVisibilityStore.visible.value)
    }

    @Test
    fun `a saved choice drops retired tiles and never ends up empty`() {
        HomeAppsVisibilityStore.attach(FakePersistence(setOf("screen_logs", "screen_kanban")))
        assertEquals(setOf("screen_kanban"), HomeAppsVisibilityStore.visible.value)

        // Only removed apps chosen: the sheet must not come up empty.
        HomeAppsVisibilityStore.attach(
            FakePersistence(setOf("screen_logs", "screen_keys", "screen_providers", "screen_capabilities")),
        )
        assertEquals(HOME_APPS_DEFAULT_VISIBLE.toSet(), HomeAppsVisibilityStore.visible.value)

        HomeAppsVisibilityStore.attach(FakePersistence(setOf("screen_logs")))
        assertEquals(HOME_APPS_DEFAULT_VISIBLE.toSet(), HomeAppsVisibilityStore.visible.value)
    }

    @Test
    fun `ids decode without blanks`() {
        assertEquals(setOf("a", "b"), decodeHomeAppIds(" a,,b ,"))
        assertEquals(emptySet<String>(), decodeHomeAppIds(""))
    }

    private class FakePersistence(
        var stored: Set<String>?,
    ) : HomeAppsVisibilityPersistence {
        override fun load(): Set<String>? = stored

        override fun save(ids: Set<String>) {
            stored = ids
        }
    }
}
