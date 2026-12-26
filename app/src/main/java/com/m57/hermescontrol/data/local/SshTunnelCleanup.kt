package com.m57.hermescontrol.data.local

import android.content.SharedPreferences
import com.m57.hermescontrol.data.config.ServerStore
import com.m57.hermescontrol.data.config.markSshTunnelRemoved
import com.m57.hermescontrol.data.config.originKeyOf
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File

private const val TUNNEL_CONFIGS_KEY = "ssh_tunnel_configs"
private const val KNOWN_HOSTS_FILE = "ssh_known_hosts"

/**
 * One-time cleanup after the SSH tunnel was removed: mark the connections that used it, then erase the
 * stored SSH passwords, keys and host keys. The mark is persisted first, so a failed or interrupted
 * write leaves the settings in place for the next start.
 */
internal suspend fun removeSshTunnelData(
    encryptedPreferences: SharedPreferences,
    store: ServerStore,
    filesDir: File,
) {
    File(filesDir, KNOWN_HOSTS_FILE).delete()
    if (!encryptedPreferences.contains(TUNNEL_CONFIGS_KEY)) return
    // Unreadable settings: which connections used a tunnel is unknown, so none may dial on its own.
    val origins =
        runCatching {
            val stored = checkNotNull(encryptedPreferences.getString(TUNNEL_CONFIGS_KEY, null))
            Json
                .parseToJsonElement(stored)
                .jsonObject
                .filterValues { it.jsonObject["enabled"]?.jsonPrimitive?.booleanOrNull != false }
                .keys
                .mapNotNull(::originKeyOf)
                .toSet()
        }.getOrNull()
    if (store.updateAndPersist { it.markSshTunnelRemoved(origins) }) {
        encryptedPreferences.edit().remove(TUNNEL_CONFIGS_KEY).commit()
    }
}
