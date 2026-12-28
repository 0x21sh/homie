package com.m57.hermescontrol.theme

import com.m57.hermescontrol.data.config.ServerStoreSerializer
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.ByteArrayInputStream

/** Stores written before the theme presets were removed still carry their keys. */
class OldThemeSettingsTest {
    @Test
    fun storeWithPresetAndOwnColorsKeepsEverythingElse() =
        runBlocking {
            for (preset in listOf(
                "DEFAULT",
                "MONOCHROME",
                "GRUVBOX",
                "CATPPUCCIN",
                "AMOLED",
                "NORD",
                "GARNET",
                "CUSTOM",
            )) {
                val json =
                    """{"baseUrl":"http://x/","themePreference":"LIGHT","themePreset":"$preset",""" +
                        """"useDynamicColors":true,"customAccentRgb":8409312,"customBackgroundRgb":13164016,""" +
                        """"chatBubbleStyle":"SOFT"}"""
                val state = ServerStoreSerializer.readFrom(ByteArrayInputStream(json.toByteArray()))

                assertEquals(preset, "http://x/", state.baseUrl)
                assertEquals(preset, ThemePreference.LIGHT, state.themePreference)
                assertEquals(preset, ChatBubbleStyle.SOFT, state.chatBubbleStyle)
            }
        }
}
