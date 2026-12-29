package com.m57.hermescontrol.ui.activity

import com.m57.hermescontrol.data.model.ActiveSessionItem
import com.m57.hermescontrol.data.model.ActiveSessionsResponse
import com.m57.hermescontrol.data.model.SessionInfo
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

/** Fork (homie): filter chips of the activity screen. */
internal enum class ActivityFilter {
    ALL,
    RUNNING,
    WAITING,
    DONE,
}

internal data class ActivityProfile(
    val name: String,
    val title: String,
)

/** A session blocked on the user; [requestId] is null when it waits without an approval card. */
internal data class ActivityApproval(
    val profileName: String,
    val profileTitle: String,
    val sessionId: String,
    val runtimeSessionId: String,
    val requestId: String?,
    val title: String?,
    val detail: String?,
    val since: Double?,
)

/** A live turn (`session.active_list` status `working`). */
internal data class ActivityRun(
    val profileName: String,
    val profileTitle: String,
    val sessionId: String,
    val title: String?,
    val description: String?,
    val since: Double?,
)

/** A run that finished today (shared session row with `last_active` in today's local day). */
internal data class ActivityDone(
    val profileName: String,
    val profileTitle: String,
    val sessionId: String,
    val title: String?,
    val description: String?,
    val completedAt: Double,
    val source: String?,
)

internal data class ActivityFeed(
    val approvals: List<ActivityApproval> = emptyList(),
    val runs: List<ActivityRun> = emptyList(),
    val done: List<ActivityDone> = emptyList(),
    val loaded: Boolean = false,
    val failed: Boolean = false,
) {
    val isEmpty: Boolean get() = approvals.isEmpty() && runs.isEmpty() && done.isEmpty()
}

internal data class ActivityDoneGroup(
    val profileName: String,
    val profileTitle: String,
    val items: List<ActivityDone>,
)

/** Pending approval rows of one waiting session, as returned by `approval.pending`. */
internal data class PendingApprovalRow(
    val requestId: String?,
    val title: String?,
    val command: String?,
)

private const val SECONDS_PER_DAY = 86_400.0

/**
 * Builds the whole activity feed from the server's building blocks: `session.active_list` carries live
 * runs and waiting sessions, `approval.pending` the open approvals of a waiting session, and the shared
 * session list the runs that finished today. Returns `failed` when no profile could be read at all.
 */
internal suspend fun loadActivityFeed(
    profiles: List<ActivityProfile>,
    nowSeconds: Double,
    dayStart: Double,
    activeSessions: suspend (String) -> ActiveSessionsResponse?,
    pendingApprovals: suspend (profile: String, runtimeId: String) -> List<PendingApprovalRow>?,
    recentSessions: suspend (String) -> List<SessionInfo>?,
): ActivityFeed =
    coroutineScope {
        if (profiles.isEmpty()) return@coroutineScope ActivityFeed(loaded = true)
        val requests = Semaphore(3)
        val dayEnd = dayStart + SECONDS_PER_DAY
        val parts =
            profiles
                .map { profile ->
                    async {
                        requests.withPermit {
                            loadActivityProfile(
                                profile = profile,
                                nowSeconds = nowSeconds,
                                dayStart = dayStart,
                                dayEnd = dayEnd,
                                activeSessions = activeSessions,
                                pendingApprovals = pendingApprovals,
                                recentSessions = recentSessions,
                            )
                        }
                    }
                }.awaitAll()
        ActivityFeed(
            approvals =
                parts
                    .flatMap { it.approvals }
                    .distinctBy { Triple(it.profileName, it.sessionId, it.requestId) }
                    .sortedByDescending { it.since ?: 0.0 },
            runs =
                parts
                    .flatMap { it.runs }
                    .sortedWith(
                        compareBy<ActivityRun> { it.profileTitle.lowercase(Locale.ROOT) }
                            .thenByDescending { it.since ?: 0.0 },
                    ),
            done = parts.flatMap { it.done }.sortedByDescending { it.completedAt },
            loaded = true,
            failed = parts.none { it.ok },
        )
    }

private data class ActivityFeedPart(
    val approvals: List<ActivityApproval>,
    val runs: List<ActivityRun>,
    val done: List<ActivityDone>,
    val ok: Boolean,
)

