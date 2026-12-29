package com.m57.hermescontrol.data.config

import com.m57.hermescontrol.theme.CHAT_FONT_SCALE_PRESETS
import com.m57.hermescontrol.theme.DEFAULT_CHAT_FONT_SCALE
import com.m57.hermescontrol.theme.DEFAULT_CHAT_FONT_SCALE_INDEX
import com.m57.hermescontrol.theme.chatFontScaleForIndex
import com.m57.hermescontrol.theme.chatFontScaleIndex
import com.m57.hermescontrol.ui.chat.components.CHAT_ZOOM_STEP_DOWN_RATIO
import com.m57.hermescontrol.ui.chat.components.CHAT_ZOOM_STEP_UP_RATIO
import com.m57.hermescontrol.ui.chat.components.stepChatFontScale
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

/** A new default must reach new installs only, and pinching must pass through it. */
class ChatFontScalePersistenceTest {
    private fun read(json: String): Float =
        runBlocking { ServerStoreSerializer.readFrom(ByteArrayInputStream(json.toByteArray())).chatFontScale }

    private fun write(scale: Float): String =
        runBlocking {
            val out = ByteArrayOutputStream()
            ServerStoreSerializer.writeTo(ServerStoreSerializer.defaultValue.copy(chatFontScale = scale), out)
            out.toString()
        }

    @Test
    fun newInstallStartsAtDefault() {
        assertEquals(1.0f, ServerStoreSerializer.defaultValue.chatFontScale)
    }

    @Test
    fun existingStoresKeepTheirSize() {
        assertEquals(1.0f, read("""{"chatFontScale":1.0}"""))
        // 1.1 was the default before 1.15 and is no pinch preset any more.
        assertEquals(1.1f, read("""{"chatFontScale":1.1}"""))
        // 1.2 was the default and therefore never written.
        assertEquals(1.2f, read("""{"port":9119}"""))
    }

    @Test
    fun everySizeSurvivesRestartIncludingTheDefault() {
        assertTrue(write(DEFAULT_CHAT_FONT_SCALE).contains("chatFontScale"))
        (CHAT_FONT_SCALE_PRESETS + 1.1f).forEach { assertEquals(it, read(write(it))) }
    }

    @Test
    fun pinchStepsAwayFromAndBackToTheDefault() {
        val start = chatFontScaleIndex(DEFAULT_CHAT_FONT_SCALE)
        assertEquals(DEFAULT_CHAT_FONT_SCALE_INDEX, start)
        assertEquals(DEFAULT_CHAT_FONT_SCALE, chatFontScaleForIndex(start))
        val up = stepChatFontScale(start, CHAT_ZOOM_STEP_UP_RATIO).index
        assertEquals(1.15f, chatFontScaleForIndex(up))
        val back = stepChatFontScale(up, CHAT_ZOOM_STEP_DOWN_RATIO).index
        assertEquals(DEFAULT_CHAT_FONT_SCALE, chatFontScaleForIndex(back))
        assertEquals(0.85f, chatFontScaleForIndex(stepChatFontScale(start, CHAT_ZOOM_STEP_DOWN_RATIO).index))
    }
}
