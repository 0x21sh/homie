package com.m57.hermescontrol.ui.tickets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.m57.hermescontrol.R
import com.m57.hermescontrol.applock.AlertDialog
import com.m57.hermescontrol.data.model.TicketsSlots
import com.m57.hermescontrol.data.model.TicketsTicketDetail
import com.m57.hermescontrol.data.model.isMyTicket
import com.m57.hermescontrol.theme.LocalHermesStatusColors
import com.m57.hermescontrol.ui.common.ExpressiveCircularProgressIndicator
import com.m57.hermescontrol.ui.common.HermesIconButton
import com.m57.hermescontrol.ui.common.LoadingState
import com.m57.hermescontrol.ui.common.TonalCard
import com.m57.hermescontrol.ui.common.ExpressiveButton as Button
import com.m57.hermescontrol.ui.common.ExpressiveOutlinedButton as OutlinedButton
import com.m57.hermescontrol.ui.common.ExpressiveTextButton as TextButton

/** „Mir zuweisen“ and „An Agenten geben“ stay two actions: only the second one costs and uses a slot. */
@Composable
internal fun TicketsActionsCard(
    ticket: TicketsTicketDetail,
    project: String,
    viewer: String?,
    t3Available: Boolean,
    slots: TicketsSlots?,
    projectCanStart: Boolean,
    writing: TicketsAction?,
    onAssign: (Boolean) -> Unit,
    onStart: () -> Unit,
    permission: String? = null,
) {
    val mine = isMyTicket(ticket.assignees, viewer)
    val block =
        ticketsStartBlock(
            ticket.phase,
            ticket.thread != null,
            t3Available,
            slots,
            permission = permission,
            projectCanStart = projectCanStart,
        )
    TonalCard(modifier = Modifier.testTag("tickets_actions")) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = { onAssign(!mine) },
                enabled = writing == null,
                modifier = Modifier.fillMaxWidth().testTag("tickets_assign"),
            ) {
                Text(stringResource(if (mine) R.string.tickets_action_unassign else R.string.tickets_action_assign))
            }
            // A ticket with a thread gets the message field instead.
            if (ticket.thread == null && block != TicketsStartBlock.CLOSED) {
                Button(
                    onClick = onStart,
                    enabled = writing == null && block == null,
                    modifier = Modifier.fillMaxWidth().testTag("tickets_start"),
                ) {
                    if (writing == TicketsAction.START) {
                        ExpressiveCircularProgressIndicator(
                            modifier = Modifier.size(18.dp).testTag("tickets_start_progress"),
                            strokeWidth = 2.dp,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.tickets_action_starting))
                    } else {
                        Text(stringResource(R.string.tickets_action_start))
                    }
                }
                if (block != null) {
                    Text(
                        text = startBlockText(block, project),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("tickets_start_block"),
                    )
                }
            }
        }
    }
}

@Composable
private fun startBlockText(
    block: TicketsStartBlock,
    project: String,
): String {
    val res =
        when (block) {
            TicketsStartBlock.T3_OFF -> R.string.tickets_start_block_t3_off
            TicketsStartBlock.HAS_THREAD -> R.string.tickets_start_block_has_thread
            TicketsStartBlock.CLOSED -> R.string.tickets_start_block_closed
            TicketsStartBlock.NOT_ALLOWED -> R.string.tickets_start_block_not_allowed
            TicketsStartBlock.SLOTS_UNKNOWN -> R.string.tickets_start_block_slots_unknown
            TicketsStartBlock.SLOTS_FULL -> R.string.tickets_start_block_slots_full
            TicketsStartBlock.NO_WRITE_PERMISSION -> R.string.tickets_start_block_no_write_permission
        }
    return if (block == TicketsStartBlock.NOT_ALLOWED) {
        stringResource(res, "homie-tickets allow $project")
    } else {
        stringResource(res)
    }
}

