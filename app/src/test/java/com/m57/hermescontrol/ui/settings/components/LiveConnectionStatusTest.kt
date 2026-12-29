package com.m57.hermescontrol.ui.settings.components

import com.m57.hermescontrol.data.ws.ConnectionStatus
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveConnectionStatusTest {
    @Test
    fun `only a connected socket counts as an active live connection`() {
        assertTrue(isLiveConnectionActive(ConnectionStatus.CONNECTED))
        listOf(
            ConnectionStatus.DISCONNECTED,
            ConnectionStatus.CONNECTING,
            ConnectionStatus.RECONNECTING,
            ConnectionStatus.NO_NETWORK,
            ConnectionStatus.AUTH_EXPIRED,
        ).forEach { status ->
            assertFalse(status.name, isLiveConnectionActive(status))
        }
    }
}
