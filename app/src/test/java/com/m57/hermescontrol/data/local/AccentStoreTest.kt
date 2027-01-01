package com.m57.hermescontrol.data.local

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AccentStoreTest {
    private class FakePersistence(
        private val stored: MutableMap<PaletteRole, String?> = mutableMapOf(),
    ) : AccentPersistence {
        override fun load(role: PaletteRole) = stored[role]

        override fun save(
            role: PaletteRole,
            hex: String?,
        ) {
            stored[role] = hex
        }
    }

    @After
    fun tearDown() {
        AccentStore.attach(FakePersistence())
    }

    @Test
    fun paletteRolesRestoreIndependentlyAndResetToAuto() {
        val persistence = FakePersistence()
        AccentStore.attach(persistence)
        val choices = PaletteRole.entries.associateWith { "#aabb0${it.ordinal}" }

        choices.forEach { (role, hex) ->
            assertNull(AccentStore.color(role).value)
            AccentStore.setColor(role, hex)
        }
        AccentStore.attach(FakePersistence())
        AccentStore.attach(persistence)

        choices.forEach { (role, hex) ->
            val expected = hex.uppercase()
            assertEquals(expected, AccentStore.color(role).value)
            AccentStore.setColor(role, "#12")
            assertEquals(expected, AccentStore.color(role).value)
        }
        choices.forEach { (role, _) ->
            AccentStore.setColor(role, null)
            assertNull(persistence.load(role))
            assertNull(AccentStore.color(role).value)
            choices
                .filterKeys { it.ordinal > role.ordinal }
                .forEach { (other, hex) -> assertEquals(hex.uppercase(), AccentStore.color(other).value) }
        }
    }

    @Test
    fun anUnreadableStoredValueMeansTheDesignAccent() {
        AccentStore.attach(FakePersistence(mutableMapOf(PaletteRole.ACCENT to "blue")))
        assertNull(AccentStore.accent.value)
    }
}
