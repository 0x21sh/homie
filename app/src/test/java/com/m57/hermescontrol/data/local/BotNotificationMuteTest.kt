package com.m57.hermescontrol.data.local

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId

class BotNotificationMuteTest {
    private val berlin = ZoneId.of("Europe/Berlin")

    @Test
    fun oneHourAddsExactlySixtyMinutes() {
        val now = 1_700_000_000_000L
        assertEquals(now + 60 * 60 * 1000L, BotNotificationMute.oneHourFrom(now))
    }

    @Test
    fun untilTomorrowIsNextLocalMidnightAcrossMidnightAndYearBoundary() {
        val lateEvening =
            java.time.ZonedDateTime
                .of(2026, 12, 31, 23, 30, 0, 0, berlin)
                .toInstant()
                .toEpochMilli()
        val until = BotNotificationMute.untilTomorrow(lateEvening, berlin)
        val expected =
            java.time.ZonedDateTime
                .of(2027, 1, 1, 0, 0, 0, 0, berlin)
                .toInstant()
                .toEpochMilli()
        assertEquals(expected, until)

        val earlyMorning =
            java.time.ZonedDateTime
                .of(2027, 1, 1, 0, 0, 0, 0, berlin)
                .toInstant()
                .toEpochMilli()
        val next =
            java.time.ZonedDateTime
                .of(2027, 1, 2, 0, 0, 0, 0, berlin)
                .toInstant()
                .toEpochMilli()
        assertEquals(next, BotNotificationMute.untilTomorrow(earlyMorning, berlin))
    }

    @Test
    fun untilTomorrowFollowsDstTransition() {
        // Europe/Berlin springs forward on 2026-03-29; midnight still resolves to local midnight.
        val evening =
            java.time.ZonedDateTime
                .of(2026, 3, 28, 22, 0, 0, 0, berlin)
                .toInstant()
                .toEpochMilli()
        val until = BotNotificationMute.untilTomorrow(evening, berlin)
        val expected =
            java.time.ZonedDateTime
                .of(2026, 3, 29, 0, 0, 0, 0, berlin)
                .toInstant()
                .toEpochMilli()
        assertEquals(expected, until)
    }

    @Test
    fun activeWindowExcludesExpiryInstant() {
        val now = 10_000L
        assertTrue(BotNotificationMute.isActive(now + 1, now))
        assertFalse(BotNotificationMute.isActive(now, now))
        assertFalse(BotNotificationMute.isActive(now - 1, now))
        assertFalse(BotNotificationMute.isActive(null, now))
    }

    @Test
    fun keyIsStableAndDistinctPerBotAndGateway() {
        val owner = DataScope("gw-1", "https://hermes.lan", "bot-a")
        assertEquals(BotNotificationMute.key(owner), BotNotificationMute.key(owner.copy(inMemoryAuthGeneration = 9)))
        assertNotEquals(BotNotificationMute.key(owner), BotNotificationMute.key(owner.copy(activeProfileId = "bot-b")))
        assertNotEquals(
            BotNotificationMute.key(owner),
            BotNotificationMute.key(owner.copy(connectionProfileId = "gw-2")),
        )
    }
}
