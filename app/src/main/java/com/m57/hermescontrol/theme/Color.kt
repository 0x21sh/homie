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

// Grok × Gemini, DESIGN_SPEC §2: neutral canvas and three raised surfaces.
val DarkCanvasBase = Color(0xFF0E0F12)
val DarkCanvasLowest = Color(0xFF0D0E13)
val DarkCanvasLow = Color(0xFF16181D)
val DarkCanvasHigh = Color(0xFF1F2229)
val DarkCanvasHighest = Color(0xFF2A2E37)

val HomeCanvas = DarkCanvasBase
val HomeChatCanvas = DarkCanvasBase
val HomeInk = Color(0xFFF2F4F8)
val HomeMuted = Color(0xFF9AA2B1)
val HomeBubble = DarkCanvasHigh
val HomeHighest = DarkCanvasHighest

// Disc behind the dark v5 bot characters; the same in light and dark mode so the figure stays readable.
val BotIconDisc = Color(0xFFEAEBEC)

// Tonal fallback for raised accent containers; custom bot accents are independent.
val HomeBubbleUser = Color(0xFF1E2D44)
val HomeOnBubbleUser = Color(0xFFE8F0FE)
val HomeChip = DarkCanvasLow
val HomeField = DarkCanvasLow
val HomeHairline = Color(0x12FFFFFF)

// Outline of fields and outlined controls (non-text, 3:1); the hairline stays for dividers.
val HomeOutline = Color(0xFF889294)
val HomeAccent = Color(0xFF8AB4F8)
val HomeOnAccent = Color(0xFF0B2242)
val HomeError = Color(0xFFF28B82)

// Timestamps, chevrons, metadata (design token onSurfaceSubtle).
val HomeSubtle = Color(0xFF6B7382)
val HomeLightSubtle = Color(0xFF7A8394)
val HomeLightError = Color(0xFFD93025)
val HomeLightHairline = Color(0x14111318)
val HomeSecondary = Color(0xFFB2CBD0)

// Light mode.
val HomeLightCanvas = Color(0xFFF6F7F9)
val HomeLightField = Color(0xFFFFFFFF)
val HomeLightBubble = Color(0xFFEEF1F5)
val HomeLightHighest = Color(0xFFE3E8EF)
val HomeLightInk = Color(0xFF111318)
val HomeLightMuted = Color(0xFF555D6E)
val HomeLightAccent = Color(0xFF1A73E8)
val HomeLightBubbleUser = Color(0xFFD2E3FC)
val HomeLightOnBubbleUser = Color(0xFF0C2C59)
val HomeLightSecondary = Color(0xFF4A6367)
val HomeLightOutline = Color(0xFF6F797B)
val HomeLightOnAccent = Color(0xFFFFFFFF)

// Fork (homie): model sheet (Model-Sheet redesign) — values from the approved mockup
// (homie-mockups/model-sheet-redesign). Dark values are the mockup's, light values follow the HomeLight* steps.
val HomeAccentDeep = Color(0xFF3F6CB8)
val HomeSheetField = HomeField
val HomeSheetInset = HomeBubble
val HomeSheetStop = HomeHighest
val HomeSheetActiveCard = Color(0xFF20293A)
val HomeLightAccentDeep = Color(0xFF0E4BA8)
val HomeLightSheetField = HomeLightBubble
val HomeLightSheetInset = HomeLightCanvas
val HomeLightSheetStop = HomeLightHighest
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
val HomeLightOnError = GlyphWhite

// Success is intentionally distinct from informational blue in both modes.
val HomeSuccess = Color(0xFF7BD88F)
val HomeLightSuccess = Color(0xFF1E8E3E)
val HomeLightOnErrorContainer = Color(0xFFAD2119)

val HomeWarning = Color(0xFFF6C169)
val HomeWarningContainer = DarkCanvasHigh
val HomeOnWarning = DarkCanvasLowest
val HomeLightWarning = Color(0xFFB06000)
val HomeLightWarningContainer = Color(0xFFE3E8EA)
val HomeLightOnWarning = GlyphWhite

// Long-press overlay dim: always black so the focused message pops in light and dark themes.
val LongPressScrim = Color.Black
