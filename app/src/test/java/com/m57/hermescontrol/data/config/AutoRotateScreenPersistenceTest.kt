package com.m57.hermescontrol.data.config

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

/** Settings → General → „Bildschirm automatisch drehen": off by default, survives a restart. */
class AutoRotateScreenPersistenceTest {
    private fun read(json: String): Boolean =
        runBlocking { ServerStoreSerializer.readFrom(ByteArrayInputStream(json.toByteArray())).autoRotateScreenEnabled }

    private fun write(enabled: Boolean): String =
        runBlocking {
            val out = ByteArrayOutputStream()
            ServerStoreSerializer.writeTo(
                ServerStoreSerializer.defaultValue.copy(autoRotateScreenEnabled = enabled),
                out,
            )
            out.toString()
        }

    @Test
    fun freshInstallDefaultsToOff() {
        assertFalse(ServerStoreSerializer.defaultValue.autoRotateScreenEnabled)
        assertFalse(read("{}"))
    }

    @Test
    fun existingStoresWithoutTheKeyStayOff() {
        // Stores written before the setting existed lock to portrait like a fresh install.
        assertFalse(read("""{"port":9119,"hapticFeedbackEnabled":true}"""))
    }

    @Test
    fun valueSurvivesRestart() {
        assertTrue(write(true).contains("autoRotateScreenEnabled"))
        assertTrue(read(write(true)))
        assertFalse(read(write(false)))
    }
}
