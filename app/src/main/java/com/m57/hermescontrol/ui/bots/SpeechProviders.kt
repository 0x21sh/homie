package com.m57.hermescontrol.ui.bots

import com.m57.hermescontrol.data.model.VoiceLiveMode
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** Fork (homie): the per-profile speech-provider settings stored in the profile's config. */
enum class SpeechProviderSetting(
    val schemaKey: String,
    val section: String,
    val field: String,
) {
    TTS("tts.provider", "tts", "provider"),
    STT("stt.provider", "stt", "provider"),
    VOICE_LIVE("voice.voice_chat_mode", "voice", "voice_chat_mode"),
    ;

    /** Partial config write; the server deep-merges it, so sibling keys stay untouched. */
    fun patch(value: String): Map<String, JsonElement> =
        mapOf(section to JsonObject(mapOf(field to JsonPrimitive(value))))
}

/** Values currently saved in the profile's config; null = never set (server default applies). */
data class SpeechProviders(
    val ttsProvider: String? = null,
    val sttProvider: String? = null,
    val voiceLiveMode: String? = null,
)

internal fun parseSpeechProviders(config: Map<String, JsonElement>): SpeechProviders =
    SpeechProviders(
        ttsProvider = config.stringAt("tts", "provider"),
        sttProvider = config.stringAt("stt", "provider"),
        voiceLiveMode = config.stringAt("voice", "voice_chat_mode"),
    )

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

private fun Map<String, JsonElement>.stringAt(
    section: String,
    key: String,
): String? {
    val block = this[section] as? JsonObject ?: return null
    return (block[key] as? JsonPrimitive)?.takeIf { it.isString }?.content
}
