package com.m57.hermescontrol.ui.sessions

import com.m57.hermescontrol.data.model.SessionTreeItem
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Fork (homie): day buckets of the flat session list, newest first, like a messenger's chat list. */
enum class SessionDayBucket {
    TODAY,
    YESTERDAY,
    THIS_WEEK,
    THIS_MONTH,
    OLDER,
    UNKNOWN,
}

private const val WEEK_DAYS = 7L
private const val MONTH_DAYS = 30L

fun sessionDayBucket(
    epochSeconds: Double?,
    today: LocalDate,
    zone: ZoneId,
): SessionDayBucket {
    if (epochSeconds == null || epochSeconds <= 0.0) return SessionDayBucket.UNKNOWN
    val day = Instant.ofEpochSecond(epochSeconds.toLong()).atZone(zone).toLocalDate()
    return when {
        !day.isBefore(today) -> SessionDayBucket.TODAY
        day == today.minusDays(1) -> SessionDayBucket.YESTERDAY
        day.isAfter(today.minusDays(WEEK_DAYS)) -> SessionDayBucket.THIS_WEEK
        day.isAfter(today.minusDays(MONTH_DAYS)) -> SessionDayBucket.THIS_MONTH
        else -> SessionDayBucket.OLDER
    }
}

/** One contiguous run of rows in the same bucket; [runIndex] keeps LazyColumn keys unique. */
data class SessionDaySection(
    val bucket: SessionDayBucket,
    val runIndex: Int,
    val items: List<SessionTreeItem>,
)

/**
 * Splits the already ordered list into day sections without reordering it. Fork rows
 * (depth > 0) always stay with their parent's section, so a branch is never cut off
 * from the conversation it belongs to.
 */
fun groupSessionsByDay(
    items: List<SessionTreeItem>,
    now: Instant,
    zone: ZoneId,
): List<SessionDaySection> {
    val today = now.atZone(zone).toLocalDate()
    val sections = mutableListOf<SessionDaySection>()
    var bucket: SessionDayBucket? = null
    var current = mutableListOf<SessionTreeItem>()
    items.forEach { item ->
        val itemBucket =
            if (item.depth > 0 && bucket != null) {
                bucket
            } else {
                sessionDayBucket(item.session.activityEpochSeconds(), today, zone)
            }
        if (itemBucket != bucket && current.isNotEmpty()) {
            sections += SessionDaySection(bucket!!, sections.size, current)
            current = mutableListOf()
        }
        bucket = itemBucket
        current += item
    }
    if (current.isNotEmpty()) sections += SessionDaySection(bucket!!, sections.size, current)
    return sections
}
