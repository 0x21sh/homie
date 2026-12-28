package com.m57.hermescontrol.data.ws.contract

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive

@Serializable
data class SessionEventsSinceParams(
    @SerialName("session_id") val sessionId: String,
    @SerialName("last_seen") val lastSeen: Int? = null,
    // The session's own numbering (`replay_epoch` of its frames), never the process epoch of `gateway.ready`.
    @SerialName("replay_epoch") val replayEpoch: String? = null,
    // Page size; only the session authority takes it, and it is only sent after it answered `more`.
    @Transient val maxBytes: Int? = null,
) : AuthorityWireExtras { // NO profile field: profile is injected by WsProfileParams only.
    override fun extras(): Map<String, JsonElement> =
        maxBytes?.let { mapOf("max_bytes" to JsonPrimitive(it)) }.orEmpty()
}

// Tolerant reader: every field nullable/defaulted, mirrors what the old untyped parser tolerated.
@Serializable
data class SessionEventsSinceResult(
    val events: List<JsonElement>? = null,
    @SerialName("latest_seq") val latestSeq: Int? = null,
    val truncated: Boolean? = null,
    val epoch: String? = null,
    @SerialName("replay_epoch") val replayEpoch: String? = null,
    @SerialName("snapshot_required") val snapshotRequired: Boolean? = null,
    val more: Boolean? = null,
)
