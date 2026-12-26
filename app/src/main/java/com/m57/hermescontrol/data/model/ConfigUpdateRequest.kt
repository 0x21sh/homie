package com.m57.hermescontrol.data.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

/** Fork (homie): partial write to a profile's config; the server deep-merges it (lists are replaced). */
@Serializable
data class ConfigUpdateRequest(
    val config: Map<String, JsonElement>,
    val profile: String? = null,
)
