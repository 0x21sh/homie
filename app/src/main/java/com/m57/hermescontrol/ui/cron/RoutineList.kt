package com.m57.hermescontrol.ui.cron

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.model.CronJob
import com.m57.hermescontrol.theme.LocalSpacing
import com.m57.hermescontrol.ui.common.Card
import com.m57.hermescontrol.ui.common.ExpressiveSwitch
import com.m57.hermescontrol.ui.common.listContentPadding
import com.m57.hermescontrol.ui.common.listItemSpacing
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Locale
import com.m57.hermescontrol.ui.common.ExpressiveTextButton as TextButton

@Composable
internal fun RoutineList(
    jobs: List<CronJob>,
    serverZone: String?,
    stoppingJobIds: Set<String>,
    onPause: (String) -> Unit,
    onResume: (String) -> Unit,
    onRun: (String) -> Unit,
    onStop: (String) -> Unit,
    onEdit: (String) -> Unit,
    onDelete: (CronJob) -> Unit,
    modifier: Modifier = Modifier,
) {
    val zone = foreignZoneLabel(serverZone, jobs.firstNotNullOfOrNull { it.next_run_at })
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = listContentPadding,
        verticalArrangement = listItemSpacing,
    ) {
        if (zone != null) {
            item(key = "zone") { ZoneNote(zone) }
        }
        items(jobs, key = { it.id }) { job ->
            RoutineCard(
                job = job,
                stopping = job.id in stoppingJobIds,
                onPause = { onPause(job.id) },
                onResume = { onResume(job.id) },
                onRun = { onRun(job.id) },
                onStop = { onStop(job.id) },
                onEdit = { onEdit(job.id) },
                onDelete = { onDelete(job) },
            )
        }
    }
}

@Composable
internal fun ZoneNote(
    zone: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = stringResource(R.string.routine_zone_note, zone),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier,
    )
}

@Composable
private fun RoutineCard(
    job: CronJob,
    stopping: Boolean,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRun: () -> Unit,
    onStop: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val spacing = LocalSpacing.current
    val state = CronJobDisplayState.from(job.state)
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val switchLabel = stringResource(R.string.routine_switch_desc, job.name)
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.xs),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = job.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                ExpressiveSwitch(
                    checked = state.canPause,
                    onCheckedChange = { on -> if (on) onResume() else onPause() },
                    enabled = state != CronJobDisplayState.COMPLETED,
                    modifier = Modifier.semantics { contentDescription = switchLabel },
                )
            }
            Text(scheduleSummary(RoutineSchedule.from(job)), style = MaterialTheme.typography.bodyMedium)
            Text(nextRunText(job, state), style = MaterialTheme.typography.bodyMedium, color = muted)
            val problem = lastProblem(job, state)
            Text(
                text = lastRunText(job, state),
                style = MaterialTheme.typography.bodyMedium,
                color = if (problem != null) MaterialTheme.colorScheme.error else muted,
            )
            if (problem != null && problem.isNotBlank()) {
                Text(
                    text = problem,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            FlowRow(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                if (job.isRunInFlight || stopping) {
                    TextButton(onClick = onStop, enabled = !stopping) {
                        Text(stringResource(R.string.cron_action_stop), color = MaterialTheme.colorScheme.error)
                    }
                } else {
                    TextButton(onClick = onRun) { Text(stringResource(R.string.cron_action_run)) }
                }
                TextButton(onClick = onEdit) { Text(stringResource(R.string.cron_action_edit)) }
                TextButton(onClick = onDelete) {
                    Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun appLocale(): Locale = LocalConfiguration.current.locales[0]

@Composable
internal fun timeText(time: LocalTime): String =
    time.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(appLocale()))

@Composable
internal fun weekdayName(
    cronDay: Int,
    style: TextStyle = TextStyle.FULL,
): String =
    java.time.DayOfWeek
        .of(if (cronDay == 0) 7 else cronDay)
        .getDisplayName(style, appLocale())

@Composable
internal fun scheduleSummary(schedule: RoutineSchedule): String =
    when (schedule) {
        is RoutineSchedule.Daily -> {
            stringResource(R.string.routine_summary_daily, timeText(schedule.time))
        }

        is RoutineSchedule.Weekdays -> {
            stringResource(R.string.routine_summary_weekdays, timeText(schedule.time))
        }

        is RoutineSchedule.Weekly -> {
            stringResource(R.string.routine_summary_weekly, weekdayName(schedule.day), timeText(schedule.time))
        }

        is RoutineSchedule.EveryHours -> {
            stringResource(R.string.routine_summary_hours, schedule.hours)
        }

        is RoutineSchedule.Once -> {
            stringResource(
                R.string.routine_summary_once,
                schedule.at.format(
                    DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(appLocale()),
                ),
                timeText(schedule.at.toLocalTime()),
            )
        }

        is RoutineSchedule.Custom -> {
            stringResource(R.string.routine_when_custom)
        }
    }

/** "today 09:00", "tomorrow 09:00" or "Mon, 4 Jan 09:00", on the server's clock. */
@Composable
private fun runTimeText(run: RunTime): String {
    val time = timeText(run.at.toLocalTime())
    return when (run.daysFromToday) {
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
            val date = run.at.format(DateTimeFormatter.ofPattern("EEE, d. MMM", appLocale()))
            "$date $time"
        }
    }
}

@Composable
private fun nextRunText(
    job: CronJob,
    state: CronJobDisplayState,
): String {
    val next = runTime(job.next_run_at)
    return when {
        state == CronJobDisplayState.COMPLETED -> stringResource(R.string.routine_next_done)
        state == CronJobDisplayState.PAUSED -> stringResource(R.string.routine_next_paused)
        next != null -> stringResource(R.string.routine_next, runTimeText(next))
        else -> stringResource(R.string.routine_next_none)
    }
}

/** Null when the last run was fine; else the reason, blank when the server gave none. */
private fun lastProblem(
    job: CronJob,
    state: CronJobDisplayState,
): String? {
    if (job.isRunInFlight) return null
    val failed =
        state == CronJobDisplayState.ERROR ||
            job.lastRunStatus in setOf("error", "failed", "blocked_config") ||
            job.last_fire_error != null ||
            !job.last_delivery_error.isNullOrBlank()
    if (!failed) return null
    return listOfNotNull(job.last_error, job.last_delivery_error, job.last_fire_error?.detail)
        .firstOrNull { it.isNotBlank() }
        .orEmpty()
}

@Composable
private fun lastRunText(
    job: CronJob,
    state: CronJobDisplayState,
): String {
    if (job.isRunInFlight) return stringResource(R.string.routine_last_running)
    val last = runTime(job.last_run_at)
    val outcome =
        when {
            job.lastRunStatus == "blocked_config" -> stringResource(R.string.cron_status_blocked_config)
            lastProblem(job, state) != null -> stringResource(R.string.routine_last_failed)
            last == null -> return stringResource(R.string.routine_last_never)
            job.lastRunStatus == "no_change" -> stringResource(R.string.cron_status_no_change)
            else -> stringResource(R.string.routine_last_ok)
        }
    return if (last == null) outcome else stringResource(R.string.routine_last_at, outcome, runTimeText(last))
}
