package com.m57.hermescontrol.ui.sessions

import com.m57.hermescontrol.data.model.SessionInfo
import com.m57.hermescontrol.data.model.SessionTreeItem
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class SessionDayGroupsTest {
    private val zone = ZoneId.of("Europe/Berlin")
    private val now = Instant.parse("2026-12-23T20:00:00Z")

    private fun at(iso: String) = Instant.parse(iso).epochSecond.toDouble()

    private fun row(
        id: String,
        iso: String?,
        depth: Int = 0,
    ) = SessionTreeItem(
        session = SessionInfo(id, last_active = iso?.let(::at)),
        depth = depth,
        branchStem = null,
        displayTitle = id,
    )

    @Test
    fun bucketsUseLocalCalendarDaysNotElapsedHours() {
        val today = LocalDate.of(2026, 12, 23)
        // 23:30 UTC on the 22nd is already the 23rd in Berlin.
        assertEquals(SessionDayBucket.TODAY, sessionDayBucket(at("2026-12-22T23:30:00Z"), today, zone))
        assertEquals(SessionDayBucket.YESTERDAY, sessionDayBucket(at("2026-12-22T10:00:00Z"), today, zone))
        assertEquals(SessionDayBucket.THIS_WEEK, sessionDayBucket(at("2026-12-17T10:00:00Z"), today, zone))
        assertEquals(SessionDayBucket.THIS_MONTH, sessionDayBucket(at("2026-12-16T10:00:00Z"), today, zone))
        assertEquals(SessionDayBucket.OLDER, sessionDayBucket(at("2026-10-01T10:00:00Z"), today, zone))
        assertEquals(SessionDayBucket.UNKNOWN, sessionDayBucket(null, today, zone))
    }

    @Test
    fun forkRowsStayInTheirParentsSectionAndOrderIsKept() {
        val sections =
            groupSessionsByDay(
                listOf(
                    row("a", "2026-12-23T09:00:00Z"),
                    row("old", "2026-10-01T10:00:00Z"),
                    // Fork of "old" that was active today must not open a second "today" header.
                    row("fork", "2026-12-23T19:00:00Z", depth = 1),
                    row("b", "2026-12-22T10:00:00Z"),
                ),
                now,
                zone,
            )
        assertEquals(
            listOf(SessionDayBucket.TODAY, SessionDayBucket.OLDER, SessionDayBucket.YESTERDAY),
            sections.map { it.bucket },
        )
        assertEquals(listOf("old", "fork"), sections[1].items.map { it.session.id })
        assertEquals(listOf(0, 1, 2), sections.map { it.runIndex })
    }

    @Test
    fun outOfOrderRowsGetDistinctRunsInsteadOfBeingMerged() {
        val sections =
            groupSessionsByDay(
                listOf(row("a", "2026-12-23T09:00:00Z"), row("b", null), row("c", "2026-12-23T08:00:00Z")),
                now,
                zone,
            )
        assertEquals(3, sections.size)
        assertEquals(3, sections.map { it.runIndex }.toSet().size)
    }
}
