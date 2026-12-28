package com.m57.hermescontrol.data.model

import kotlinx.serialization.Serializable

/** Fork (homie): the gateway's saved machines, `GET /api/gateway-connections` (web surface only). */
@Serializable
data class GatewayConnectionsResponse(
    val connections: List<SavedGatewayConnection> = emptyList(),
)

/** One saved machine; `kind` "local" is the gateway itself. */
@Serializable
data class SavedGatewayConnection(
    val id: String,
    val kind: String? = null,
    val label: String? = null,
    val name: String? = null,
)