@Composable
internal fun TicketsReplyCard(
    isQuestion: Boolean,
    project: String,
    t3Available: Boolean,
    projectCanStart: Boolean,
    draft: String,
    writing: TicketsAction?,
    onDraftChange: (String) -> Unit,
    onSend: () -> Unit,
) {
    val canWrite = t3Available && projectCanStart
    TonalCard(modifier = Modifier.testTag("tickets_reply")) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text =
                    stringResource(
                        if (isQuestion) R.string.tickets_reply_question_title else R.string.tickets_reply_title,
                    ),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            OutlinedTextField(
                value = draft,
                onValueChange = onDraftChange,
                placeholder = { Text(stringResource(R.string.tickets_reply_hint)) },
                enabled = canWrite,
                maxLines = 6,
                // Inside the field, so that the keyboard cannot cover it.
                trailingIcon = {
                    HermesIconButton(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        label = stringResource(R.string.tickets_reply_send),
                        onClick = onSend,
                        enabled = canWrite && writing == null && draft.isNotBlank(),
                        modifier = Modifier.testTag("tickets_reply_send"),
                    )
                },
                modifier = Modifier.fillMaxWidth().testTag("tickets_reply_field"),
            )
            if (!projectCanStart) {
                Text(
                    text = stringResource(R.string.tickets_reply_not_allowed, "homie-tickets allow $project"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("tickets_reply_not_allowed"),
                )
            } else if (!t3Available) {
                Text(
                    text = stringResource(R.string.tickets_reply_t3_off),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
internal fun TicketsStartDialogContent(
    dialog: TicketsStartDialog,
    number: Int,
    project: String,
    onSelectModel: (String) -> Unit,
    onForeignConfirmChange: (Boolean) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.tickets_start_dialog_title, number)) },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                enabled = dialog.canConfirm,
                modifier = Modifier.testTag("tickets_start_confirm"),
            ) {
                Text(stringResource(R.string.tickets_start_dialog_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.testTag("tickets_start_cancel")) {
                Text(stringResource(R.string.action_cancel))
            }
        },
        text = {
            when {
                dialog.isLoading -> {
                    LoadingState(modifier = Modifier.fillMaxWidth().heightIn(max = 160.dp))
                }

                dialog.ticket == null -> {
                    Text(startFailureText(dialog.failure))
                }

                else -> {
                    TicketsStartSummary(
                        dialog,
                        dialog.ticket,
                        project,
                        onSelectModel,
                        onForeignConfirmChange,
                    )
                }
            }
        },
    )
}

