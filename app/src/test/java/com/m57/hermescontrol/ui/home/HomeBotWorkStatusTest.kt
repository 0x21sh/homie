package com.m57.hermescontrol.ui.home

import com.m57.hermescontrol.data.model.CanonicalSessionInfo
import com.m57.hermescontrol.data.model.LiveSessionSnapshot
import com.m57.hermescontrol.data.model.ProfileInfo
import com.m57.hermescontrol.data.model.ProfileSessionSummary
import com.m57.hermescontrol.data.model.SessionInfo
import com.m57.hermescontrol.data.model.SessionLiveStatus
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeBotWorkStatusTest {
    @Test
    fun marksMultipleWorkingProfilesIndependently() =
        runTest {
            val working =
                fetchWorkingHomeBots(listOf("alfred", "cody", "licht", "offline")) { profile ->
                    profile == "alfred" || profile == "licht"
                }

            assertEquals(setOf("alfred", "licht"), working)
        }

    @Test
    fun processWideSnapshotMarksOnlyBotsWithMatchingStoredSessionIds() {
        val profiles =
            listOf(
                ProfileInfo("alfred", canonical_session = CanonicalSessionInfo("root", resolved_id = "tip")),
                ProfileInfo("cody", last_session = ProfileSessionSummary("waiting-chat")),
                ProfileInfo("licht", last_session = ProfileSessionSummary("idle-chat")),
            )
        val snapshot =
            snapshot(
                "tip" to SessionLiveStatus.WORKING,
                "waiting-chat" to SessionLiveStatus.WAITING,
                "unknown-chat" to SessionLiveStatus.WORKING,
            )

        assertEquals(setOf("alfred"), workingHomeBotsFromUnscopedSnapshot(profiles, snapshot))
        assertEquals(emptySet<String>(), workingHomeBotsFromUnscopedSnapshot(profiles, LiveSessionSnapshot()))
    }

    @Test
    fun scopedSnapshotOnlyCountsWorkOwnedByTheProfile() {
        val foreign = snapshot("alfred-chat" to SessionLiveStatus.WORKING)
        val mine = listOf(SessionInfo("main-chat"))
        assertFalse(profileOwnsWorkingSession(null, mine, foreign))
        assertTrue(profileOwnsWorkingSession(null, mine, snapshot("main-chat" to SessionLiveStatus.WORKING)))
        assertFalse(profileOwnsWorkingSession(null, mine, snapshot("main-chat" to SessionLiveStatus.WAITING)))
    }

    @Test
    fun freshSharedActivitySurfacesWhenMissingFromTheLocalSocket() {
        val session = SessionInfo("other-surface", last_activity_at = 990.0, last_activity_description = "Working")
        val unrelatedSnapshot = snapshot("foreground" to SessionLiveStatus.WAITING)
        assertTrue(hasSharedBotWork(listOf(session), unrelatedSnapshot, nowSeconds = 1_000.0))
        assertFalse(hasSharedBotWork(listOf(session), unrelatedSnapshot, nowSeconds = 1_180.0))
        assertFalse(
            hasSharedBotWork(listOf(session.copy(last_activity_description = null)), null, nowSeconds = 1_000.0),
        )
        assertFalse(
            hasSharedBotWork(
                listOf(session),
                snapshot("other-surface" to SessionLiveStatus.WAITING),
                nowSeconds = 1_000.0,
            ),
        )
    }

    @Test
    fun marksUnreadFinishedSessionsRespectingLocalReads() {
        val unread = SessionInfo("chat-1", last_active = 200.0, unread = true)
        val read = SessionInfo("chat-2", last_active = 200.0, unread = false)
        val working =
            SessionInfo(
                "chat-3",
                last_active = 200.0,
                last_activity_at = 990.0,
                last_activity_description = "Working",
                unread = true,
            )

        assertTrue(hasSharedUnread(listOf(unread), emptyMap(), nowSeconds = 1_000.0))
        assertFalse(hasSharedUnread(listOf(read), emptyMap(), nowSeconds = 1_000.0))
        assertFalse(hasSharedUnread(listOf(unread), mapOf("chat-1" to 200.0), nowSeconds = 1_000.0))
        assertTrue(hasSharedUnread(listOf(unread), mapOf("chat-1" to 199.0), nowSeconds = 1_000.0))
        assertFalse(hasSharedUnread(listOf(working), emptyMap(), nowSeconds = 1_000.0))
    }

    @Test
    fun unreadDotIgnoresSessionsThatNeverShowInTheChatList() {
        fun row(
            id: String,
            hidden: Boolean? = null,
            archived: Boolean? = null,
            source: String? = null,
        ) = SessionInfo(id, last_active = 200.0, unread = true, hidden = hidden, archived = archived, source = source)

        assertFalse(hasSharedUnread(listOf(row("a", hidden = true)), emptyMap(), nowSeconds = 1_000.0))
        assertFalse(hasSharedUnread(listOf(row("b", archived = true)), emptyMap(), nowSeconds = 1_000.0))
        assertFalse(hasSharedUnread(listOf(row("c", source = "cron")), emptyMap(), nowSeconds = 1_000.0))
        assertTrue(hasSharedUnread(listOf(row("c", source = "cron"), row("d")), emptyMap(), nowSeconds = 1_000.0))
        assertFalse(hasSharedUnread(listOf(row("o", source = "oneshot")), emptyMap(), nowSeconds = 1_000.0))
        assertFalse(hasSharedUnread(listOf(row("s", source = "Subagent")), emptyMap(), nowSeconds = 1_000.0))
        val rows = listOf(row("a", hidden = true), row("c", source = "cron"), row("d"), row("e"), row("f"))
        assertEquals(2, countSharedUnread(rows, mapOf("f" to 200.0), nowSeconds = 1_000.0))
    }

    @Test
    fun `internal runs filling the newest page do not hide an older unread chat`() =
        runTest {
            val runs = (1..20).map { SessionInfo("run-$it", last_active = 300.0, unread = false, source = "oneshot") }
            val chat = SessionInfo("chat", last_active = 200.0, unread = true, source = "local")

            assertEquals(listOf(chat), withoutInternalRuns(runs, limit = 20) { listOf(chat) })
            assertEquals(emptyList<SessionInfo>(), withoutInternalRuns(runs, limit = 20) { null })
            // No second request when the page already holds every session, or only chats.
            assertEquals(listOf(chat), withoutInternalRuns(runs.take(5) + chat, limit = 20) { error("reloaded") })
            assertEquals(listOf(chat), withoutInternalRuns(listOf(chat), limit = 1) { error("reloaded") })
        }

    @Test
    fun fetchHomeBotStatusesSeparatesWorkingAndUnread() =
        runTest {
            val result =
                fetchHomeBotStatuses(listOf("alfred", "cody", "licht", "idle")) { profile ->
                    when (profile) {
                        "alfred" -> HomeBotProbe(working = true)
                        "cody" -> HomeBotProbe(unread = 1)
                        "licht" -> HomeBotProbe(working = true, unread = 3, waiting = 2)
                        else -> HomeBotProbe()
                    }
                }

            assertEquals(setOf("alfred", "licht"), result.working)
            assertEquals(setOf("cody", "licht"), result.unread)
            assertEquals(mapOf("cody" to 1, "licht" to 3), result.unreadChats)
            assertEquals(mapOf("licht" to 2), result.waitingChats)
        }

    @Test
    fun countWaitingSessionsCountsOnlyBlockedChatsFromTheSnapshot() {
        val chats = listOf(SessionInfo("blocked"), SessionInfo("approval"), SessionInfo("busy"), SessionInfo("idle"))
        val snap =
            snapshot(
                "blocked" to SessionLiveStatus.WAITING,
                "approval" to SessionLiveStatus.WAITING_APPROVAL,
                "busy" to SessionLiveStatus.WORKING,
            )

        assertEquals(2, countWaitingSessions(chats, snap))
        // A blocked session outside this profile's chat page must not count, and no snapshot means no count.
        assertEquals(0, countWaitingSessions(listOf(SessionInfo("elsewhere")), snap))
        assertEquals(0, countWaitingSessions(chats, null))
    }

    /**
     * Verification scenarios A–D: the main profile socket receives the process-wide
     * live snapshot of every profile; only the profiles owning a WORKING session may light up.
     */
    @Test
    fun indicatorScenariosOnlyLightWorkingProfiles() {
        val sessionsByProfile =
            mapOf(
                "default" to listOf(SessionInfo("main-chat")),
                "alfred" to listOf(SessionInfo("alfred-chat")),
                "cody" to listOf(SessionInfo("cody-chat")),
                "licht" to listOf(SessionInfo("licht-chat")),
            )

        fun lit(snap: LiveSessionSnapshot) =
            sessionsByProfile.filter { (p, s) -> profileOwnsWorkingSession(ProfileInfo(p), s, snap) }.keys

        val allIdle =
            snapshot(
                "main-chat" to SessionLiveStatus.WAITING,
                "alfred-chat" to SessionLiveStatus.WAITING,
                "cody-chat" to SessionLiveStatus.WAITING,
                "licht-chat" to SessionLiveStatus.WAITING,
            )
        // A: nobody works
        assertEquals(emptySet<String>(), lit(allIdle))
        assertEquals(emptySet<String>(), lit(LiveSessionSnapshot()))
        // B: only alfred works -> main profile stays calm
        val onlyAlfred = LiveSessionSnapshot(allIdle.statusByStoredId + ("alfred-chat" to SessionLiveStatus.WORKING))
        assertEquals(setOf("alfred"), lit(onlyAlfred))
        // C: several profiles work at once
        val several =
            LiveSessionSnapshot(
                onlyAlfred.statusByStoredId + ("licht-chat" to SessionLiveStatus.WORKING),
            )
        assertEquals(setOf("alfred", "licht"), lit(several))
        // D: alfred finishes -> only licht remains
        val alfredDone = LiveSessionSnapshot(several.statusByStoredId + ("alfred-chat" to SessionLiveStatus.WAITING))
        assertEquals(setOf("licht"), lit(alfredDone))
    }

    @Test
    fun `a chat no client ever marked read shows unread when active after the baseline`() {
        fun untracked(
            id: String = "new",
            lastActive: Double = 500.0,
            source: String? = "local",
        ) = SessionInfo(id, last_active = lastActive, unread = false, last_read_at = null, source = source)

        assertTrue(hasSharedUnread(listOf(untracked()), emptyMap(), nowSeconds = 1_000.0, untrackedSince = 400.0))
        // History from before the baseline stays quiet.
        assertFalse(hasSharedUnread(listOf(untracked(lastActive = 300.0)), emptyMap(), 1_000.0, 400.0))
        // Opened on this phone: the local read clears it until new activity.
        assertFalse(hasSharedUnread(listOf(untracked()), mapOf("new" to 600.0), 1_000.0, 400.0))
        assertTrue(hasSharedUnread(listOf(untracked(lastActive = 700.0)), mapOf("new" to 600.0), 1_000.0, 400.0))
        // Internal runs stay excluded; a tracked read row or an old backend without read state never lights.
        for (source in listOf("cron", "oneshot", "subagent", "kanban", "tool")) {
            assertFalse(source, hasSharedUnread(listOf(untracked(source = source)), emptyMap(), 1_000.0, 400.0))
        }
        val tracked = SessionInfo("t", last_active = 500.0, unread = false, last_read_at = 550.0)
        assertFalse(hasSharedUnread(listOf(tracked), emptyMap(), 1_000.0, 400.0))
        assertFalse(hasSharedUnread(listOf(SessionInfo("o", last_active = 500.0)), emptyMap(), 1_000.0, 400.0))
        assertFalse(hasSharedUnread(listOf(untracked()), emptyMap(), nowSeconds = 1_000.0))
    }

    private fun snapshot(vararg statuses: Pair<String, SessionLiveStatus>) =
        LiveSessionSnapshot(statusByStoredId = mapOf(*statuses))
}
