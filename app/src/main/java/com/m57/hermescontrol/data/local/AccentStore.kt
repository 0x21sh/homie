package com.m57.hermescontrol.data.local

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

enum class PaletteRole(
    internal val key: String,
) {
    ACCENT("accent_hex"),
    USER_BACKGROUND("user_bubble_background_hex"),
    USER_TEXT("user_bubble_text_hex"),
    BOT_BACKGROUND("bot_bubble_background_hex"),
    BOT_TEXT("bot_bubble_text_hex"),
    CHAT_BACKGROUND("chat_background_hex"),
    NORMAL_TEXT("normal_text_hex"),
}

/** Persistence seam so the store is testable without Android. */
interface AccentPersistence {
    fun load(role: PaletteRole): String?

    fun save(
        role: PaletteRole,
        hex: String?,
    )
}

class SharedPreferencesAccentPersistence(
    context: Context,
) : AccentPersistence {
    private val prefs = context.applicationContext.getSharedPreferences("homie_accent", Context.MODE_PRIVATE)

    override fun load(role: PaletteRole): String? = prefs.getString(role.key, null)

    override fun save(
        role: PaletteRole,
        hex: String?,
    ) {
        prefs.edit().putString(role.key, hex).apply()
    }
}

/** Device-wide Halo palette. Each role stores an opaque #RRGGBB or null for Auto. */
object AccentStore {
    private val HexColor = Regex("#[0-9A-F]{6}")
    private var persistence: AccentPersistence? = null
    private val choices = PaletteRole.entries.associateWith { MutableStateFlow<String?>(null) }

    private val colors = choices.mapValues { (_, choice) -> choice.asStateFlow() }

    fun color(role: PaletteRole) = colors.getValue(role)

    val accent = color(PaletteRole.ACCENT)
    val userBubbleText = color(PaletteRole.USER_TEXT)

    fun init(context: Context) {
        attach(SharedPreferencesAccentPersistence(context))
    }

    @Synchronized
    internal fun attach(store: AccentPersistence) {
        persistence = store
        choices.forEach { (role, choice) -> choice.value = normalize(store.load(role)) }
    }

    fun setAccent(hex: String?) = setColor(PaletteRole.ACCENT, hex)

    fun setUserBubbleText(hex: String?) = setColor(PaletteRole.USER_TEXT, hex)

    @Synchronized
    fun setColor(
        role: PaletteRole,
        hex: String?,
    ) {
        val value = normalize(hex)
        if (hex != null && value == null) return
        val choice = choices.getValue(role)
        if (choice.value == value) return
        persistence?.save(role, value)
        choice.value = value
    }

    private fun normalize(hex: String?): String? = hex?.uppercase(Locale.ROOT)?.takeIf { HexColor.matches(it) }
}
