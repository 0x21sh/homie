package com.m57.hermescontrol.ui.chat.components

import com.m57.hermescontrol.data.ws.HermesWsClient.HermesRpcException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ClarifyActivityHeartbeatTest {
    @Test
    fun oldGatewayRefusalIsSilentAndRapidEditsAreNotSentAgain() =
        runTest {
            var now = 0L
            var attempts = 0
            val heartbeat =
                ClarifyActivityHeartbeat(now = { now }) {
                    when (++attempts) {
                        1 -> throw HermesRpcException("Unknown method", code = -32601)

                        2 -> false

                        // Expired: no timeout was reset.
                        else -> true
                    }
                }

            assertFalse(heartbeat.edited())
            now = 4_999L
            assertFalse(heartbeat.edited())
            assertEquals(1, attempts)
            now = 5_000L
            assertFalse(heartbeat.edited())
            now = 10_000L
            assertTrue(heartbeat.edited())
            assertEquals(3, attempts)
        }
}
