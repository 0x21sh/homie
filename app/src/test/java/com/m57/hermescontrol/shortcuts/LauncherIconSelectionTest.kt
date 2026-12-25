package com.m57.hermescontrol.shortcuts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LauncherIconSelectionTest {
    private var enabled = listOf(LauncherIcon.Default)
    private val changes = mutableListOf<LauncherIcon>()

    private fun selection() =
        LauncherIconSelection({ enabled }) {
            changes += it
            enabled = listOf(it)
        }

    @Test
    fun alternateIconsSwitchFreelyAndBackToDefault() {
        val selection = selection()
        assertTrue(selection.apply(LauncherIcon.BitcoinGrey))
        assertEquals(LauncherIcon.BitcoinGrey, selection().active)
        assertTrue(selection.apply(LauncherIcon.Default))
        assertEquals(LauncherIcon.Default, selection().active)
        assertEquals(listOf(LauncherIcon.BitcoinGrey, LauncherIcon.Default), changes)
    }

    @Test
    fun applyingActiveChoiceDoesNotTouchLauncher() {
        assertTrue(selection().apply(LauncherIcon.Default))
        assertTrue(changes.isEmpty())
    }

    @Test
    fun missingOrDuplicateLauncherCanBeRepaired() {
        val selection = selection()
        enabled = emptyList()
        assertNull(selection.active)
        enabled = listOf(LauncherIcon.Default, LauncherIcon.BitcoinLight)
        assertNull(selection.active)
        // A retired alias next to the default one: same icon, still two launcher entries.
        enabled = listOf(LauncherIcon.Default, LauncherIcon.Default)
        assertNull(selection.active)
        assertTrue(selection.apply(LauncherIcon.Default))
        assertEquals(LauncherIcon.Default, selection.active)
    }

    @Test
    fun rejectedOrUnconfirmedChangesNeverReportSuccess() {
        val rejected = LauncherIconSelection({ enabled }) { throw SecurityException() }
        val unchanged = LauncherIconSelection({ enabled }) { }
        for (selection in listOf(rejected, unchanged)) {
            assertFalse(selection.apply(LauncherIcon.BitcoinLight))
            assertEquals(LauncherIcon.Default, selection.active)
        }
    }
}
