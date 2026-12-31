package com.m57.hermescontrol.data.config

import com.m57.hermescontrol.data.model.BusySendMode
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

/** Settings → Chat → „Während der Agent arbeitet“: GUIDE by default, an explicit choice survives a restart. */
class BusySendModePersistenceTest {
    private fun read(json: String): BusySendMode =
        runBlocking { ServerStoreSerializer.readFrom(ByteArrayInputStream(json.toByteArray())).busySendMode }

    private fun write(mode: BusySendMode): String =
        runBlocking {
            val out = ByteArrayOutputStream()
            ServerStoreSerializer.writeTo(
                ServerStoreSerializer.defaultValue.copy(busySendMode = mode),
                out,
            )
            out.toString()
        }

    @Test
    fun freshInstallAndStoresWithoutTheKeyDefaultToGuide() {
        assertEquals(BusySendMode.GUIDE, ServerStoreSerializer.defaultValue.busySendMode)
        assertEquals(BusySendMode.GUIDE, read("{}"))
        // Stores written while QUEUE was the default left the old default out of the file.
        assertEquals(BusySendMode.GUIDE, read("""{"port":9119,"typingEffectEnabled":true}"""))
    }

    @Test
    fun explicitModeSurvivesRestart() {
        for (mode in listOf(BusySendMode.QUEUE, BusySendMode.CORRECT, BusySendMode.INTERRUPT, BusySendMode.GUIDE)) {
            assertEquals(mode, read(write(mode)))
        }
        assertTrue(write(BusySendMode.QUEUE).contains("\"busySendMode\":\"QUEUE\""))
    }
}
