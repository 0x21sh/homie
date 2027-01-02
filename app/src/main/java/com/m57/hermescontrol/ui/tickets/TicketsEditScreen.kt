package com.m57.hermescontrol.ui.tickets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.m57.hermescontrol.R
import com.m57.hermescontrol.ui.common.ExpressiveCircularProgressIndicator
import com.m57.hermescontrol.ui.common.TonalCard
import com.m57.hermescontrol.ui.common.ExpressiveButton as Button
import com.m57.hermescontrol.ui.common.ExpressiveTextButton as TextButton

/** Edit form for title, description and labels; no message is sent to an existing thread. */
@Composable
internal fun TicketsEditContent(
    state: TicketEditState,
    agentActive: Boolean,
    onTitle: (String) -> Unit,
    onBody: (String) -> Unit,
    onLabels: (String) -> Unit,
    onSave: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val busy = state.isSaving
    val unknown = state.outcomeUnknown
    val problem = state.problem
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (agentActive) {
                TonalCard(modifier = Modifier.testTag("tickets_edit_agent_hint")) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.tickets_edit_agent_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            OutlinedTextField(
                value = state.title,
                onValueChange = onTitle,
                label = { Text(stringResource(R.string.tickets_create_title_label)) },
                enabled = !busy && !unknown,
                singleLine = false,
                maxLines = 3,
                modifier = Modifier.fillMaxWidth().testTag("tickets_edit_title"),
            )
            OutlinedTextField(
                value = state.body,
                onValueChange = onBody,
                label = { Text(stringResource(R.string.tickets_create_body_label)) },
                enabled = !busy && !unknown,
                minLines = 6,
                maxLines = 14,
                modifier = Modifier.fillMaxWidth().testTag("tickets_edit_body"),
            )
            OutlinedTextField(
                value = state.labelsInput,
                onValueChange = onLabels,
                label = { Text(stringResource(R.string.tickets_create_labels_label)) },
                supportingText = { Text(stringResource(R.string.tickets_create_labels_hint)) },
                enabled = !busy && !unknown,
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("tickets_edit_labels"),
            )
            if (problem != null && unknown) {
                TicketsErrorCard(
                    title = stringResource(R.string.tickets_edit_unknown_title),
                    message = stringResource(R.string.tickets_edit_unknown_body),
                    warning = true,
                    modifier = Modifier.testTag("tickets_edit_unknown"),
                )
                Text(
                    text = stringResource(R.string.tickets_edit_no_retry_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else if (problem != null) {
                TicketsErrorCard(
                    title = stringResource(R.string.tickets_edit_failed_title),
                    message = ticketsEditProblemText(problem),
                    modifier = Modifier.testTag("tickets_edit_error"),
                )
            }
        }
        if (unknown) {
            Button(
                onClick = onCancel,
                modifier = Modifier.fillMaxWidth().testTag("tickets_edit_back"),
            ) {
                Text(stringResource(R.string.tickets_edit_back))
            }
        } else {
            Button(
                onClick = onSave,
                enabled = state.canSave,
                modifier = Modifier.fillMaxWidth().testTag("tickets_edit_save"),
            ) {
                if (busy) {
                    ExpressiveCircularProgressIndicator(
                        modifier = Modifier.size(18.dp).testTag("tickets_edit_progress"),
                        strokeWidth = 2.dp,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.tickets_edit_saving))
                } else {
                    Text(stringResource(R.string.tickets_edit_save))
                }
            }
            TextButton(
                onClick = onCancel,
                enabled = !busy,
                modifier = Modifier.fillMaxWidth().testTag("tickets_edit_cancel"),
            ) {
                Text(stringResource(R.string.tickets_create_cancel))
            }
        }
    }
}

@Composable
private fun ticketsEditProblemText(problem: TicketsWriteProblem): String =
    when {
        problem.code == TICKETS_CODE_NOT_SUPPORTED -> {
            stringResource(R.string.tickets_create_reason_not_supported)
        }

        problem.code != null -> {
            listOfNotNull(
                stringResource(serverErrorTitleRes(problem.code)),
                problem.message?.takeIf { it.isNotBlank() },
            ).joinToString("\n")
        }

        else -> {
            problem.message?.takeIf { it.isNotBlank() } ?: stringResource(R.string.tickets_create_reason_unknown)
        }
    }
