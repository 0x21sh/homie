package com.m57.hermescontrol.ui.cron

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.model.DeliveryTarget
import com.m57.hermescontrol.theme.LocalSpacing
import com.m57.hermescontrol.ui.common.ConfirmDialog
import com.m57.hermescontrol.ui.common.HapticBackHandler
import com.m57.hermescontrol.ui.common.HermesScaffold
import com.m57.hermescontrol.ui.common.LoadingState
import com.m57.hermescontrol.ui.common.NavIcon
import com.m57.hermescontrol.ui.common.TonalFilterChip
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import com.m57.hermescontrol.applock.AlertDialog as Dialog
import com.m57.hermescontrol.ui.common.ExpressiveFilledTonalButton as FilledTonalButton
import com.m57.hermescontrol.ui.common.ExpressiveTextButton as TextButton

private val HOUR_STEPS = listOf(1, 2, 3, 4, 6, 8, 12, 24)
private val WEEK = listOf(1, 2, 3, 4, 5, 6, 0)

/** A routine in three questions: what, when, where to. */
@Composable
internal fun RoutineEditor(
    state: CronJobEditorState,
    inboxSupported: Boolean,
    serverZone: String?,
    zoneSample: String?,
    botName: String,
    onPromptChange: (String) -> Unit,
    onNameChange: (String) -> Unit,
    onScheduleChange: (RoutineSchedule) -> Unit,
    onDeliverChange: (String) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit,
) {
    var showDiscard by rememberSaveable { mutableStateOf(false) }
    val changed =
        state.deliver != null ||
            if (state.isNew) {
                state.prompt.isNotBlank() || state.nameEdited
            } else {
                state.original != null &&
                    (
                        state.prompt != state.original.prompt.orEmpty() ||
                            state.name != state.original.name ||
                            state.schedule != state.originalSchedule
                    )
            }
    val leave = { if (changed) showDiscard = true else onDismiss() }
    HapticBackHandler(onBack = leave)

    HermesScaffold(
        title = {
            Text(stringResource(if (state.isNew) R.string.cron_edit_title_new else R.string.cron_edit_title))
        },
        navigationIcon = NavIcon.Back(leave),
        actions = {
            FilledTonalButton(
                onClick = onSave,
                enabled = !state.isSaving && !state.isLoading,
                modifier = Modifier.padding(end = 8.dp),
            ) {
                Text(stringResource(R.string.cron_edit_action_save), maxLines = 1, softWrap = false)
            }
        },
    ) {
        if (state.isLoading) {
            LoadingState()
        } else {
            val spacing = LocalSpacing.current
            Column(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .imePadding()
                        .verticalScroll(rememberScrollState())
                        .padding(spacing.md),
                verticalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                Question(R.string.routine_question_what)
                OutlinedTextField(
                    value = state.prompt,
                    onValueChange = onPromptChange,
                    placeholder = { Text(stringResource(R.string.routine_what_hint)) },
                    isError = state.promptError,
                    supportingText =
                        when {
                            state.promptError -> {
                                { Text(stringResource(R.string.routine_what_required)) }
                            }

                            state.scriptOnly -> {
                                { Text(stringResource(R.string.routine_what_script_only)) }
                            }

                            else -> {
                                null
                            }
                        },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    minLines = 3,
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = state.name,
                    onValueChange = onNameChange,
                    label = { Text(stringResource(R.string.cron_edit_field_name)) },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                Question(R.string.routine_question_when)
                WhenPicker(
                    schedule = state.schedule,
                    custom = state.originalSchedule as? RoutineSchedule.Custom,
                    onChange = onScheduleChange,
                )
                state.scheduleError?.let { error ->
                    Text(
                        text = error.ifBlank { stringResource(R.string.routine_when_past) },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                // A job pinned to its own zone is scheduled on that clock, not the server's.
                val pinned = state.original?.timezone?.takeIf { it.isNotBlank() }
                val sample = state.original?.next_run_at ?: zoneSample
                foreignZoneLabel(pinned ?: serverZone, sample)?.let { ZoneNote(it) }

                Question(R.string.routine_question_where)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                    val selected = state.effectiveDeliver(inboxSupported)
                    state.deliveryOptions(inboxSupported).forEach { id ->
                        TonalFilterChip(
                            label = deliverLabel(id, inboxSupported, botName, state.deliveryTargets),
                            selected = id == selected,
                            onClick = { onDeliverChange(id) },
                        )
                    }
                }
                val target = state.deliveryTargets.firstOrNull { it.id == state.effectiveDeliver(inboxSupported) }
                if (target != null && !target.home_target_set) {
                    Text(
                        text = stringResource(R.string.routine_where_no_home),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }

    if (showDiscard) {
        ConfirmDialog(
            title = stringResource(R.string.routine_discard_title),
            message = stringResource(R.string.routine_discard_message),
            confirmText = stringResource(R.string.routine_discard_confirm),
            onConfirm = {
                showDiscard = false
                onDismiss()
            },
            onDismiss = { showDiscard = false },
        )
    }
}

@Composable
private fun Question(text: Int) {
    Text(
        text = stringResource(text),
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(top = LocalSpacing.current.sm),
    )
}

@Composable
private fun deliverLabel(
    id: String,
    inboxSupported: Boolean,
    botName: String,
    targets: List<DeliveryTarget>,
): String {
    val thisBot = if (inboxSupported) DELIVER_INBOX else DELIVER_BOT_CHAT
    return when {
        id == thisBot -> {
            stringResource(R.string.routine_where_this_bot)
        }

        id == DELIVER_LOCAL -> {
            stringResource(R.string.routine_where_local)
        }

        id == DELIVER_BOT_CHAT -> {
            stringResource(R.string.routine_where_chat, botName)
        }

        id.startsWith("$DELIVER_BOT_CHAT:") -> {
            stringResource(R.string.routine_where_chat, id.substringAfter(':'))
        }

        else -> {
            targets.firstOrNull { it.id == id }?.name?.takeIf { it.isNotBlank() }
                ?: stringResource(R.string.routine_where_stored, id)
        }
    }
}

private enum class WhenKind { DAILY, WEEKDAYS, WEEKLY, HOURS, ONCE, CUSTOM }

private val RoutineSchedule.kind: WhenKind
    get() =
        when (this) {
            is RoutineSchedule.Daily -> WhenKind.DAILY
            is RoutineSchedule.Weekdays -> WhenKind.WEEKDAYS
            is RoutineSchedule.Weekly -> WhenKind.WEEKLY
            is RoutineSchedule.EveryHours -> WhenKind.HOURS
            is RoutineSchedule.Once -> WhenKind.ONCE
            is RoutineSchedule.Custom -> WhenKind.CUSTOM
        }

private val RoutineSchedule.time: LocalTime?
    get() =
        when (this) {
            is RoutineSchedule.Daily -> time
            is RoutineSchedule.Weekdays -> time
            is RoutineSchedule.Weekly -> time
            is RoutineSchedule.Once -> at.toLocalTime()
            is RoutineSchedule.EveryHours, is RoutineSchedule.Custom -> null
        }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WhenPicker(
    schedule: RoutineSchedule,
    custom: RoutineSchedule.Custom?,
    onChange: (RoutineSchedule) -> Unit,
) {
    val spacing = LocalSpacing.current
    // Kept across kind changes, so switching "daily" → "weekly" does not reset the chosen time.
    var time by remember { mutableStateOf(schedule.time ?: LocalTime.of(9, 0)) }
    var day by remember { mutableStateOf((schedule as? RoutineSchedule.Weekly)?.day ?: 1) }
    var date by remember {
        mutableStateOf((schedule as? RoutineSchedule.Once)?.at?.toLocalDate() ?: LocalDate.now().plusDays(1))
    }
    var pickTime by rememberSaveable { mutableStateOf(false) }
    var pickDate by rememberSaveable { mutableStateOf(false) }
    var hoursInput by rememberSaveable { mutableStateOf<String?>(null) }

    fun build(kind: WhenKind): RoutineSchedule =
        when (kind) {
            WhenKind.DAILY -> RoutineSchedule.Daily(time)
            WhenKind.WEEKDAYS -> RoutineSchedule.Weekdays(time)
            WhenKind.WEEKLY -> RoutineSchedule.Weekly(day, time)
            WhenKind.HOURS -> RoutineSchedule.EveryHours((schedule as? RoutineSchedule.EveryHours)?.hours ?: 4)
            WhenKind.ONCE -> RoutineSchedule.Once(LocalDateTime.of(date, time))
            WhenKind.CUSTOM -> custom ?: schedule
        }

    val kinds =
        buildList {
            add(WhenKind.DAILY to R.string.routine_when_daily)
            add(WhenKind.WEEKDAYS to R.string.routine_when_weekdays)
            add(WhenKind.WEEKLY to R.string.routine_when_weekly)
            add(WhenKind.HOURS to R.string.routine_when_hours)
            add(WhenKind.ONCE to R.string.routine_when_once)
            if (custom != null) add(WhenKind.CUSTOM to R.string.routine_when_custom)
        }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
        kinds.forEach { (kind, label) ->
            TonalFilterChip(
                label = stringResource(label),
                selected = schedule.kind == kind,
                onClick = { if (schedule.kind != kind) onChange(build(kind)) },
            )
        }
    }
    when (schedule) {
        is RoutineSchedule.Weekly -> {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                WEEK.forEach { option ->
                    TonalFilterChip(
                        label = weekdayName(option, TextStyle.SHORT),
                        selected = schedule.day == option,
                        onClick = {
                            day = option
                            onChange(schedule.copy(day = option))
                        },
                    )
                }
            }
        }

        is RoutineSchedule.EveryHours -> {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                (HOUR_STEPS + schedule.hours).distinct().sorted().forEach { hours ->
                    TonalFilterChip(
                        label = stringResource(R.string.routine_hours_step, hours),
                        selected = schedule.hours == hours,
                        onClick = { onChange(RoutineSchedule.EveryHours(hours)) },
                    )
                }
                TextButton(onClick = { hoursInput = schedule.hours.toString() }) {
                    Text(stringResource(R.string.routine_hours_custom))
                }
            }
        }

        is RoutineSchedule.Custom -> {
            Text(
                text = stringResource(R.string.routine_when_custom_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        else -> {}
    }
    if (schedule is RoutineSchedule.Once) {
        val text = schedule.at.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL))
        FilledTonalButton(onClick = { pickDate = true }) { Text(text) }
    }
    schedule.time?.let { current ->
        FilledTonalButton(onClick = { pickTime = true }) {
            Text(stringResource(R.string.routine_time_button, timeText(current)))
        }
    }

    hoursInput?.let { input ->
        val value = input.toIntOrNull()?.takeIf { it in 1..Int.MAX_VALUE / 60 }
        Dialog(
            onDismissRequest = { hoursInput = null },
            title = { Text(stringResource(R.string.routine_hours_custom)) },
            text = {
                OutlinedTextField(
                    value = input,
                    onValueChange = { hoursInput = it.filter(Char::isDigit).take(9) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    value?.let { onChange(RoutineSchedule.EveryHours(it)) }
                    hoursInput = null
                }, enabled = value != null) { Text(stringResource(R.string.action_ok)) }
            },
            dismissButton = {
                TextButton(onClick = { hoursInput = null }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }

    if (pickTime) {
        val current = schedule.time ?: time
        val picker = rememberTimePickerState(initialHour = current.hour, initialMinute = current.minute)
        Dialog(
            onDismissRequest = { pickTime = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickTime = false
                        time = LocalTime.of(picker.hour, picker.minute)
                        onChange(build(schedule.kind))
                    },
                ) { Text(stringResource(R.string.action_ok)) }
            },
            dismissButton = {
                TextButton(onClick = { pickTime = false }) { Text(stringResource(R.string.action_cancel)) }
            },
            text = { TimePicker(state = picker) },
        )
    }
    if (pickDate) {
        val picker =
            rememberDatePickerState(
                initialSelectedDateMillis = date.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
            )
        Dialog(
            onDismissRequest = { pickDate = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickDate = false
                        picker.selectedDateMillis?.let {
                            date = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()
                            onChange(build(WhenKind.ONCE))
                        }
                    },
                ) { Text(stringResource(R.string.action_ok)) }
            },
            dismissButton = {
                TextButton(onClick = { pickDate = false }) { Text(stringResource(R.string.action_cancel)) }
            },
            text = { DatePicker(state = picker) },
        )
    }
}
