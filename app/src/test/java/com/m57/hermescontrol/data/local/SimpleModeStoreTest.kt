package com.m57.hermescontrol.data.local

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SimpleModeStoreTest {
    /** Stands in for SharedPreferences: keeps the encoded strings like the real store does. */
    private class FakePersistence : SimpleModePersistence {
        var enabled: Boolean? = null
        var visible: String? = null

        override fun load() =
            SimpleModeConfig(
                enabled = enabled ?: true,
                visibleApps = visible?.let(::decodeSimpleModeApps) ?: SIMPLE_MODE_DEFAULT_APPS,
            )

        override fun save(config: SimpleModeConfig) {
            enabled = config.enabled
            visible = encodeSimpleModeApps(config.visibleApps)
        }
    }

    @After
    fun reset() {
        SimpleModeStore.attach(FakePersistence())
    }

    @Test
    fun `defaults are enabled with exactly the five apps`() {
        SimpleModeStore.attach(FakePersistence())
        val config = SimpleModeStore.config.value
        assertTrue(config.enabled)
        assertEquals(
            listOf(
                SimpleModeApp.INBOX,
                SimpleModeApp.GROUP_CHATS,
                SimpleModeApp.KANBAN,
                SimpleModeApp.SETTINGS,
                SimpleModeApp.MODELS,
            ).toSet(),
            config.visibleApps,
        )
        assertTrue(SimpleModeStore.isAppVisibleInSimpleMode("kanban"))
        assertFalse(SimpleModeStore.isAppVisibleInSimpleMode(SimpleModeApp.LOGS))
    }

    @Test
    fun `selection and toggle survive a restart`() {
        val disk = FakePersistence()
        SimpleModeStore.attach(disk)
        SimpleModeStore.setVisibleApps(listOf(SimpleModeApp.LOGS, SimpleModeApp.INBOX))
        SimpleModeStore.setSimpleModeEnabled(false)

        SimpleModeStore.attach(disk) // new process reads the same storage
        assertFalse(SimpleModeStore.config.value.enabled)
        assertEquals(setOf(SimpleModeApp.INBOX, SimpleModeApp.LOGS), SimpleModeStore.config.value.visibleApps)
        assertTrue("disabled mode shows everything", SimpleModeStore.isAppVisibleInSimpleMode(SimpleModeApp.FILES))
    }

    @Test
    fun `an empty selection persists as empty, not as defaults`() {
        val disk = FakePersistence()
        SimpleModeStore.attach(disk)
        SimpleModeStore.setVisibleApps(emptyList())
        SimpleModeStore.attach(disk)
        assertEquals(emptySet<SimpleModeApp>(), SimpleModeStore.config.value.visibleApps)
    }

    @Test
    fun `unknown stored ids are dropped and ids are unique`() {
        assertEquals(setOf(SimpleModeApp.FILES), decodeSimpleModeApps("gone, files"))
        assertEquals(SimpleModeApp.entries.size, SimpleModeApp.entries.map { it.id }.toSet().size)
        assertFalse(SimpleModeStore.isAppVisibleInSimpleMode("gone"))
    }

    @Test
    fun `last visible app cannot be hidden and toggles persist`() {
        val persistence = FakePersistence()
        SimpleModeStore.attach(persistence)
        SimpleModeStore.setVisibleApps(listOf(SimpleModeApp.INBOX, SimpleModeApp.KANBAN))

        assertTrue(SimpleModeStore.setAppVisible(SimpleModeApp.KANBAN, false))
        assertFalse(SimpleModeStore.setAppVisible(SimpleModeApp.INBOX, false))
        assertEquals(setOf(SimpleModeApp.INBOX), SimpleModeStore.config.value.visibleApps)

        assertTrue(SimpleModeStore.setAppVisible(SimpleModeApp.LOGS, true))
        SimpleModeStore.attach(persistence)
        assertEquals(setOf(SimpleModeApp.INBOX, SimpleModeApp.LOGS), SimpleModeStore.config.value.visibleApps)
    }
}