private suspend fun loadActivityProfile(
    profile: ActivityProfile,
    nowSeconds: Double,
    dayStart: Double,
    dayEnd: Double,
    activeSessions: suspend (String) -> ActiveSessionsResponse?,
    pendingApprovals: suspend (profile: String, runtimeId: String) -> List<PendingApprovalRow>?,
    recentSessions: suspend (String) -> List<SessionInfo>?,
): ActivityFeedPart {
    val active = activeSessions(profile.name)
    val recent = recentSessions(profile.name)
    val sharedById = recent.orEmpty().associateBy { it.id }
    val approvals = mutableListOf<ActivityApproval>()
    val runs = mutableListOf<ActivityRun>()
    val activeIds = mutableSetOf<String>()
    for (item in active?.sessions.orEmpty()) {
        val storedId = item.sessionKeyOrNull() ?: continue
        val runtimeId = item.runtimeIdOrNull() ?: continue
        activeIds += storedId
        val shared = sharedById[storedId]
        val title = sessionTitle(shared) ?: item.titleOrNull()
        when (item.status?.trim()?.lowercase(Locale.ROOT)) {
            "working" -> {
                runs +=
                    ActivityRun(
                        profileName = profile.name,
                        profileTitle = profile.title,
                        sessionId = storedId,
                        title = title,
                        description = shared?.last_activity_description?.trim()?.takeIf(String::isNotEmpty),
                        since = item.lastActive ?: shared?.last_active ?: shared?.started_at,
                    )
            }

            "waiting" -> {
                val rows = pendingApprovals(profile.name, runtimeId)
                val since = item.lastActive ?: shared?.last_active
                if (rows.isNullOrEmpty()) {
                    approvals +=
                        ActivityApproval(
                            profileName = profile.name,
                            profileTitle = profile.title,
                            sessionId = storedId,
                            runtimeSessionId = runtimeId,
                            requestId = null,
                            title = title,
                            detail = null,
                            since = since,
                        )
                } else {
                    rows.forEach { row ->
                        val rowTitle = row.title ?: title ?: row.command
                        val rowDetail =
                            when {
                                title != null && title != rowTitle -> title
                                row.command != null && row.command != rowTitle -> row.command
                                else -> null
                            }
                        approvals +=
                            ActivityApproval(
                                profileName = profile.name,
                                profileTitle = profile.title,
                                sessionId = storedId,
                                runtimeSessionId = runtimeId,
                                requestId = row.requestId,
                                title = rowTitle,
                                detail = rowDetail,
                                since = since,
                            )
                    }
                }
            }
        }
    }
    val done =
        recent
            .orEmpty()
            .filter { row -> row.id !in activeIds && isCompletedToday(row, dayStart, dayEnd, nowSeconds) }
            .map { row ->
                ActivityDone(
                    profileName = profile.name,
                    profileTitle = profile.title,
                    sessionId = row.id,
                    title = sessionTitle(row),
                    description = row.last_activity_description?.trim()?.takeIf(String::isNotEmpty),
                    completedAt = completionTime(row) ?: 0.0,
                    source = row.source,
                )
            }
    return ActivityFeedPart(
        approvals = approvals,
        runs = runs,
        done = done,
        ok = active != null || recent != null,
    )
}

internal fun parsePendingApprovalRows(result: JsonElement?): List<PendingApprovalRow>? {
    val obj = result as? JsonObject ?: return null
    val approvals = obj["approvals"] as? JsonArray ?: return null
    return approvals.mapNotNull { element ->
        val row = element as? JsonObject ?: return@mapNotNull null
        val requestId = row.stringField("request_id") ?: row.stringField("prompt_id")
        if (requestId == null && row.stringField("description") == null && row.stringField("command") == null) {
            return@mapNotNull null
        }
        PendingApprovalRow(
            requestId = requestId,
            title = row.stringField("description") ?: row.stringField("label"),
            command = row.stringField("command") ?: row.stringField("label"),
        )
    }
}

private fun JsonObject.stringField(key: String): String? =
    (this[key] as? JsonPrimitive)
        ?.takeIf { it.isString }
        ?.content
        ?.trim()
        ?.takeIf(String::isNotEmpty)

private fun ActiveSessionItem.sessionKeyOrNull(): String? = sessionKey?.trim()?.takeIf(String::isNotEmpty)

private fun ActiveSessionItem.runtimeIdOrNull(): String? = id?.trim()?.takeIf(String::isNotEmpty)

private fun ActiveSessionItem.titleOrNull(): String? = title?.trim()?.takeIf(String::isNotEmpty)

private fun sessionTitle(row: SessionInfo?): String? =
    row
        ?.title
        ?.trim()
        ?.takeIf(String::isNotEmpty)
        ?: row
            ?.display_name
            ?.trim()
            ?.takeIf(String::isNotEmpty)
        ?: row
            ?.preview
            ?.lineSequence()
            ?.firstOrNull()
            ?.trim()
            ?.takeIf(String::isNotEmpty)

private fun completionTime(row: SessionInfo): Double? =
    row.last_active?.takeIf { it > 0.0 }
        ?: row.ended_at?.takeIf { it > 0.0 }
        ?: row.last_activity_at?.takeIf { it > 0.0 }

internal fun isCompletedToday(
    row: SessionInfo,
    dayStart: Double,
    dayEnd: Double,
    nowSeconds: Double,
): Boolean {
    if (row.archived == true) return false
    val time = completionTime(row) ?: return false
    return time >= dayStart && time < minOf(dayEnd, nowSeconds + 60.0)
}

/** Groups the completed runs by bot, newest group first and newest run first inside each group. */
internal fun groupActivityDone(done: List<ActivityDone>): List<ActivityDoneGroup> =
    done
        .sortedByDescending { it.completedAt }
        .groupBy { it.profileName }
        .map { (name, items) -> ActivityDoneGroup(name, items.first().profileTitle, items) }

/** `m:ss` (or `h:mm:ss`) elapsed since [since], the running-time format of the mockup. */
internal fun formatActivityElapsed(
    since: Double?,
    nowSeconds: Double,
): String? {
    if (since == null || since <= 0.0) return null
    val total = (nowSeconds - since).coerceAtLeast(0.0).toLong()
    val hours = total / 3600
    val minutes = (total % 3600) / 60
    val seconds = total % 60
    return if (hours > 0) {
        String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.ROOT, "%d:%02d", minutes, seconds)
    }
}

/** Compact age for the approval subtitle: `3 min`, `2 h`, `4 d`. */
internal fun formatActivityAge(
    since: Double?,
    nowSeconds: Double,
): String? {
    if (since == null || since <= 0.0) return null
    val total = (nowSeconds - since).coerceAtLeast(0.0).toLong()
    return when {
        total < 60 -> "${total}s"
        total < 3600 -> "${total / 60} min"
        total < 86_400 -> "${total / 3600} h"
        else -> "${total / 86_400} d"
    }
}

internal fun formatActivityClock(
    epochSeconds: Double,
    zone: ZoneId = ZoneId.systemDefault(),
): String {
    val time = Instant.ofEpochSecond(epochSeconds.toLong()).atZone(zone).toLocalTime()
    return String.format(Locale.ROOT, "%02d:%02d", time.hour, time.minute)
}
