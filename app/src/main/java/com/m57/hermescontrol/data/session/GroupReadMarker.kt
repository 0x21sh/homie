package com.m57.hermescontrol.data.session

import android.content.Context
import com.m57.hermescontrol.data.local.DataScope
import com.m57.hermescontrol.ui.bots.connectionOwner
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Fork (homie): how far each group chat was read on this phone, the group counterpart of
 * [SessionReadMarker.localReads]. The gateway keeps no read state for groups, so it is stored here.
 *
 * A position is the log sequence of a hosted room, or the epoch milliseconds of the last message of a
 * profile group. It only ever moves forward.
 */
class GroupReadMarker(
    initial: Map<String, Long>,
    /** Epoch seconds; in a group without a position, messages up to here count as read. */
    val trackedSince: Double,
    private val persist: (String, Long) -> Unit,
) {
    private val _localReads = MutableStateFlow(initial)

    /** [groupReadKey] to read position. */
    val localReads: StateFlow<Map<String, Long>> = _localReads.asStateFlow()

    fun markRead(
        key: String,
        position: Long,
    ) {
        if (position <= (_localReads.value[key] ?: 0L)) return
        _localReads.update { it + (key to maxOf(position, it[key] ?: 0L)) }
        persist(key, _localReads.value.getValue(key))
    }

    companion object {
        private const val PREFS = "homie_group_reads"
        private const val KEY_SINCE = "since_epoch_millis"

        @Volatile private var instance: GroupReadMarker? = null

        fun shared(context: Context): GroupReadMarker =
            instance ?: synchronized(this) {
                instance ?: load(context.applicationContext).also { instance = it }
            }

        private fun load(context: Context): GroupReadMarker {
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            var since = prefs.getLong(KEY_SINCE, 0L)
            if (since <= 0L) {
                since = System.currentTimeMillis()
                prefs.edit().putLong(KEY_SINCE, since).apply()
            }
            val reads =
                prefs.all
                    .filterKeys { it != KEY_SINCE }
                    .mapNotNull { (key, value) -> (value as? Long)?.let { key to it } }
                    .toMap()
            return GroupReadMarker(reads, since / 1_000.0) { key, position ->
                prefs.edit().putLong(key, position).apply()
            }
        }
    }
}

/** Same key from every bot of a connection, because its groups are shared. */
internal fun DataScope.groupReadKey(groupKey: String): String = connectionOwner().persistentKey(groupKey)

/** A room is addressed by id, because names can repeat. */
internal fun hostedRoomGroupKey(roomId: String): String = "room_$roomId"

/** Profile groups are matched by name without regard to case. */
internal fun profileGroupReadKey(name: String): String = "group_${name.trim().lowercase()}"
