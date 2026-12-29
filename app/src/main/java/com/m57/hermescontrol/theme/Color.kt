package com.m57.hermescontrol.theme

import androidx.compose.ui.graphics.Color

// Color tokens of the app. HomeScheme.kt maps the Home* / HomeLight* tokens to the Material roles.

// Semantic status colors (always brand-defined).
val StatusGreen = Color(0xFF3DDC84)
val StatusGreenContainer = Color(0xFF143A23)
val StatusRed = Color(0xFFFF5C5C)
val StatusRedContainer = Color(0xFF3D1414)
val StatusYellow = Color(0xFFFFB627)
val StatusYellowContainer = Color(0xFF3D2F0F)
val StatusBlue = Color(0xFF4DA8FF)
val StatusBlueContainer = Color(0xFF0F2A3D)
val StatusGrey = Color(0xFF9E9E9E)
val StatusGreyDark = Color(0xFF1A1A24)
val StatusGreyLight = Color(0xFFF5F5F5)

// Chat-specific fallback tokens (default theme surface text colors).
val DarkOnSurface = Color(0xFFE6E6E6)
val LightOnSurface = Color(0xFF1A1A24)

// Syntax highlighting tokens (code blocks) — VS Code Dark+ palette — good
// general readability in both modes. Consumed by CodeBlockCard.
val CodeKeyword = Color(0xFF569CD6) // blue — for val, fun, class, etc.
val CodeString = Color(0xFFCE9178) // orange — for "string literals"
val CodeComment = Color(0xFF6A9955) // green — for // comments
val CodeNumber = Color(0xFFB5CEA8) // light green — for 42, 0xFF
val CodePunctuation = Color(0xFFD4D4D4) // gray — for {, (, ;, etc.

// Code block / terminal surface colors (issue #659).
val CodeTerminalBg = Color(0xFF1E1E1E)
val CodeTerminalBorder = Color(0xFF333333)
val CodeTerminalText = Color(0xFFD4D4D4)
val CodeTerminalMuted = Color(0xFF808080)

// Diff viewer tokens (issue #738).
val CodeDiffAddBg = Color(0x263DDC84)
val CodeDiffAddText = Color(0xFF3DDC84)
val CodeDiffDeleteBg = Color(0x26FF5C5C)
val CodeDiffDeleteText = Color(0xFFFF5C5C)
val CodeDiffHunkBg = Color(0x264DA8FF)
val CodeDiffHunkText = Color(0xFF4DA8FF)

// Custom vector icons — default fill for hand-declared ImageVector icons
// (e.g. NeurologyIcon). Mirrors Material's own icon set: vectors are drawn
// opaque black and Icon()'s tint (LocalContentColor) replaces the RGB at
// draw time — only the alpha channel survives, so this must stay opaque.
val IconDefaultFill = Color.Black

/** Opaque end of an alpha mask; the colour itself is never visible. */
internal val FadeMaskOpaque = Color.Black

/** Neutral fallback for an unreadable user colour. */
internal val UnparsedColorFallback = Color.Gray

/**
 * Safely parse a hex color string (#RGB, #RRGGBB, or #AARRGGBB), returning [fallback] if invalid.
 */
fun parseHexColor(
    hex: String?,
    fallback: Color,
): Color {
    if (hex.isNullOrBlank()) return fallback
    val clean = hex.removePrefix("#").trim()
    return try {
        val parsed = clean.toLong(16)
        when (clean.length) {
            6 -> Color((0xFF000000 or parsed).toInt())
            8 -> Color(parsed.toInt())
            else -> fallback
        }
    } catch (_: Exception) {
        fallback
    }
}

private val HSL_COLOR =
    Regex("""^hsla?\(\s*([\d.]+)(?:deg)?[\s,]+([\d.]+)%[\s,]+([\d.]+)%\s*(?:[,/]\s*[\d.]+%?\s*)?\)$""")

/**
 * Parse a project color chosen in the desktop app: CSS `hsl(210 68% 58%)` (space or comma
 * separated) or hex. Returns null for anything else so callers can simply omit the accent.
 */
fun parseProjectColor(raw: String?): Color? {
    val value = raw?.trim().orEmpty()
    if (value.isEmpty()) return null
    if (value.startsWith("#")) return parseHexColor(value, Color.Unspecified).takeIf { it != Color.Unspecified }
    val match = HSL_COLOR.matchEntire(value.lowercase()) ?: return null
    val (hue, saturation, lightness) = match.destructured
    val h = hue.toFloatOrNull() ?: return null
    val s = saturation.toFloatOrNull()?.div(100f) ?: return null
    val l = lightness.toFloatOrNull()?.div(100f) ?: return null
    if (h !in 0f..360f || s !in 0f..1f || l !in 0f..1f) return null
    return Color.hsl(h % 360f, s, l)
}

/** Pure white glyph for filled accent controls (composer action button) when it is legible on the primary. */
val GlyphWhite = Color(0xFFFFFFFF)

