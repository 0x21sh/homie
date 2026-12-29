package com.m57.hermescontrol.data.config

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

/** The Kanban alert default moved to off for new installs only. */
class NotifyKanbanAlertsPersistenceTest {
    private fun read(json: String): Boolean =
        runBlocking {
            ServerStoreSerializer.readFrom(ByteArrayInputStream(json.toByteArray())).notifyKanbanAlerts
        }

    private fun write(enabled: Boolean): String =
        runBlocking {
            val out = ByteArrayOutputStream()
            ServerStoreSerializer.writeTo(
                ServerStoreSerializer.defaultValue.copy(notifyKanbanAlerts = enabled),
                out,
            )
            out.toString()
        }

    @Test
    fun newInstallStartsWithKanbanAlertsOff() {
        assertFalse(ServerStoreSerializer.defaultValue.notifyKanbanAlerts)
    }

    @Test
    fun existingStoresKeepKanbanAlertsOn() {
        // "on" was the default and therefore never written to disk.
        assertTrue(read("""{"port":9119}"""))
        // An explicit choice survives either way.
        assertFalse(read("""{"notifyKanbanAlerts":false}"""))
        assertTrue(read("""{"notifyKanbanAlerts":true}"""))
    }

    @Test
    fun explicitChoiceSurvivesRestartIncludingTheDefault() {
        // @EncodeDefault always writes the field, so a future default change cannot alter it.
        assertTrue(write(true).contains("notifyKanbanAlerts"))
        assertTrue(write(false).contains("notifyKanbanAlerts"))
        assertTrue(read(write(true)))
        assertFalse(read(write(false)))
    }
}
