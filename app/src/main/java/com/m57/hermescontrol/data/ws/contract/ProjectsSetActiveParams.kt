package com.m57.hermescontrol.data.ws.contract

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** `projects.set_active`: a null [id] clears the selection; WsProfileParams injects the profile. */
@Serializable
data class ProjectsSetActiveParams(
    @SerialName("id") val id: String? = null,
    @SerialName("profile") val profile: String? = null,
)
