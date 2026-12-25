package com.m57.hermescontrol.notification.push

import org.junit.Assert.assertEquals
import org.junit.Test

class RelayFieldValueTest {
    @Test
    fun `stays empty without a pairing`() {
        assertEquals("", relayFieldValue(current = "", pairedRelayUrl = null))
    }

    @Test
    fun `shows the stored relay of an existing pairing`() {
        assertEquals(
            "https://relay.stored.test",
            relayFieldValue(current = "", pairedRelayUrl = "https://relay.stored.test"),
        )
    }

    @Test
    fun `a refresh keeps what the user typed`() {
        assertEquals(
            "https://relay.typed.test",
            relayFieldValue(current = "https://relay.typed.test", pairedRelayUrl = "https://relay.stored.test"),
        )
    }
}
