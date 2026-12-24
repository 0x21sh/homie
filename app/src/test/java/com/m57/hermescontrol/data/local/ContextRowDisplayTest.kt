package com.m57.hermescontrol.data.local

import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ContextRowDisplayTest {
    @Before
    fun setUp() = ContextRowDisplay.resetForTest()

    @After
    fun tearDown() = ContextRowDisplay.resetForTest()

    @Test
    fun contextRowVisibleByDefault() {
        assertTrue(ContextRowDisplay.visible.value)
    }

    @Test
    fun switchHidesAndRestoresContextRow() {
        ContextRowDisplay.setVisible(false)
        assertFalse(ContextRowDisplay.visible.value)
        ContextRowDisplay.setVisible(true)
        assertTrue(ContextRowDisplay.visible.value)
    }

    @Test
    fun legacySuppressedMigratesToHidden() {
        assertFalse(migratedContextRowVisible(legacySuppressed = true))
    }

    @Test
    fun legacyNotSuppressedOrUnsetMigratesToVisible() {
        assertTrue(migratedContextRowVisible(legacySuppressed = false))
        assertTrue(migratedContextRowVisible(legacySuppressed = null))
    }
}
