package com.m57.hermescontrol.ui.model

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/*
 * Fork (homie): backup models of a bot. They live on the server in the profile's `fallback_providers`
 * (the older `fallback_model` key is still read), which Hermes walks in order when the main model fails.
 */

internal const val FALLBACK_KEY = "fallback_providers"
internal const val LEGACY_FALLBACK_KEY = "fallback_model"

/** One backup route. [raw] keeps fields the app does not edit (`base_url`, `key_env`, …). */
data class BackupModel(
    val provider: String,
    val model: String,
    val raw: JsonObject =
        JsonObject(mapOf("provider" to JsonPrimitive(provider), "model" to JsonPrimitive(model))),
) {
    fun sameRoute(
        otherProvider: String,
        otherModel: String,
    ): Boolean = provider.equals(otherProvider.trim(), true) && model.equals(otherModel.trim(), true)

    fun sameEntry(other: BackupModel): Boolean =
        sameRoute(other.provider, other.model) && raw["base_url"] == other.raw["base_url"]
}

enum class BackupRejection { INCOMPLETE, DUPLICATE, SAME_AS_MAIN }

/** The chain as the server builds it: both keys, unusable entries skipped, first of each route wins. */
internal fun parseBackupModels(config: Map<String, JsonElement>): List<BackupModel> {
    val chain = mutableListOf<BackupModel>()
    listOf(FALLBACK_KEY, LEGACY_FALLBACK_KEY).forEach { key ->
        val entries =
            when (val value = config[key]) {
                is JsonArray -> value
                is JsonObject -> listOf(value)
                else -> emptyList()
            }
        entries.filterIsInstance<JsonObject>().forEach { raw ->
            val provider = raw.text("provider")
            val model = raw.text("model")
            if (provider.isNotEmpty() && model.isNotEmpty()) {
                val entry = BackupModel(provider, model, raw)
                if (chain.none { it.sameEntry(entry) }) chain += entry
            }
        }
    }
    return chain
}

private fun JsonObject.text(key: String): String = (this[key] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()

/** The config keys to write. The legacy key is emptied when present, so there is one source of truth. */
internal fun backupConfigPatch(
    previous: Map<String, JsonElement>,
    chain: List<BackupModel>,
): Map<String, JsonElement> =
    buildMap {
        put(FALLBACK_KEY, JsonArray(chain.map { it.raw }))
        if (previous[LEGACY_FALLBACK_KEY] != null) put(LEGACY_FALLBACK_KEY, JsonArray(emptyList()))
    }

/** Why [provider]/[model] cannot take the slot [replacing] (null = append), or null if it can. */
internal fun backupRejection(
    chain: List<BackupModel>,
    provider: String,
    model: String,
    mainProvider: String,
    mainModel: String,
    replacing: BackupModel? = null,
): BackupRejection? =
    when {
        provider.isBlank() || model.isBlank() -> {
            BackupRejection.INCOMPLETE
        }

        provider.trim().equals(mainProvider, true) && model.trim().equals(mainModel, true) -> {
            BackupRejection.SAME_AS_MAIN
        }

        chain.any { it.sameRoute(provider, model) && !(replacing != null && it.sameEntry(replacing)) } -> {
            BackupRejection.DUPLICATE
        }

        else -> {
            null
        }
    }

/** [chain] with [target] moved by [delta] places; unchanged when it cannot move there. */
internal fun moveBackup(
    chain: List<BackupModel>,
    target: BackupModel,
    delta: Int,
): List<BackupModel> {
    val from = chain.indexOfFirst { it.sameEntry(target) }
    val to = from + delta
    if (from < 0 || to !in chain.indices) return chain
    return chain.toMutableList().apply { add(to, removeAt(from)) }
}
