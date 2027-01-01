package com.m57.hermescontrol.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.takeOrElse
import com.m57.hermescontrol.data.local.AccentStore
import com.m57.hermescontrol.data.local.PaletteRole

data class HaloPalette(
    val userBackground: Color = Color.Unspecified,
    val userText: Color = Color.Unspecified,
    val botBackground: Color = Color.Unspecified,
    val botText: Color = Color.Unspecified,
    val chatBackground: Color = Color.Unspecified,
    val normalText: Color = Color.Unspecified,
)

internal data class MessageColors(
    val background: Color,
    val text: Color,
)

internal val LocalHaloPalette = compositionLocalOf { HaloPalette() }
internal val LocalDefaultSurfaceText = compositionLocalOf { Color.Unspecified }

internal fun HaloPalette.userBubble(scheme: ColorScheme) =
    messageColors(userBackground, userText, scheme.primary, scheme.onPrimary)

internal fun HaloPalette.botBubble(
    defaultBackground: Color,
    defaultText: Color,
) = messageColors(botBackground, botText, defaultBackground, defaultText)

internal fun HaloPalette.chatCanvas(scheme: ColorScheme) = chatBackground.takeOrElse { scheme.background }

internal fun HaloPalette.applyNormalText(scheme: ColorScheme): ColorScheme =
    if (normalText == Color.Unspecified) scheme else scheme.copy(onSurface = normalText, onBackground = normalText)

private fun messageColors(
    background: Color,
    text: Color,
    defaultBackground: Color,
    defaultText: Color,
) = MessageColors(
    background.takeOrElse { defaultBackground },
    text.takeOrElse { if (background == Color.Unspecified) defaultText else onAccentColor(background) },
)

internal fun HaloPalette.forDesign(design: AppDesign) = if (design == AppDesign.CLASSIC) this else HaloPalette()

@Composable
internal fun storedHaloPalette() =
    HaloPalette(
        userBackground = storedColor(PaletteRole.USER_BACKGROUND),
        userText = storedColor(PaletteRole.USER_TEXT),
        botBackground = storedColor(PaletteRole.BOT_BACKGROUND),
        botText = storedColor(PaletteRole.BOT_TEXT),
        chatBackground = storedColor(PaletteRole.CHAT_BACKGROUND),
        normalText = storedColor(PaletteRole.NORMAL_TEXT),
    )

@Composable
private fun storedColor(role: PaletteRole): Color {
    val hex by AccentStore.color(role).collectAsState()
    return parseHexColor(hex, Color.Unspecified)
}