// Central dark canvas: the background upstream gets from dynamicDarkColorScheme() with the stock system
// palette (measured #121318) — neutral, no green cast, not pure black. Dark* steps follow that scheme.
val DarkCanvasBase = Color(0xFF121318)
val DarkCanvasLowest = Color(0xFF0D0E13)
val DarkCanvasLow = Color(0xFF1A1B20)
val DarkCanvasHigh = Color(0xFF282A2F)
val DarkCanvasHighest = Color(0xFF33353A)

// Fork (homie): design system variant C (Google Tonal Cards) — values from HOMIE_DESIGN_SYSTEM.md 2.1.
// Neutral slate dark palette to avoid harsh pure black/white contrast.
val HomeCanvas = DarkCanvasBase
val HomeChatCanvas = DarkCanvasBase
val HomeInk = Color(0xFFE4E5EC)
val HomeMuted = Color(0xFF989BA8)
val HomeBubble = Color(0xFF24262E)
val HomeHighest = Color(0xFF2E313B)

// Disc behind the dark v5 bot characters; the same in light and dark mode so the figure stays readable.
val BotIconDisc = Color(0xFFEAEBEC)

// Outgoing (user) chat bubble: desaturated slate blue instead of vivid royal blue (7.1:1 contrast with HomeInk).
val HomeBubbleUser = Color(0xFF1E2D44)
val HomeOnBubbleUser = Color(0xFFE8F0FE)
val HomeChip = DarkCanvasLow
val HomeField = Color(0xFF1B1C22)
val HomeHairline = Color(0x12FFFFFF)

// Outline of fields and outlined controls (non-text, 3:1); the hairline stays for dividers.
val HomeOutline = Color(0xFF889294)
val HomeAccent = Color(0xFF8AB4F8)
val HomeOnAccent = Color(0xFF0B2242)
val HomeError = Color(0xFFF28B82)

// Timestamps, chevrons, metadata (design token onSurfaceSubtle).
val HomeSubtle = Color(0xFF6D707D)
val HomeLightSubtle = Color(0xFF888C98)
val HomeLightError = Color(0xFFC5221F)
val HomeLightHairline = Color(0x12000000)
val HomeSecondary = Color(0xFFB2CBD0)

// Light mode.
val HomeLightCanvas = Color(0xFFF3F5F8)
val HomeLightField = Color(0xFFFFFFFF)
val HomeLightBubble = Color(0xFFEAEEF4)
val HomeLightHighest = Color(0xFFDFE5EE)
val HomeLightInk = Color(0xFF1B1C20)
val HomeLightMuted = Color(0xFF5C606C)
val HomeLightAccent = Color(0xFF1669D5)
val HomeLightBubbleUser = Color(0xFFD2E3FC)
val HomeLightOnBubbleUser = Color(0xFF0C2C59)
val HomeLightSecondary = Color(0xFF4A6367)
val HomeLightOutline = Color(0xFF6F797B)
val HomeLightOnAccent = Color(0xFFFFFFFF)

// Fork (homie): model sheet (Model-Sheet redesign) — values from the approved mockup
// (homie-mockups/model-sheet-redesign). Dark values are the mockup's, light values follow the HomeLight* steps.
val HomeAccentDeep = Color(0xFF3F6CB8)
val HomeSheetField = Color(0xFF15161B)
val HomeSheetInset = Color(0xFF1B1D24)
val HomeSheetStop = Color(0xFF2A2C34)
val HomeSheetActiveCard = Color(0xFF20293A)
val HomeLightAccentDeep = Color(0xFF0E4BA8)
val HomeLightSheetField = Color(0xFFECEFF5)
val HomeLightSheetInset = Color(0xFFF2F4F9)
val HomeLightSheetStop = Color(0xFFC6CDDA)
val HomeLightSheetActiveCard = Color(0xFFE1ECFC)
// Fork (homie): bot chats list redesign — unread card surface from the approved mockup
// (homie-mockups/bot-chats-redesign); dark value is the mockup's, light follows the HomeLight* steps.
val HomeUnreadChatCard = Color(0xFF20293A)
val HomeLightUnreadChatCard = Color(0xFFE1ECFC)

// Tertiary accent (teal) and the text on it.
val HomeTertiary = Color(0xFF80D5D2)
val HomeOnTertiary = DarkCanvasLowest
val HomeLightTertiary = Color(0xFF006A68)
val HomeLightOnTertiary = Color(0xFFF5FAFC)

// Text on filled error controls.
val HomeOnError = DarkCanvasLowest
val HomeLightOnError = Color(0xFFF5FAFC)

// Warnings are the only status with a colour of its own besides errors.
val HomeWarning = Color(0xFFECC248)
val HomeWarningContainer = DarkCanvasHigh
val HomeOnWarning = DarkCanvasLowest
val HomeLightWarning = Color(0xFF725C00)
val HomeLightWarningContainer = Color(0xFFE3E8EA)
val HomeLightOnWarning = Color(0xFFF5FAFC)

// Long-press overlay dim: always black so the focused message pops in light and dark themes.
val LongPressScrim = Color.Black
