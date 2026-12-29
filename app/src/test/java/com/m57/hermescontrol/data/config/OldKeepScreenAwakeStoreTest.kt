package com.m57.hermescontrol.data.config

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.ByteArrayInputStream

/** Stores written before the global keep-screen-awake switch was removed still carry its key. */
class OldKeepScreenAwakeStoreTest {
    @Test
    fun `store with the removed keepScreenAwake key still loads the rest`() =
        runBlocking {
            val json =
                """{"baseUrl":"http://x/","keepScreenAwake":true,"autoReconnect":false,""" +
                    """"keepConnectedInBackground":true}"""
            val state = ServerStoreSerializer.readFrom(ByteArrayInputStream(json.toByteArray()))

            assertEquals("http://x/", state.baseUrl)
            assertEquals(true, state.keepConnectedInBackground)
        }
}
