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
        val fake = FakePersistence(AppDesign.CLASSIC)
        AppDesignStore.attach(fake)

        AppDesignStore.setDesign(AppDesign.ORBIT)
        assertEquals(AppDesign.ORBIT, AppDesignStore.design.value)
        assertEquals(listOf(AppDesign.ORBIT), fake.saves)

        // Selecting the current design again must not write a duplicate.
        AppDesignStore.setDesign(AppDesign.ORBIT)
        assertEquals(listOf(AppDesign.ORBIT), fake.saves)

        AppDesignStore.setDesign(AppDesign.CLASSIC)
        assertEquals(AppDesign.CLASSIC, AppDesignStore.design.value)
        assertEquals(listOf(AppDesign.ORBIT, AppDesign.CLASSIC), fake.saves)

        // A fresh process reading the same store gets the last choice.
        AppDesignStore.attach(FakePersistence(fake.stored))
        assertEquals(AppDesign.CLASSIC, AppDesignStore.design.value)
    }

    @Test
    fun unknownOrMissingStoredValuesFallBackToClassic() {
        assertEquals(AppDesign.CLASSIC, AppDesign.DEFAULT)
        assertEquals(AppDesign.CLASSIC, AppDesign.fromId(null))
        assertEquals(AppDesign.CLASSIC, AppDesign.fromId(""))
        assertEquals(AppDesign.CLASSIC, AppDesign.fromId("orbit-v2"))
        assertEquals(AppDesign.ORBIT, AppDesign.fromId("orbit"))
        assertEquals(AppDesign.CLASSIC, AppDesign.fromId("classic"))
        assertEquals(
            listOf("classic", "orbit"),
            AppDesign.entries.map { it.id },
        )
    }
}
