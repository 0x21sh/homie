package com.m57.hermescontrol.ui.activity

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import com.m57.hermescontrol.R
import com.m57.hermescontrol.ui.cron.CronJobDisplayState
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Absolute time in the phone's zone, using the same today/tomorrow wording as routines. */
@Composable
internal fun activityAbsoluteLabel(
    at: OffsetDateTime,
    nowSeconds: Double,
): String {
    val zone = ZoneId.systemDefault()
    val local = at.toInstant().atZone(zone)
    val nowDate = Instant.ofEpochSecond(nowSeconds.toLong()).atZone(zone).toLocalDate()
    val days = local.toLocalDate().toEpochDay() - nowDate.toEpochDay()
    val time = String.format(Locale.ROOT, "%02d:%02d", local.hour, local.minute)
    return when (days) {
        0L -> {
            stringResource(R.string.routine_time_today, time)
        }

        1L -> {
            stringResource(R.string.routine_time_tomorrow, time)
        }

        -1L -> {
            stringResource(R.string.routine_time_yesterday, time)
        }

        else -> {
            val locale = LocalConfiguration.current.locales[0]
            val date = local.format(DateTimeFormatter.ofPattern("EEE, d. MMM", locale))
            "$date $time"
        }
    }
}

/** Relative + absolute next check, including paused, completed, overdue and timezone states. */
@Composable
internal fun activityNextCheckLabel(
    task: ActivityTask,
    nowSeconds: Double,
): String {
    if (task.state == CronJobDisplayState.COMPLETED) {
        return stringResource(R.string.activity_next_completed)
    }
    if (task.state == CronJobDisplayState.PAUSED) {
        return stringResource(R.string.activity_next_paused)
    }
    val next = task.nextCheck ?: return stringResource(R.string.activity_next_none)
    val diff = next.toInstant().epochSecond - nowSeconds.toLong()
    val relative =
        when {
            diff in -30..30 -> stringResource(R.string.activity_next_now)
            diff > 0 -> stringResource(R.string.activity_next_in, formatActivitySpan(diff))
            else -> stringResource(R.string.activity_next_overdue, formatActivitySpan(-diff))
        }
    val zone = activityForeignZone(task, nowSeconds)
    val absolute =
        activityAbsoluteLabel(next, nowSeconds) +
            if (zone != null) " ($zone)" else ""
    return stringResource(R.string.activity_next_value, relative, absolute)
}

/** Last run outcome with its absolute time; failures are marked in the card color. */
@Composable
internal fun activityOutcomeLabel(
    task: ActivityTask,
    nowSeconds: Double,
): String {
    val outcome =
        when (task.lastOutcome) {
            ActivityTaskOutcome.OK -> stringResource(R.string.activity_outcome_ok)
            ActivityTaskOutcome.NO_CHANGE -> stringResource(R.string.activity_outcome_no_change)
            ActivityTaskOutcome.FAILED -> stringResource(R.string.activity_outcome_failed)
            ActivityTaskOutcome.BLOCKED -> stringResource(R.string.activity_outcome_blocked)
            ActivityTaskOutcome.MISSED -> stringResource(R.string.activity_outcome_missed)
            ActivityTaskOutcome.NEVER -> stringResource(R.string.activity_outcome_never)
            ActivityTaskOutcome.RUNNING -> stringResource(R.string.activity_outcome_running)
        }
    val at = task.lastOutcomeAt ?: return stringResource(R.string.activity_outcome_without_time, outcome)
    return stringResource(
        R.string.activity_outcome_with_time,
        outcome,
        activityAbsoluteLabel(at, nowSeconds),
    )
}

@Composable
internal fun activityTaskKindTag(kind: ActivityTaskKind): String =
    when (kind) {
        ActivityTaskKind.WATCH -> stringResource(R.string.activity_task_tag_watch)
        ActivityTaskKind.ROUTINE -> stringResource(R.string.activity_task_tag_routine)
    }

/** Expanded details of one task: responsible agent, watch condition, errors and schedule knobs. */
@Composable
internal fun activityTaskDetailLines(task: ActivityTask): List<String> {
    val lines = mutableListOf<String>()
    lines += stringResource(R.string.activity_details_agent, task.profileTitle)
    lines +=
        stringResource(
            if (task.kind == ActivityTaskKind.WATCH) {
                R.string.activity_task_kind_watch_desc
            } else {
                R.string.activity_task_kind_routine_desc
            },
        )
    if (task.scheduleText.isNotBlank()) {
        lines += stringResource(R.string.activity_details_schedule, task.scheduleText)
    }
    task.monitorSource?.let { lines += stringResource(R.string.activity_details_watch_source, it) }
    task.prompt?.let { lines += stringResource(R.string.activity_details_prompt, it) }
    task.timezone?.let { lines += stringResource(R.string.activity_details_timezone, it) }
    task.graceMinutes?.let { lines += stringResource(R.string.activity_details_grace, it) }
    task.catchUp?.let {
        lines +=
            stringResource(
                if (it) R.string.activity_details_catch_up else R.string.activity_details_catch_up_skip,
            )
    }
    task.lastError?.let { lines += stringResource(R.string.activity_details_error, it) }
    task.deliveryError?.let { lines += stringResource(R.string.activity_details_delivery_error, it) }
    task.fireError?.let { lines += stringResource(R.string.activity_details_fire_error, it) }
    return lines
}

private fun activityForeignZone(
    task: ActivityTask,
    nowSeconds: Double,
): String? {
    val configured =
        task.timezone?.takeIf(String::isNotBlank)?.let {
            runCatching { ZoneId.of(it) }.getOrNull()
        } ?: return null
    val now = Instant.ofEpochSecond(nowSeconds.toLong())
    val device = ZoneId.systemDefault()
    return configured.id.takeIf { configured.rules.getOffset(now) != device.rules.getOffset(now) }
}
