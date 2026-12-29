package com.m57.hermescontrol.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import com.m57.hermescontrol.ui.common.ProvideAppHaptics
import kotlinx.serialization.Serializable

@Serializable
enum class ThemePreference { SYSTEM, LIGHT, DARK }

val LocalThemePreference = compositionLocalOf { ThemePreference.SYSTEM }
val LocalChatFontScale = compositionLocalOf { DEFAULT_CHAT_FONT_SCALE }

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HermesControlTheme(
    themePreference: ThemePreference = LocalThemePreference.current,
    chatFontScale: Float = LocalChatFontScale.current,
    chatBubbleStyle: ChatBubbleStyle = ChatBubbleStyle.SOLID,
    appFont: AppFont = AppFont.DEFAULT,
    content: @Composable () -> Unit,
) {
    val darkTheme =
        when (themePreference) {
            ThemePreference.SYSTEM -> isSystemInDarkTheme()
            ThemePreference.LIGHT -> false
            ThemePreference.DARK -> true
        }

    CompositionLocalProvider(
        LocalThemePreference provides themePreference,
        LocalChatFontScale provides chatFontScale,
        LocalReadingFontFamily provides appFont.readingFamily,
        LocalChatBubbleStyle provides chatBubbleStyle,
        LocalHermesStatusColors provides remember(darkTheme) { homeStatusColors(darkTheme) },
        LocalSpacing provides SpacingDefaults,
        LocalMotion provides MotionDefaults,
    ) {
        MaterialExpressiveTheme(
            colorScheme = homeColorScheme(darkTheme),
            motionScheme = MotionScheme.expressive(),
            typography = remember(appFont) { typographyFor(appFont.family) },
            shapes = HermesShapes,
            content = { ProvideAppHaptics { content() } },
        )
    }
}
