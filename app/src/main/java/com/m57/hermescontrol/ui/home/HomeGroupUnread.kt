package com.m57.hermescontrol.ui.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.m57.hermescontrol.data.local.AuthManager
import com.m57.hermescontrol.data.local.DataScope
import com.m57.hermescontrol.data.model.GroupChatSyncLogEntry
import com.m57.hermescontrol.data.session.GroupReadMarker
import com.m57.hermescontrol.data.session.groupReadKey
import com.m57.hermescontrol.data.ws.ConnectionStatus
import com.m57.hermescontrol.data.ws.HermesHostedRoomsSource
import com.m57.hermescontrol.data.ws.HermesWsClient
import com.m57.hermescontrol.data.ws.HostedEvent
import com.m57.hermescontrol.data.ws.HostedLogPage
import com.m57.hermescontrol.data.ws.HostedRoomsSource
import com.m57.hermescontrol.ui.bots.connectionOwner
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

private const val GROUP_UNREAD_RETRY_MS = 5_000L
internal const val GROUP_LOG_PAGE = 100

/** Unread bot messages of one group, and the position that marks all of them read. */
internal data class HomeGroupUnread(
    val count: Int = 0,
    val upTo: Long = 0L,
)

/** Progress through a room log: read up to [readThrough], counted up to [cursor]. */
internal data class RoomUnreadScan(
    val readThrough: Long = 0L,
    val cursor: Long = 0L,
    val count: Int = 0,
) {
    /**
     * Counts what a bot wrote. The room log holds each message once, however many members received it, and
     * keeps tool runs and other bookkeeping under other kinds. Writing into the group means having read it.
     */
    fun plus(
        event: HostedEvent,
        trackedSince: Double?,
    ): RoomUnreadScan {
        val isNew = trackedSince == null || (event.createdAt ?: 0.0) > trackedSince
        val unread =
            when (event.kind) {
                "message.member" -> if (isNew) count + 1 else count
                "message.user" -> 0
                else -> count
            }
        return RoomUnreadScan(if (unread == 0) event.seq else readThrough, event.seq, unread)
    }
}

/**
 * Continues [previous] to the end of the room log. [readUpTo] is this phone's read position; without one,
 * messages up to [trackedSince] stay quiet. [onProgress] gets every finished page, so a cancelled scan
 * does not start over.
 */
internal suspend fun scanRoomUnread(
    previous: RoomUnreadScan?,
    readUpTo: Long?,
    latestSeq: Long?,
    trackedSince: Double,
    onProgress: (RoomUnreadScan) -> Unit = {},
    readLog: suspend (sinceSeq: Long) -> HostedLogPage,
): RoomUnreadScan {
    val read = readUpTo ?: 0L
    val quietUntil = trackedSince.takeIf { readUpTo == null }
    var scan = previous?.takeIf { read <= it.readThrough } ?: RoomUnreadScan(read, read)
    while (latestSeq == null || scan.cursor < latestSeq) {
        val page = readLog(scan.cursor)
        val next = page.events.fold(scan) { current, event -> current.plus(event, quietUntil) }
        val advanced = next.cursor > scan.cursor
        scan = next
        onProgress(scan)
        if (!page.hasMore || !advanced) break
    }
    return scan
}

/** The same rule for a profile group, whose synced log (its last 32 messages) comes with the roster. */
internal fun profileGroupUnread(
    log: List<GroupChatSyncLogEntry>,
    readUpTo: Long?,
    trackedSince: Double,
): HomeGroupUnread {
    val since = readUpTo ?: (trackedSince * 1_000).toLong()
    val unread =
        log
            .takeLastWhile { it.from?.kind == "member" }
            .filter { (it.at ?: 0L) > since && !it.text.isNullOrBlank() }
            .distinctBy { it.id ?: it }
    return HomeGroupUnread(unread.size, log.maxOfOrNull { it.at ?: 0L } ?: 0L)
}

/**
 * Unread messages per [HomeGroup.key]. Rooms are read with `groups.log`, and only when their latest
 * sequence is past what was read or counted. A failed read keeps the last count and is tried again.
 */
@Composable
internal fun rememberHomeGroupUnread(
    rosterOwner: DataScope?,
    groups: List<HomeGroup>,
    pageLimit: Int,
    source: HostedRoomsSource = remember { HermesHostedRoomsSource() },
): Map<String, HomeGroupUnread> {
    val dataScope by AuthManager.dataScopeFlow.collectAsStateWithLifecycle()
    val connection by HermesWsClient.connectionStatus.collectAsStateWithLifecycle()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val appContext = LocalContext.current.applicationContext
    val marker = remember(appContext) { GroupReadMarker.shared(appContext) }
    val owner = dataScope?.connectionOwner()
    val scans = remember(owner) { mutableMapOf<String, RoomUnreadScan>() }
    var unread by remember(owner) { mutableStateOf(emptyMap<String, HomeGroupUnread>()) }

    LaunchedEffect(dataScope, connection, rosterOwner, groups, lifecycle) {
        val scope = dataScope ?: return@LaunchedEffect
        if (rosterOwner != owner) return@LaunchedEffect

        fun current() = AuthManager.currentDataScope() == scope

        suspend fun refresh(reads: Map<String, Long>): Boolean {
            var complete = true
            val result = mutableMapOf<String, HomeGroupUnread>()
            for (group in groups) {
                val key = scope.groupReadKey(group.readKey)
                val roomId = group.roomId
                if (roomId == null) {
                    result[group.key] = profileGroupUnread(group.log, reads[key], marker.trackedSince)
                    continue
                }
                val scan =
                    try {
                        scanRoomUnread(
                            previous = scans[roomId],
                            readUpTo = reads[key],
                            latestSeq = group.latestSeq,
                            trackedSince = marker.trackedSince,
                            onProgress = { if (current()) scans[roomId] = it },
                        ) { since ->
                            source.log(
                                profile = group.profile?.takeIf { it.isNotBlank() } ?: scope.activeProfileId,
                                roomId = roomId,
                                sinceSeq = since,
                                limit = pageLimit.coerceIn(1, GROUP_LOG_PAGE),
                            )
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        complete = false
                        unread[group.key]?.let { result[group.key] = it }
                        continue
                    }
                if (!current()) return true
                // The next start of the app reads on from here instead of from the first message.
                marker.markRead(key, scan.readThrough)
                result[group.key] = HomeGroupUnread(scan.count, maxOf(scan.cursor, group.latestSeq ?: 0L))
            }
            if (current()) unread = result
            return complete
        }

        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            marker.localReads.collectLatest { reads ->
                while (!refresh(reads) && connection == ConnectionStatus.CONNECTED) delay(GROUP_UNREAD_RETRY_MS)
            }
        }
    }
    return unread
}
