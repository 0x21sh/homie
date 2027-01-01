package com.m57.hermescontrol.ui.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HexColorInputTest {
    @Test
    fun `complete codes are normalised`() {
        listOf("#3366CC", "3366cc", " #3366cc\n").forEach { assertEquals("#3366CC", parseHexInput(it)) }
    }

    @Test
    fun `incomplete or invalid codes are rejected`() {
        listOf("", "#", "#3366C", "#3366CCF", "#FF3366CC", "#33G6CC", "##3366CC", "-3366C").forEach {
            assertNull(it, parseHexInput(it))
        }
    }
}
