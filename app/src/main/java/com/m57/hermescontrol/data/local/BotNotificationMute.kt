package com.m57.hermescontrol.data.local

import java.time.Instant
import java.time.ZoneId

/**
 * Pure time/key rules for per-bot notification mutes. The deadline is stored
 * locally on the device and expires on its own; no gateway call pauses the bot.
 */
object BotNotificationMute {
    const val ONE_HOUR_MS = 60 * 60 * 1000L

    /** Stable local identity of one bot on one connection, surviving app restarts. */
    fun key(owner: DataScope): String = owner.persistentKey("bot-notification-mute")

    fun oneHourFrom(nowMs: Long): Long = nowMs + ONE_HOUR_MS

    /**
     * Next local midnight in [zone]. Handles month/year boundaries and DST gaps
     * where midnight does not exist by using [java.time.LocalDate.atStartOfDay].
     */
    fun untilTomorrow(
        nowMs: Long,
        zone: ZoneId = ZoneId.systemDefault(),
    ): Long {
        val today = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
        return today
            .plusDays(1)
            .atStartOfDay(zone)
            .toInstant()
            .toEpochMilli()
    }

    fun isActive(
        untilMs: Long?,
        nowMs: Long,
    ): Boolean = untilMs != null && untilMs > nowMs
}
