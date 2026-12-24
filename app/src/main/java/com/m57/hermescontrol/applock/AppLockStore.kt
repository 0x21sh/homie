package com.m57.hermescontrol.applock

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import java.io.File

internal data class AppLockSettings(
    val enabled: Boolean = false,
    val timeoutMs: Long = 30_000L,
    /** Global fingerprint-first unlock choice; null = never chosen (defaults on when available). */
    val fingerprint: Boolean? = null,
)

/**
 * Security policy only, never credentials. Separate from best-effort dashboard preferences:
 * read errors fail closed and a checked, synchronous commit precedes any UI acknowledgement (#1604).
 */
internal class AppLockStore(
    private val prefs: SharedPreferences,
    private val previouslyStored: Boolean = false,
) {
    constructor(context: Context) : this(
        context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE),
        File(context.applicationInfo.dataDir, "shared_prefs/$FILE_NAME.xml").exists() ||
            File(context.applicationInfo.dataDir, "shared_prefs/$FILE_NAME.xml.bak").exists(),
    )

    fun read(): AppLockSettings =
        try {
            AppLockSettings(
                // Android can turn malformed preference XML into an empty map without throwing.
                enabled =
                    if (previouslyStored &&
                        !prefs.contains(KEY_ENABLED)
                    ) {
                        true
                    } else {
                        prefs.getBoolean(KEY_ENABLED, false)
                    },
                timeoutMs = prefs.getLong(KEY_TIMEOUT, 30_000L).takeIf { it in AppLockPolicy.TIMEOUTS } ?: 30_000L,
                fingerprint = readFingerprint(),
            )
        } catch (_: Exception) {
            AppLockSettings(enabled = true)
        }

    // Only selects the prompt order; device credential stays the fallback, so a read error is not fail-closed.
    private fun readFingerprint(): Boolean? =
        runCatching { if (prefs.contains(KEY_FINGERPRINT)) prefs.getBoolean(KEY_FINGERPRINT, true) else null }
            .getOrNull()

    fun save(settings: AppLockSettings): Boolean {
        val previous = read()
        val committed = runCatching { commit(settings) }.getOrDefault(false)
        if (!committed) {
            // commit(false) still changes SharedPreferences' in-memory map. Restore it so stale
            // notification actions cannot observe a failed disable as a successful policy change.
            runCatching { commit(previous) }
        }
        return committed
    }

    private fun commit(settings: AppLockSettings): Boolean {
        val editor =
            prefs
                .edit()
                .putBoolean(KEY_ENABLED, settings.enabled)
                .putLong(KEY_TIMEOUT, settings.timeoutMs)
        settings.fingerprint?.let { editor.putBoolean(KEY_FINGERPRINT, it) }
        return editor.commit()
    }

    companion object {
        private const val FILE_NAME = "app_lock_policy"
        private const val KEY_ENABLED = "enabled"
        private const val KEY_TIMEOUT = "background_timeout_ms"
        private const val KEY_FINGERPRINT = "fingerprint_unlock"

        fun enabledChanges(context: Context): Flow<Boolean> =
            callbackFlow {
                val store = AppLockStore(context)
                val listener =
                    SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
                        if (key == KEY_ENABLED || key == null) trySend(store.read().enabled)
                    }
                store.prefs.registerOnSharedPreferenceChangeListener(listener)
                trySend(store.read().enabled)
                awaitClose { store.prefs.unregisterOnSharedPreferenceChangeListener(listener) }
            }

        /** Stale notification PendingIntents must not bypass an enabled lock, even after process death. */
        fun blocksNotificationReplies(context: Context): Boolean =
            try {
                AppLockStore(context).read().enabled
            } catch (_: Exception) {
                true
            }
    }
}
