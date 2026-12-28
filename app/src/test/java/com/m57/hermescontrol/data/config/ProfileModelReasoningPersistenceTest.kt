package com.m57.hermescontrol.data.config

import com.m57.hermescontrol.data.model.ModelRoute
import com.m57.hermescontrol.data.model.reasoningPreferenceKey
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

/** The per-profile reasoning level survives an app restart. */
class ProfileModelReasoningPersistenceTest {
    @Test
    fun reasoningLevelsSurviveAStoreRoundTrip() {
        val route = ModelRoute("deepseek-v4-1-flash", "tinfoil-oauth")
        val stored =
            ServerStoreSerializer.defaultValue.copy(
                profileModelReasoning =
                    mapOf("local:https://example.test:work" to mapOf(route.reasoningPreferenceKey() to "high")),
            )
        val out = ByteArrayOutputStream()
        runBlocking { ServerStoreSerializer.writeTo(stored, out) }

        val read =
            runBlocking {
                ServerStoreSerializer.readFrom(ByteArrayInputStream(out.toByteArray()))
            }

        assertEquals(
            "high",
            read.profileModelReasoning["local:https://example.test:work"]?.get(route.reasoningPreferenceKey()),
        )
    }
}
