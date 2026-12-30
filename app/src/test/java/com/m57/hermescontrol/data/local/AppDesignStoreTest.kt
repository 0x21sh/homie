package com.m57.hermescontrol.data.local

import com.m57.hermescontrol.theme.AppDesign
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Fork (homie): persistence, fallbacks and the forward/back switch of the App-Design store. */
class AppDesignStoreTest {
    private class FakePersistence(
        initial: AppDesign,
    ) : AppDesignPersistence {
        var stored: AppDesign = initial
        val saves = mutableListOf<AppDesign>()

        override fun load(): AppDesign = stored

        override fun save(design: AppDesign) {
            saves += design
            stored = design
        }
    }

    @Test
    fun attachLoadsStoredDesignWithoutWritingTheDefault() {
        val fake = FakePersistence(AppDesign.ORBIT)
        AppDesignStore.attach(fake)

        assertEquals(AppDesign.ORBIT, AppDesignStore.design.value)
        assertTrue(fake.saves.isEmpty())
    }

    @Test
    fun switchingToOrbitAndBackUpdatesAndPersistsEachStep() {
        val fake = FakePersistence(AppDesign.GROK_GEMINI)
        AppDesignStore.attach(fake)

        AppDesignStore.setDesign(AppDesign.ORBIT)
        assertEquals(AppDesign.ORBIT, AppDesignStore.design.value)
        assertEquals(listOf(AppDesign.ORBIT), fake.saves)

        // Selecting the current design again must not write a duplicate.
        AppDesignStore.setDesign(AppDesign.ORBIT)
        assertEquals(listOf(AppDesign.ORBIT), fake.saves)

        AppDesignStore.setDesign(AppDesign.GROK_GEMINI)
        assertEquals(AppDesign.GROK_GEMINI, AppDesignStore.design.value)
        assertEquals(listOf(AppDesign.ORBIT, AppDesign.GROK_GEMINI), fake.saves)

        // A fresh process reading the same store gets the last choice.
        AppDesignStore.attach(FakePersistence(fake.stored))
        assertEquals(AppDesign.GROK_GEMINI, AppDesignStore.design.value)
    }

    @Test
    fun unknownOrMissingStoredValuesFallBackToGrokGemini() {
        assertEquals(AppDesign.GROK_GEMINI, AppDesign.DEFAULT)
        assertEquals(AppDesign.GROK_GEMINI, AppDesign.fromId(null))
        assertEquals(AppDesign.GROK_GEMINI, AppDesign.fromId(""))
        assertEquals(AppDesign.GROK_GEMINI, AppDesign.fromId("orbit-v2"))
        assertEquals(AppDesign.ORBIT, AppDesign.fromId("orbit"))
        assertEquals(AppDesign.GROK_GEMINI, AppDesign.fromId("grok_gemini"))
        assertEquals(AppDesign.CLASSIC, AppDesign.fromId("classic"))
        assertEquals(
            listOf("grok_gemini", "orbit", "classic"),
            AppDesign.entries.map { it.id },
        )
        assertEquals(
            AppDesign.entries.size,
            AppDesign.entries
                .map { it.id }
                .toSet()
                .size,
        )
    }
}
