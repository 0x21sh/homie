package com.m57.hermescontrol.ui.home

import com.m57.hermescontrol.data.model.ProfileInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HomeActiveProfileTest {
    private val main = ProfileInfo(name = "main", is_default = true)
    private val alfred = ProfileInfo(name = "alfred")
    private val profiles = listOf(main, alfred)

    @Test
    fun switchedProfileDrivesTheHeaderIcon() {
        assertEquals(alfred, activeHomeProfile(profiles, "alfred"))
    }

    @Test
    fun defaultAliasResolvesToTheDefaultProfile() {
        assertEquals(main, activeHomeProfile(profiles, "default"))
    }

    @Test
    fun unknownOrLockedProfileFallsBackToCaller() {
        assertNull(activeHomeProfile(profiles, "gone"))
        assertNull(activeHomeProfile(profiles, null))
    }
}
