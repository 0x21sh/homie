package com.m57.hermescontrol.data.config

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.ByteArrayInputStream

/** Stores written by older versions carry fields the app no longer knows; the rest must survive. */
class RemovedFieldsStoreTest {
    @Test
    fun `a 1_2_0 store with year in review flags keeps its connection`() {
        val stored =
            """{"baseUrl":"https://gateway.example/","yearEnd2026Seen":true,"yearEnd2026BannerDismissed":true,""" +
                """"lastSeenVersion":"1.2.0","chatFontScale":1.0}"""

        val state = runBlocking { ServerStoreSerializer.readFrom(ByteArrayInputStream(stored.toByteArray())) }

        assertEquals("https://gateway.example/", state.baseUrl)
        assertEquals("1.2.0", state.lastSeenVersion)
    }
}
