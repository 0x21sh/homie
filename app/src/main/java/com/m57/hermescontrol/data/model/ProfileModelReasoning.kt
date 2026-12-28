package com.m57.hermescontrol.data.model

internal fun ModelRoute.reasoningPreferenceKey(): String = "${provider.length}:$provider$model"

/** Fork (homie): a stored level that had to be replaced by a valid one. */
internal data class ProfileReasoningResolution(
    val effort: String?,
    val fellBackFrom: String? = null,
)

/**
 * Levels the server reports for this model, in the server's own order and wording.
 * ``reasoning_efforts`` wins; only a server that declares nothing (older gateway) falls back to
 * the canonical ladder so the picker is never empty. ``none`` is dropped when the model cannot
 * disable reasoning and is always offered when it can.
 */
internal fun ModelCapabilities.profileReasoningChoices(): List<String> {
    if (reasoningSupport == false) return emptyList()
    val reported =
        reasoning_efforts
            .orEmpty()
            .mapNotNull { it.trim().lowercase().takeIf(String::isNotEmpty) }
            .distinct()
            .ifEmpty { CANONICAL_REASONING_EFFORTS }
    return when {
        can_disable_reasoning == false -> reported.filterNot { it == "none" }
        "none" !in reported -> listOf("none") + reported
        else -> reported
    }
}

/** Levels for a model whose capabilities may still be unknown (not yet loaded). */
internal fun profileReasoningChoicesFor(capabilities: ModelCapabilities?): List<String> =
    capabilities?.profileReasoningChoices() ?: CANONICAL_REASONING_EFFORTS

/** A valid default within [choices]: the middle level when offered, else the first real level. */
internal fun defaultProfileReasoning(choices: List<String>): String? =
    when {
        choices.isEmpty() -> null
        "medium" in choices -> "medium"
        else -> choices.firstOrNull { it != "none" } ?: choices.first()
    }

/**
 * Keeps [selected] when the target model offers it; otherwise falls back to a valid default and
 * reports the dropped level in [ProfileReasoningResolution.fellBackFrom] so the UI can show it.
 */
internal fun resolveProfileReasoning(
    selected: String?,
    choices: List<String>,
): ProfileReasoningResolution {
    if (selected != null && selected in choices) return ProfileReasoningResolution(selected)
    return ProfileReasoningResolution(
        effort = defaultProfileReasoning(choices),
        fellBackFrom = selected?.takeIf { it !in choices },
    )
}

internal fun Map<String, String>.profileReasoningFor(
    route: ModelRoute,
    capabilities: ModelCapabilities? = null,
): String? {
    val stored = get(route.reasoningPreferenceKey()) ?: return null
    // Without capabilities the stored level cannot be checked; it was validated when saved.
    if (capabilities == null) return stored
    return stored.takeIf { effort -> effort in capabilities.profileReasoningChoices() }
}

/** The raw stored level for [route], even when it is no longer valid for the model. */
internal fun Map<String, String>.profileReasoningStored(route: ModelRoute): String? =
    get(route.reasoningPreferenceKey())
