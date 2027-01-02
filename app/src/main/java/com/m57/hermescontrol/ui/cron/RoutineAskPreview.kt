package com.m57.hermescontrol.ui.cron

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.model.CronJob
import com.m57.hermescontrol.theme.HermesControlTheme
import com.m57.hermescontrol.ui.common.EmptyState
import com.m57.hermescontrol.ui.common.HermesIconButton
import com.m57.hermescontrol.ui.common.HermesScaffold
import com.m57.hermescontrol.ui.common.SkeletonListState
import kotlinx.serialization.json.JsonPrimitive

/** Static fixtures for the one-sentence routine field (issue #199). */
@Preview(name = "Empty with examples", widthDp = 360, heightDp = 800)
@Composable
private fun RoutineAskEmptyPreview() {
    RoutineAskPreviewShell(state = RoutineAskPreviewState.EMPTY)
}

@Preview(name = "Loading with field", widthDp = 360, heightDp = 800)
@Composable
private fun RoutineAskLoadingPreview() {
    RoutineAskPreviewShell(state = RoutineAskPreviewState.LOADING)
}

@Preview(name = "List with field", widthDp = 360, heightDp = 800)
@Composable
private fun RoutineAskListPreview() {
    RoutineAskPreviewShell(state = RoutineAskPreviewState.LIST)
}

@Preview(name = "Routine created from chat", widthDp = 360, heightDp = 800)
@Composable
private fun RoutineAskChatCreatedPreview() {
    RoutineAskPreviewShell(state = RoutineAskPreviewState.CHAT_CREATED)
}

private enum class RoutineAskPreviewState {
    EMPTY,
    LOADING,
    LIST,
    CHAT_CREATED,
}

private val sampleChatRoutine =
    CronJob(
        id = "chat-routine",
        name = "Summarize unread mail",
        schedule = JsonPrimitive("0 8 * * 1-5"),
        state = "active",
        next_run_at = "2027-01-04T08:00:00+00:00",
        prompt = "Every weekday at 8, summarize my unread mail",
        deliver = "inbox",
    )

private val sampleRoutine =
    CronJob(
        id = "old-routine",
        name = "Weekly plan",
        schedule = JsonPrimitive("0 7 * * 1"),
        state = "active",
        next_run_at = "2027-01-04T07:00:00+00:00",
        prompt = "Every Monday at 7, plan my week",
        deliver = "inbox",
    )

@Composable
private fun RoutineAskPreviewShell(state: RoutineAskPreviewState) {
    HermesControlTheme {
        HermesScaffold(
            title = { Text(stringResource(R.string.bot_settings_routines)) },
            actions = {
                HermesIconButton(
                    imageVector = Icons.Filled.Add,
                    label = stringResource(R.string.cron_action_add),
                    onClick = {},
                )
            },
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                RoutineAskField(
                    value = "",
                    onValueChange = {},
                    onSubmit = {},
                    blocked = false,
                    submitting = state == RoutineAskPreviewState.LOADING,
                    showExamples = state == RoutineAskPreviewState.EMPTY,
                    botNote = stringResource(R.string.routine_ask_bot_note, "Hermes"),
                )
                when (state) {
                    RoutineAskPreviewState.EMPTY -> {
                        EmptyState(
                            icon = Icons.Filled.Add,
                            title = stringResource(R.string.cron_empty_title),
                            subtitle = stringResource(R.string.cron_empty_desc),
                            actionLabel = stringResource(R.string.empty_action_create_job),
                            onAction = {},
                        )
                    }

                    RoutineAskPreviewState.LOADING -> {
                        SkeletonListState()
                    }

                    RoutineAskPreviewState.LIST -> {
                        RoutineList(
                            jobs = listOf(sampleRoutine),
                            serverZone = "UTC",
                            stoppingJobIds = emptySet(),
                            onPause = {},
                            onResume = {},
                            onRun = {},
                            onStop = {},
                            onEdit = {},
                            onDelete = {},
                            modifier = Modifier.weight(1f),
                        )
                    }

                    RoutineAskPreviewState.CHAT_CREATED -> {
                        RoutineList(
                            jobs = listOf(sampleChatRoutine, sampleRoutine),
                            serverZone = "UTC",
                            stoppingJobIds = emptySet(),
                            onPause = {},
                            onResume = {},
                            onRun = {},
                            onStop = {},
                            onEdit = {},
                            onDelete = {},
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}
