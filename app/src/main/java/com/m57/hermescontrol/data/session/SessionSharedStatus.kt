package com.m57.hermescontrol.data.session

import com.m57.hermescontrol.data.model.SessionInfo
import com.m57.hermescontrol.data.model.SessionLiveStatus
import java.util.Locale

/**
 * How recent `last_activity_at` must be, in seconds, for the shared activity description to mean a turn
 * is running right now. A live turn refreshes its description far more often than this; the backend keeps
 * `last_activity_at` after a turn ends, so an old timestamp must not read as work in progress.
 */
const val SHARED_ACTIVITY_FRESH_SECONDS = 180

/**
 * Sources of runs nobody chats in: scripts (`hermes -z`), delegated agents, scheduled jobs, kanban workers
 * and tool integrations. The one rule for the chat lists and the unread counts, so a count never points at
 * a row the lists leave out. Covers the backend's own `INTERNAL_LISTING_SOURCES` (kanban, tool, oneshot).
 */
private val INTERNAL_RUN_SOURCES = setOf("oneshot", "subagent", "cron", "kanban", "tool")

/** [INTERNAL_RUN_SOURCES] as the `exclude_sources` query of the session list. */
internal val INTERNAL_RUN_SOURCES_QUERY = INTERNAL_RUN_SOURCES.joinToString(",")

/** Fork (homie): such a run never counts as an unread chat, whatever its read state says. */
internal val SessionInfo.isInternalRun: Boolean
    get() = source?.trim()?.lowercase(Locale.ROOT) in INTERNAL_RUN_SOURCES

/**
 * Badge for [row] from the fields of the shared session database, which every surface writes (desktop,
 * Signal, other gateways); `session.active_list` only knows this gateway's own turns.
 *
 * WORKING: a non-blank activity description whose `last_activity_at` is fresh. DONE: the backend marks the
 * row unread (desktop paints from the same flag; a row with no read watermark is read). [localReadAt] is
 * this phone's optimistic read time: it hides a server unread flag older than that read, so a list that
 * was fetched before the PATCH landed cannot bring the badge back. A backend that sends none of these
 * fields yields null, as before.
 */
fun sharedStatusOf(
    row: SessionInfo,
    localReadAt: Double?,
    nowSeconds: Double,
): SessionLiveStatus? {
    val activityAt = row.last_activity_at
    if (!row.last_activity_description.isNullOrBlank() &&
        activityAt != null &&
        nowSeconds - activityAt < SHARED_ACTIVITY_FRESH_SECONDS
    ) {
        return SessionLiveStatus.WORKING
    }
    return if (isSessionUnread(row, localReadAt)) SessionLiveStatus.DONE else null
}

/**
 * Fork (homie): the backend reports a row with no `last_read_at` watermark as read, so a chat that no
 * client ever marked read (a new chat, a CLI turn, another surface) can never turn unread. Such
 * a row counts as unread here when its activity postdates [untrackedSince] (when this phone started
 * tracking read state, so the untracked history stays quiet) and this phone has not read it since.
 * Only for backends that send read state at all (`unread == false`).
 */
internal fun isUntrackedSessionUnread(
    row: SessionInfo,
    localReadAt: Double?,
    untrackedSince: Double?,
): Boolean {
    if (row.isInternalRun) return false
    if (untrackedSince == null || row.unread != false || row.last_read_at != null) return false
    val lastActive = row.last_active?.takeIf { it > 0.0 } ?: row.started_at ?: return false
    return lastActive > untrackedSince && (localReadAt == null || lastActive > localReadAt)
}

/** Read state is independent of work state, and an older listing must not undo a local read. */
internal fun isSessionUnread(
    row: SessionInfo,
    localReadAt: Double?,
): Boolean {
    if (row.unread != true || row.isInternalRun) return false
    val lastActive = row.last_active?.takeIf { it > 0.0 } ?: row.started_at
    return localReadAt == null || (lastActive != null && lastActive > localReadAt)
}
