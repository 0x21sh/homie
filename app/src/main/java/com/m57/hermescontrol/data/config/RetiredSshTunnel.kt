package com.m57.hermescontrol.data.config

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

// Fork (homie): the built-in SSH tunnel is gone. Connections that used it keep their address, but it
// only worked through the tunnel, so nothing dials it until the user enters a direct address.

private fun HttpUrl.originKey(): String = "$scheme://$host:$port"

/** `scheme://host:port` of an http(s) URL, or null. */
fun originKeyOf(url: String?): String? = url?.trim()?.toHttpUrlOrNull()?.originKey()

/** Marks the connections whose address is in [origins]; null marks all of them. */
fun ServerStoreState.markSshTunnelRemoved(origins: Set<String>?): ServerStoreState =
    copy(
        connectionProfiles =
            connectionProfiles.map { profile ->
                val hit = origins == null || originKeyOf(profile.resolveBaseUrl(baseUrl)) in origins
                if (hit) profile.copy(sshTunnelRemoved = true) else profile
            },
    )

val ServerStoreState.selectedSshTunnelRemoved: Boolean
    get() = connectionProfiles.firstOrNull { it.id == selectedProfileId }?.sshTunnelRemoved == true

/** True when [url] is the former tunnel address of the selected connection. */
fun ServerStoreState.isRetiredTunnelUrl(url: String): Boolean =
    selectedSshTunnelRemoved && originKeyOf(url) == originKeyOf(resolvedBaseUrl)
