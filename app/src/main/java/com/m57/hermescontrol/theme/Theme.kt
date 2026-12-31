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
    appDesign: AppDesign = LocalAppDesign.current,
    content: @Composable () -> Unit,
) {
    val darkTheme =
        when (themePreference) {
            ThemePreference.SYSTEM -> isSystemInDarkTheme()
            ThemePreference.LIGHT -> false
            ThemePreference.DARK -> true
        }
    val orbit = appDesign == AppDesign.ORBIT
    val classic = appDesign == AppDesign.CLASSIC
    val colorScheme =
        remember(appDesign, darkTheme) {
            when {
                orbit -> orbitColorScheme(darkTheme)
                classic -> classicColorScheme(darkTheme)
                else -> homeColorScheme(darkTheme)
            }
        }
    val statusColors =
        remember(appDesign, darkTheme) {
            when {
                orbit -> orbitStatusColors(darkTheme)
                classic -> classicStatusColors(darkTheme)
                else -> homeStatusColors(darkTheme)
            }
        }

    CompositionLocalProvider(
        LocalAppDesign provides appDesign,
        LocalThemePreference provides themePreference,
        LocalChatFontScale provides chatFontScale,
        LocalReadingFontFamily provides appFont.readingFamily,
        LocalAppFont provides appFont,
        LocalChatBubbleStyle provides chatBubbleStyle,
        LocalHermesStatusColors provides statusColors,
        LocalSpacing provides SpacingDefaults,
        LocalMotion provides MotionDefaults,
    ) {
        MaterialExpressiveTheme(
            colorScheme = colorScheme,
            motionScheme = MotionScheme.expressive(),
            typography =
                remember(appDesign, appFont) {
                    when (appDesign) {
                        AppDesign.ORBIT -> orbitTypography(appFont.family)
                        AppDesign.CLASSIC -> classicTypographyFor(appFont.family)
                        else -> typographyForDesign(appDesign, appFont)
                    }
                },
            shapes =
                remember(appDesign) {
                    when (appDesign) {
                        AppDesign.ORBIT -> OrbitShapes
                        AppDesign.CLASSIC -> ClassicShapes
                        else -> shapesForDesign(appDesign)
                    }
                },
            content = { ProvideAppHaptics { content() } },
        )
    }
}
