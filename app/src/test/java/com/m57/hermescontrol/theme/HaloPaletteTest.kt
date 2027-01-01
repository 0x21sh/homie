package com.m57.hermescontrol.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import com.m57.hermescontrol.data.local.PaletteRole
import org.junit.Assert.assertEquals
import org.junit.Test

class HaloPaletteTest {
    @Test
    fun eachOverrideChangesOnlyItsRoleInBothModes() {
        val custom = Color(0xFFAABBCC)

        for (dark in listOf(false, true)) {
            val scheme = colorSchemeForDesign(AppDesign.CLASSIC, dark)
            val defaults = HaloPalette().renderedColors(scheme)
            val changes =
                mapOf(
                    PaletteRole.ACCENT to setOf(PaletteRole.ACCENT, PaletteRole.USER_BACKGROUND, PaletteRole.USER_TEXT),
                    PaletteRole.USER_BACKGROUND to setOf(PaletteRole.USER_BACKGROUND, PaletteRole.USER_TEXT),
                    PaletteRole.USER_TEXT to setOf(PaletteRole.USER_TEXT),
                    PaletteRole.BOT_BACKGROUND to setOf(PaletteRole.BOT_BACKGROUND, PaletteRole.BOT_TEXT),
                    PaletteRole.BOT_TEXT to setOf(PaletteRole.BOT_TEXT),
                    PaletteRole.CHAT_BACKGROUND to setOf(PaletteRole.CHAT_BACKGROUND),
                    PaletteRole.NORMAL_TEXT to setOf(PaletteRole.NORMAL_TEXT),
                )

            for ((role, expectedChanges) in changes) {
                // Dark fills in light mode and light fills in dark mode force Auto ink to change.
                val fill = if (role == PaletteRole.BOT_BACKGROUND && dark) Color.White else Color.Black
                val accentScheme =
                    if (role == PaletteRole.ACCENT) {
                        val accent = if (dark) "#000000" else "#FFFFFF"
                        colorSchemeForDesign(AppDesign.CLASSIC, dark, accent)
                    } else {
                        scheme
                    }
                val palette =
                    when (role) {
                        PaletteRole.ACCENT -> {
                            HaloPalette()
                        }

                        PaletteRole.USER_BACKGROUND -> {
                            HaloPalette(
                                userBackground = if (dark) Color.Black else Color.White,
                            )
                        }

                        PaletteRole.USER_TEXT -> {
                            HaloPalette(userText = custom)
                        }

                        PaletteRole.BOT_BACKGROUND -> {
                            HaloPalette(botBackground = fill)
                        }

                        PaletteRole.BOT_TEXT -> {
                            HaloPalette(botText = custom)
                        }

                        PaletteRole.CHAT_BACKGROUND -> {
                            HaloPalette(chatBackground = custom)
                        }

                        PaletteRole.NORMAL_TEXT -> {
                            HaloPalette(normalText = custom)
                        }
                    }
                val result = palette.renderedColors(accentScheme)
                assertEquals(
                    "$role in dark=$dark",
                    expectedChanges,
                    result.keys.filter { result[it] != defaults[it] }.toSet(),
                )
            }
        }
    }

    @Test
    fun manualBubbleTextSurvivesFillAndModeChangesAndOrbitUsesDefaults() {
        val ownText = Color(0xFFE0E7FF)
        val botText = Color(0xFFFEF3C7)
        val palette =
            HaloPalette(
                userBackground = Color.White,
                userText = ownText,
                botBackground = Color.Black,
                botText = botText,
                chatBackground = Color.White,
                normalText = Color.Black,
            )
        for (dark in listOf(false, true)) {
            val halo = colorSchemeForDesign(AppDesign.CLASSIC, dark, "#0D9488")
            val resolved = palette.forDesign(AppDesign.CLASSIC).renderedColors(halo)
            assertEquals(ownText, resolved[PaletteRole.USER_TEXT])
            assertEquals(botText, resolved[PaletteRole.BOT_TEXT])
            assertEquals(Color.White, resolved[PaletteRole.USER_BACKGROUND])
            assertEquals(Color.Black, resolved[PaletteRole.BOT_BACKGROUND])
            assertEquals(Color.White, resolved[PaletteRole.CHAT_BACKGROUND])
            assertEquals(Color.Black, resolved[PaletteRole.NORMAL_TEXT])

            val orbit = colorSchemeForDesign(AppDesign.ORBIT, dark, "#0D9488")
            assertEquals(colorSchemeForDesign(AppDesign.ORBIT, dark).primary, orbit.primary)
            assertEquals(HaloPalette().renderedColors(orbit), palette.forDesign(AppDesign.ORBIT).renderedColors(orbit))
        }
    }

    private fun HaloPalette.renderedColors(scheme: ColorScheme): Map<PaletteRole, Color> {
        val own = userBubble(scheme)
        val bot = botBubble(scheme.surfaceContainer, scheme.onSurface)
        return mapOf(
            PaletteRole.ACCENT to scheme.primary,
            PaletteRole.USER_BACKGROUND to own.background,
            PaletteRole.USER_TEXT to own.text,
            PaletteRole.BOT_BACKGROUND to bot.background,
            PaletteRole.BOT_TEXT to bot.text,
            PaletteRole.CHAT_BACKGROUND to chatCanvas(scheme),
            PaletteRole.NORMAL_TEXT to applyNormalText(scheme).onSurface,
        )
    }
}
