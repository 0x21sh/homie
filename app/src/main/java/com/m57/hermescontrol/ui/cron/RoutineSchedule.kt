package com.m57.hermescontrol.ui.cron

import com.m57.hermescontrol.data.model.CronJob
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * The answers to "when?" that Homie can show and edit. Everything else (a hand-written cron
 * expression, an odd interval) is [Custom] and is left untouched unless the user replaces it.
 */
sealed interface RoutineSchedule {
    data class Daily(
        val time: LocalTime,
    ) : RoutineSchedule

    data class Weekdays(
        val time: LocalTime,
    ) : RoutineSchedule

    /** [day] uses the cron numbering: 0 = Sunday … 6 = Saturday. */
    data class Weekly(
        val day: Int,
        val time: LocalTime,
    ) : RoutineSchedule

    data class EveryHours(
        val hours: Int,
    ) : RoutineSchedule

    /** Wall clock of the server (or of the zone the job is pinned to). */
    data class Once(
        val at: LocalDateTime,
    ) : RoutineSchedule

    data class Custom(
        val raw: String,
    ) : RoutineSchedule

    /** The schedule string the server understands; null for [Custom], which is never sent back. */
    fun toServerString(): String? =
        when (this) {
            is Daily -> "${time.minute} ${time.hour} * * *"
            is Weekdays -> "${time.minute} ${time.hour} * * 1-5"
            is Weekly -> "${time.minute} ${time.hour} * * $day"
            is EveryHours -> "every ${hours}h"
            is Once -> at.format(WIRE_DATE_TIME)
            is Custom -> null
        }

    companion object {
        private val WIRE_DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm")
        private val DAY_NAMES = listOf("sun", "mon", "tue", "wed", "thu", "fri", "sat")

        /** Reads the stored schedule of a job: the server's `{kind, …}` record or a plain string. */
        fun from(job: CronJob): RoutineSchedule {
            val stored = job.schedule
            if (stored is JsonObject) {
                fun text(key: String) = (stored[key] as? JsonPrimitive)?.content
                val fallback = Custom(text("display") ?: job.scheduleText)
                return when (text("kind")) {
                    "cron" -> text("expr")?.let(::parse) ?: fallback
                    "interval" -> everyMinutes((stored["minutes"] as? JsonPrimitive)?.intOrNull) ?: fallback
                    "once" -> text("run_at")?.let(::parseTimestamp) ?: fallback
                    else -> text("value")?.let(::parse) ?: fallback
                }
            }
            return parse((stored as? JsonPrimitive)?.content ?: job.scheduleText)
        }

        fun parse(raw: String): RoutineSchedule {
            val text = raw.trim()
            Regex("every (\\d+)\\s*([hm])", RegexOption.IGNORE_CASE).matchEntire(text)?.let { match ->
                val amount = match.groupValues[1].toIntOrNull() ?: return Custom(raw)
                val minutes = if (match.groupValues[2].equals("h", true)) amount.toLong() * 60 else amount.toLong()
                return everyMinutes(minutes.takeIf { it <= Int.MAX_VALUE }?.toInt()) ?: Custom(raw)
            }
            parseTimestamp(text)?.let { return it }
            return parseCron(text) ?: Custom(raw)
        }

        private fun everyMinutes(minutes: Int?): EveryHours? =
            minutes?.takeIf { it > 0 && it % 60 == 0 }?.let { EveryHours(it / 60) }

        private fun parseTimestamp(text: String): Once? {
            if (!text.contains('T')) return null
            val at =
                runCatching { OffsetDateTime.parse(text).toLocalDateTime() }
                    .recoverCatching { LocalDateTime.parse(text) }
                    .getOrNull()
            return at?.let(::Once)
        }

        private fun parseCron(text: String): RoutineSchedule? {
            val parts = text.split(Regex("\\s+"))
            if (parts.size != 5 || parts[2] != "*" || parts[3] != "*") return null
            val minute = parts[0].toIntOrNull()?.takeIf { it in 0..59 } ?: return null
            val hour = parts[1].toIntOrNull()?.takeIf { it in 0..23 } ?: return null
            val time = LocalTime.of(hour, minute)
            return when (val days = parts[4].lowercase()) {
                "*" -> {
                    Daily(time)
                }

                "1-5", "mon-fri" -> {
                    Weekdays(time)
                }

                else -> {
                    val day =
                        days.toIntOrNull()?.takeIf { it in 0..7 }?.rem(7)
                            ?: DAY_NAMES.indexOf(days).takeIf { it >= 0 }
                    day?.let { Weekly(it, time) }
                }
            }
        }
    }
}

/** A routine name taken from the first words of the request. */
internal fun suggestRoutineName(prompt: String): String {
    val line =
        prompt
            .lineSequence()
            .map { it.trim() }
            .firstOrNull { it.isNotEmpty() }
            .orEmpty()
    val name = StringBuilder()
    for (word in line.split(Regex("\\s+")).take(NAME_WORDS)) {
        if (name.isNotEmpty() && name.length + word.length + 1 > NAME_LENGTH) break
        if (name.isNotEmpty()) name.append(' ')
        name.append(word)
    }
    return name.toString().take(NAME_LENGTH).trimEnd('.', ',', ':', ';', '!', '?')
}

private const val NAME_WORDS = 6
private const val NAME_LENGTH = 40

/** A run time as the server's clock shows it, with its relation to "today" on that same clock. */
internal data class RunTime(
    val at: OffsetDateTime,
    val daysFromToday: Long,
)

internal fun runTime(
    iso: String?,
    now: Instant = Instant.now(),
): RunTime? {
    val at = iso?.let { runCatching { OffsetDateTime.parse(it) }.getOrNull() } ?: return null
    val today = LocalDate.from(now.atOffset(at.offset))
    return RunTime(at, at.toLocalDate().toEpochDay() - today.toEpochDay())
}

/**
 * Name of the server's time zone when its clock differs from the phone's, else null. Without a
 * configured [zone] the offset of a server timestamp ([sample]) is all there is to compare.
 */
internal fun foreignZoneLabel(
    zone: String?,
    sample: String?,
    device: ZoneId = ZoneId.systemDefault(),
    now: Instant = Instant.now(),
): String? {
    val configured = zone?.takeIf { it.isNotBlank() }?.let { runCatching { ZoneId.of(it) }.getOrNull() }
    if (configured != null) {
        val same = configured.rules.getOffset(now) == device.rules.getOffset(now)
        return if (same) null else configured.id
    }
    val at = sample?.let { runCatching { OffsetDateTime.parse(it) }.getOrNull() } ?: return null
    if (at.offset == device.rules.getOffset(at.toInstant())) return null
    return "UTC" +
        at.offset.id
            .takeIf { it != "Z" }
            .orEmpty()
}
