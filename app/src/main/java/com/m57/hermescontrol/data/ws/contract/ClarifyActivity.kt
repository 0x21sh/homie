package com.m57.hermescontrol.data.ws.contract

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ClarifyActivityParams(
    @SerialName("session_id") val sessionId: String,
    @SerialName("request_id") val requestId: String,
    val profile: String? = null,
)

@Serializable
data class ClarifyActivityResult(
    val status: String,
)
