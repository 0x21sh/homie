package com.m57.hermescontrol.data.session

import android.content.Context
import android.content.SharedPreferences
import androidx.annotation.VisibleForTesting
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKeys
import com.m57.hermescontrol.data.local.DataScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * One message pinned inside a chat (#170). Device-local because the gateway has no per-message pin
 * RPC; the encrypted store keeps the preview text private and scopes every entry to its
 * server/connection-profile/server-profile/session via [DataScope.persistentKey].
 */
@Serializable
data class PinnedMessage(
    val messageId: String,
    val restId: String? = null,
    val rowId: Long? = null,
    val preview: String,
    val role: String,
    val pinnedAt: Long,
    val unavailable: Boolean = false,
)

/** True when this stored pin names the same message as [messageId]/[restId]/[rowId]. */
internal fun PinnedMessage.sameTarget(
    messageId: String,
    restId: String?,
    rowId: Long?,
): Boolean =
    this.messageId == messageId ||
        (this.restId != null && (this.restId == messageId || this.restId == restId)) ||
        (this.rowId != null && this.rowId == rowId)

/**
 * Encrypted device-local storage for per-message pins. Keys include the full [DataScope] and
 * session id, so switching server, connection profile, server profile, or chat never shows another
 * scope's pins. Logout and deleting a connection remove their entries.
 */
object PinnedMessageStore {
    private const val PREFS_NAME = "pinned_messages"
    private const val MAX_PINS_PER_SESSION = 200

    private val json =
        Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }

    @Volatile
    private var prefs: SharedPreferences? = null

    private val _pins = MutableStateFlow<Map<String, List<PinnedMessage>>>(emptyMap())
    val pins: StateFlow<Map<String, List<PinnedMessage>>> = _pins.asStateFlow()

    fun sessionKey(
        scope: DataScope,
        sessionId: String,
    ): String = scope.persistentKey(localKey = "pins:${sessionId.length}:$sessionId")

    fun pins(
        scope: DataScope,
        sessionId: String,
    ): List<PinnedMessage> = _pins.value[sessionKey(scope, sessionId)].orEmpty()

    @Suppress("DEPRECATION")
    fun init(context: Context) {
        if (prefs != null) return
        synchronized(this) {
            if (prefs != null) return
            val loaded =
                EncryptedSharedPreferences.create(
                    PREFS_NAME,
                    MasterKeys.getOrCreate(MasterKeys.AES256_GCM_SPEC),
                    context.applicationContext,
                    EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                    EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
                )
            prefs = loaded
            _pins.value = load(loaded)
        }
    }

    /** Toggles the pin for one message; returns true when it is now pinned. */
    @Synchronized
    fun toggle(
        scope: DataScope,
        sessionId: String,
        pin: PinnedMessage,
    ): Boolean {
        val key = sessionKey(scope, sessionId)
        val current = _pins.value[key].orEmpty()
        val existing = current.any { it.sameTarget(pin.messageId, pin.restId, pin.rowId) }
        val next =
            if (existing) {
                current.filterNot { it.sameTarget(pin.messageId, pin.restId, pin.rowId) }
            } else {
                (listOf(pin) + current)
                    .sortedByDescending { it.pinnedAt }
                    .take(MAX_PINS_PER_SESSION)
            }
        write(key, next)
        return !existing
    }

    @Synchronized
    fun remove(
        scope: DataScope,
        sessionId: String,
        messageId: String,
        restId: String?,
        rowId: Long?,
    ) {
        val key = sessionKey(scope, sessionId)
        val current = _pins.value[key].orEmpty()
        val next = current.filterNot { it.sameTarget(messageId, restId, rowId) }
        if (next.size != current.size) write(key, next)
    }

    @Synchronized
    fun markUnavailable(
        scope: DataScope,
        sessionId: String,
        messageId: String,
        restId: String?,
        rowId: Long?,
    ) {
        val key = sessionKey(scope, sessionId)
        val current = _pins.value[key].orEmpty()
        val next =
            current.map { pin ->
                if (pin.sameTarget(messageId, restId, rowId) && !pin.unavailable) {
                    pin.copy(unavailable = true)
                } else {
                    pin
                }
            }
        if (next != current) write(key, next)
    }

    /** Forget every pin for one server connection (deleting a connection). */
    @Synchronized
    fun clearConnection(connectionProfileId: String) {
        val prefix = "c${connectionProfileId.length}:$connectionProfileId:"
        val removed = _pins.value.keys.filter { it.startsWith(prefix) }
        if (removed.isEmpty()) return
        _pins.value = _pins.value - removed.toSet()
        val editor = prefs?.edit() ?: return
        removed.forEach { editor.remove(it) }
        editor.apply()
    }

    /** Forget everything (logout). */
    @Synchronized
    fun clearAll() {
        _pins.value = emptyMap()
        prefs?.edit()?.clear()?.apply()
    }

    private fun write(
        key: String,
        pins: List<PinnedMessage>,
    ) {
        _pins.value =
            if (pins.isEmpty()) {
                _pins.value - key
            } else {
                _pins.value + (key to pins)
            }
        val editor = prefs?.edit() ?: return
        if (pins.isEmpty()) {
            editor.remove(key)
        } else {
            editor.putString(key, json.encodeToString(pins))
        }
        editor.apply()
    }

    private fun load(p: SharedPreferences): Map<String, List<PinnedMessage>> =
        p.all
            .mapNotNull { (key, value) ->
                val text = value as? String ?: return@mapNotNull null
                val pins =
                    runCatching { json.decodeFromString<List<PinnedMessage>>(text) }.getOrNull()
                        ?: return@mapNotNull null
                if (pins.isEmpty()) null else key to pins
            }.toMap()

    @VisibleForTesting
    internal fun resetForTesting(testPrefs: SharedPreferences? = null) {
        synchronized(this) {
            prefs = testPrefs
            _pins.value = testPrefs?.let(::load).orEmpty()
        }
    }
}
