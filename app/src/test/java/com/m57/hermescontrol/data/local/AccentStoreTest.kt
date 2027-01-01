package com.m57.hermescontrol.data.local

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AccentStoreTest {
    private class FakePersistence(
        var stored: String? = null,
        var storedUserBubbleText: String? = null,
    ) : AccentPersistence {
        override fun load() = stored

        override fun save(hex: String?) {
            stored = hex
        }

        override fun loadUserBubbleText() = storedUserBubbleText

        override fun saveUserBubbleText(hex: String?) {
            storedUserBubbleText = hex
        }
    }

    @After
    fun tearDown() {
        AccentStore.attach(FakePersistence())
    }

    @Test
    fun choiceSurvivesARestartAndCanBeReset() {
        val persistence = FakePersistence()
        AccentStore.attach(persistence)
        assertNull(AccentStore.accent.value)

        AccentStore.setAccent("#0d9488")
        AccentStore.attach(persistence)
        assertEquals("#0D9488", AccentStore.accent.value)

        AccentStore.setAccent("#12")
        assertEquals("#0D9488", AccentStore.accent.value)

        AccentStore.setAccent(null)
        assertNull(persistence.stored)
        assertNull(AccentStore.accent.value)
    }

    @Test
    fun anUnreadableStoredValueMeansTheDesignAccent() {
        AccentStore.attach(FakePersistence("blue"))
        assertNull(AccentStore.accent.value)
    }
}
