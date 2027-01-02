package com.m57.hermescontrol.ui.bots

import com.m57.hermescontrol.data.model.VoiceLiveMode
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** Fork (homie): the per-profile speech-provider settings stored in the profile's config. */
enum class SpeechProviderSetting(
    private vararg val keys: String,
) {
    TTS("tts", "provider"),
    STT("stt", "provider"),
    STT_MODEL("stt"),
    STT_GEMINI_MODE("stt", "gemini", "mode"),
    VOICE_LIVE("voice", "voice_chat_mode"),
    ;

    val schemaKey: String get() = keys.joinToString(".")

    internal fun configPath(provider: String?): List<String>? =
        when (this) {
            STT_MODEL -> provider?.let { listOf("stt", it, if (it == "elevenlabs") "model_id" else "model") }
            STT_GEMINI_MODE -> keys.toList().takeIf { provider == "gemini" }
            else -> keys.toList()
        }
}

/** Values currently saved in the profile's config; null = never set (server default applies). */
data class SpeechProviders(
    val ttsProvider: String? = null,
    val sttProvider: String? = null,
    val voiceLiveMode: String? = null,
    val sttModel: String? = null,
    val sttGeminiMode: String? = null,
) {
    internal fun selected(setting: SpeechProviderSetting): String? =
        when (setting) {
            SpeechProviderSetting.TTS -> ttsProvider
            SpeechProviderSetting.STT -> sttProvider
            SpeechProviderSetting.VOICE_LIVE -> voiceLiveMode
            SpeechProviderSetting.STT_MODEL -> sttModel
            SpeechProviderSetting.STT_GEMINI_MODE -> sttGeminiMode
        }
}

internal fun parseSpeechProviders(config: Map<String, JsonElement>): SpeechProviders {
    val provider = config.stringAt(SpeechProviderSetting.STT.configPath(null))
    return SpeechProviders(
        ttsProvider = config.stringAt(SpeechProviderSetting.TTS.configPath(null)),
        sttProvider = provider,
        voiceLiveMode = config.stringAt(SpeechProviderSetting.VOICE_LIVE.configPath(null)),
        sttModel = config.stringAt(SpeechProviderSetting.STT_MODEL.configPath(provider)),
        sttGeminiMode = config.stringAt(SpeechProviderSetting.STT_GEMINI_MODE.configPath(provider)),
    )
}

/** Updates a single config leaf, preserving its siblings. An empty map builds a partial write. */
internal fun Map<String, JsonElement>.withSpeechSetting(
    path: List<String>,
    value: String,
): Map<String, JsonElement> {
    val key = path.first()
    val updated =
        if (path.size == 1) {
            JsonPrimitive(value)
        } else {
            val section = this[key] as? JsonObject
            JsonObject(section.orEmpty().withSpeechSetting(path.drop(1), value))
        }
    return this + (key to updated)
}

/** `options` of a select field in the gateway's `/api/config/schema`; null when absent. */
internal fun schemaSelectOptions(
    schema: Map<String, JsonElement>?,
    key: String,
): List<String>? {
    val field = ((schema?.get("fields") as? JsonObject)?.get(key) as? JsonObject) ?: return null
    val options = field["options"] as? JsonArray ?: return null
    return options.mapNotNull { option ->
        (option as? JsonPrimitive)?.takeIf { it.isString }?.content
    }
}

/** Engine list the app itself knows, used when the gateway schema omits `voice.voice_chat_mode`. */
internal fun appVoiceLiveOptions(): List<String> = VoiceLiveMode.entries.map { it.wire }

private fun Map<String, JsonElement>.stringAt(path: List<String>?): String? {
    val value = path?.fold(JsonObject(this) as JsonElement?) { node, key -> (node as? JsonObject)?.get(key) }
    return (value as? JsonPrimitive)?.takeIf { it.isString }?.content
}
