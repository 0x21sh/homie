package com.m57.hermescontrol.data.model

internal fun ModelRoute.reasoningPreferenceKey(): String = "${provider.length}:$provider$model"

internal fun ModelCapabilities.profileReasoningChoices(): List<String> =
    if (reasoningSupport == false) {
        emptyList()
    } else {
        normalizedReasoningEfforts.orEmpty().filterNot { it == "none" && can_disable_reasoning == false }
    }

internal fun Map<String, String>.profileReasoningFor(
    route: ModelRoute,
    capabilities: ModelCapabilities? = null,
): String? =
    get(route.reasoningPreferenceKey())?.takeIf { effort ->
        effort in CANONICAL_REASONING_EFFORTS &&
            capabilities?.reasoningSupport != false &&
            (effort != "none" || capabilities?.can_disable_reasoning != false) &&
            (
                capabilities?.reasoning_efforts.isNullOrEmpty() ||
                    effort in capabilities.profileReasoningChoices()
            )
    }