@Composable
private fun TicketsStartSummary(
    dialog: TicketsStartDialog,
    ticket: TicketsTicketDetail,
    project: String,
    onSelectModel: (String) -> Unit,
    onForeignConfirmChange: (Boolean) -> Unit,
) {
    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()).testTag("tickets_start_summary"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(ticket.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Text(
            text = stringResource(R.string.tickets_start_dialog_author, ticket.author.ifBlank { "?" }),
            style = MaterialTheme.typography.labelMedium,
        )
        if (dialog.foreignAuthor) {
            Text(
                text =
                    stringResource(
                        R.string.tickets_start_dialog_foreign_untrusted,
                        ticket.author.ifBlank { "?" },
                    ),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = LocalHermesStatusColors.current.warning,
                modifier = Modifier.testTag("tickets_start_foreign"),
            )
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Checkbox(
                    checked = dialog.foreignConfirmed,
                    onCheckedChange = onForeignConfirmChange,
                    modifier = Modifier.testTag("tickets_start_foreign_confirm"),
                )
                Text(
                    text = stringResource(R.string.tickets_start_dialog_foreign_confirm),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        Text(
            text =
                ticketBodyExcerpt(ticket.body).ifBlank {
                    stringResource(R.string.tickets_start_dialog_no_body)
                },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        dialog.block?.let { block ->
            Text(startBlockText(block, project), color = MaterialTheme.colorScheme.error)
        }
        Text(stringResource(R.string.tickets_start_dialog_model), style = MaterialTheme.typography.titleSmall)
        if (dialog.models.isEmpty()) {
            Text(stringResource(R.string.tickets_start_dialog_no_models))
        }
        Column(modifier = Modifier.selectableGroup()) {
            dialog.models.forEach { option ->
                val selected = option.id == dialog.model
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .selectable(selected = selected, role = Role.RadioButton) { onSelectModel(option.id) }
                            .testTag("tickets_model_${option.id}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    RadioButton(selected = selected, onClick = null)
                    Text(
                        if (option.default) {
                            stringResource(R.string.tickets_start_dialog_default, option.id)
                        } else {
                            option.id
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun startFailureText(failure: TicketsFailure?): String =
    when (failure) {
        TicketsFailure.PluginMissing -> {
            stringResource(R.string.tickets_plugin_missing_body)
        }

        TicketsFailure.DevUnreachable -> {
            stringResource(R.string.tickets_dev_unreachable_body)
        }

        is TicketsFailure.Server -> {
            listOfNotNull(stringResource(serverErrorTitleRes(failure.code)), failure.message).joinToString("\n")
        }

        else -> {
            stringResource(R.string.tickets_error_general_title)
        }
    }

@Composable
internal fun TicketsProblemDialog(
    problem: TicketsWriteProblem,
    onDismiss: () -> Unit,
) {
    val unknown = problem.outcomeUnknown
    val title =
        when (problem.action) {
            TicketsAction.ASSIGN -> {
                if (unknown) R.string.tickets_problem_assign_unknown else R.string.tickets_problem_assign
            }

            TicketsAction.START -> {
                if (unknown) R.string.tickets_problem_start_unknown else R.string.tickets_problem_start
            }

            TicketsAction.SEND -> {
                if (unknown) R.string.tickets_problem_send_unknown else R.string.tickets_problem_send
            }

            TicketsAction.MERGE -> {
                if (unknown) R.string.tickets_problem_merge_unknown else R.string.tickets_problem_merge
            }

            TicketsAction.EDIT -> {
                if (unknown) R.string.tickets_problem_edit_unknown else R.string.tickets_problem_edit
            }
        }
    val explanation =
        when {
            !unknown -> null
            problem.action == TicketsAction.ASSIGN -> R.string.tickets_problem_assign_unknown_body
            problem.action == TicketsAction.START -> R.string.tickets_problem_start_unknown_body
            problem.action == TicketsAction.MERGE -> R.string.tickets_problem_merge_unknown_body
            problem.action == TicketsAction.EDIT -> R.string.tickets_problem_edit_unknown_body
            else -> R.string.tickets_problem_send_unknown_body
        }
    val cause =
        when (problem.code) {
            "slots_full" -> R.string.tickets_error_slots_full
            "already_started" -> R.string.tickets_error_already_started
            "not_started" -> R.string.tickets_error_not_started
            "issue_changed" -> R.string.tickets_error_issue_changed
            "foreign_author" -> R.string.tickets_error_foreign_author
            "not_mergeable" -> R.string.tickets_error_not_mergeable
            "no_write_permission" -> R.string.tickets_error_no_write_permission
            TICKETS_CODE_NOT_SUPPORTED -> R.string.tickets_error_not_supported
            "dev_unreachable" -> R.string.tickets_dev_unreachable_title
            "t3_unavailable" -> R.string.tickets_reply_t3_off.takeIf { problem.action == TicketsAction.SEND }
            null -> null
            else -> serverErrorTitleRes(problem.code).takeIf { it != R.string.tickets_error_general_title }
        }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(title)) },
        text = {
            val lines =
                listOfNotNull(
                    explanation?.let { stringResource(it) },
                    cause?.let { stringResource(it) },
                    problem.message,
                )
            Text(lines.joinToString("\n\n"), modifier = Modifier.testTag("tickets_problem_text"))
        },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.testTag("tickets_problem_close")) {
                Text(stringResource(R.string.action_close))
            }
        },
    )
}

@Composable
internal fun TicketsMergeDialogContent(
    prNumber: Int,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.tickets_merge_confirm_title, prNumber)) },
        text = { Text(stringResource(R.string.tickets_merge_confirm_body)) },
        confirmButton = {
            TextButton(onClick = onConfirm, modifier = Modifier.testTag("tickets_merge_confirm")) {
                Text(stringResource(R.string.tickets_merge_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.testTag("tickets_merge_cancel")) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

/** Confirms a finished write; an assignment can be taken back from here. */
@Composable
internal fun TicketsNoticeEffect(
    notice: TicketsNotice?,
    host: SnackbarHostState,
    viewModel: TicketDetailViewModel,
) {
    val message =
        notice?.let {
            stringResource(
                when (it.action) {
                    TicketsAction.ASSIGN -> {
                        if (it.assigned) R.string.tickets_notice_assigned else R.string.tickets_notice_unassigned
                    }

                    TicketsAction.START -> {
                        R.string.tickets_notice_started
                    }

                    TicketsAction.SEND -> {
                        R.string.tickets_notice_sent
                    }

                    TicketsAction.MERGE -> {
                        R.string.tickets_merge_done
                    }

                    TicketsAction.EDIT -> {
                        R.string.tickets_notice_edited
                    }
                },
            )
        }
    val undo = stringResource(R.string.tickets_action_undo)
    LaunchedEffect(notice?.id) {
        if (notice == null || message == null) return@LaunchedEffect
        val result =
            host.showSnackbar(
                message = message,
                actionLabel = undo.takeIf { notice.canUndo },
                duration = if (notice.canUndo) SnackbarDuration.Long else SnackbarDuration.Short,
            )
        if (result == SnackbarResult.ActionPerformed) {
            viewModel.setAssignee(!notice.assigned, canUndo = false)
        }
        viewModel.consumeNotice()
    }
}
