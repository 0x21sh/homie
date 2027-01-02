package com.m57.hermescontrol.ui.tickets

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ExtensionOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.m57.hermescontrol.R
import com.m57.hermescontrol.applock.AlertDialog
import com.m57.hermescontrol.data.model.TicketsPullRequest
import com.m57.hermescontrol.data.model.TicketsSlots
import com.m57.hermescontrol.theme.LocalHermesStatusColors
import com.m57.hermescontrol.ui.common.EmptyState
import com.m57.hermescontrol.ui.common.ErrorState
import com.m57.hermescontrol.ui.common.TonalCard
import com.m57.hermescontrol.ui.common.TonalDefaults
import com.m57.hermescontrol.ui.common.ExpressiveTextButton as TextButton

internal fun openTicketsUrl(
    context: Context,
    url: String,
): Boolean {
    if (url.isBlank()) return false
    val customTabs = runCatching { CustomTabsIntent.Builder().build().launchUrl(context, url.toUri()) }.isSuccess
    if (customTabs) return true
    return runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }.isSuccess
}

@Composable
internal fun TicketsFailureContent(
    failure: TicketsFailure,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    when (failure) {
        TicketsFailure.PluginMissing -> {
            EmptyState(
                title = stringResource(R.string.tickets_plugin_missing_title),
                subtitle = stringResource(R.string.tickets_plugin_missing_body),
                icon = Icons.Filled.ExtensionOff,
                actionLabel = stringResource(R.string.action_retry),
                onAction = onRetry,
                modifier = modifier.testTag("tickets_plugin_missing"),
            )
        }

        TicketsFailure.DevUnreachable -> {
            EmptyState(
                title = stringResource(R.string.tickets_dev_unreachable_title),
                subtitle = stringResource(R.string.tickets_dev_unreachable_body),
                icon = Icons.Filled.Warning,
                actionLabel = stringResource(R.string.action_retry),
                onAction = onRetry,
                modifier = modifier.testTag("tickets_dev_unreachable"),
            )
        }

        is TicketsFailure.Server -> {
            val title = stringResource(serverErrorTitleRes(failure.code))
            val message =
                listOfNotNull(title, failure.message)
                    .joinToString("\n")
            ErrorState(
                message = message,
                onRetry = onRetry,
                modifier = modifier.testTag("tickets_server_error"),
            )
        }

        is TicketsFailure.General -> {
            val heading = stringResource(R.string.tickets_error_general_title)
            val message =
                listOfNotNull(
                    heading,
                    failure.message?.takeIf { it.isNotBlank() } ?: stringResource(R.string.tickets_error_general_body),
                ).joinToString("\n")
            ErrorState(
                message = message,
                onRetry = onRetry,
                modifier = modifier.testTag("tickets_general_error"),
            )
        }
    }
}

internal fun serverErrorTitleRes(code: String): Int =
    when (code) {
        "bad_request" -> R.string.tickets_error_server_bad_request
        "not_found" -> R.string.tickets_error_server_not_found
        "github_unavailable" -> R.string.tickets_error_server_github_unavailable
        "timeout" -> R.string.tickets_error_server_timeout
        "helper_failed" -> R.string.tickets_error_server_helper_failed
        "issue_changed" -> R.string.tickets_error_issue_changed
        "foreign_author" -> R.string.tickets_error_foreign_author
        "not_mergeable" -> R.string.tickets_error_not_mergeable
        "no_write_permission" -> R.string.tickets_error_no_write_permission
        "draft_failed" -> R.string.tickets_error_server_draft_failed
        "model_unavailable" -> R.string.tickets_error_server_model_unavailable
        else -> R.string.tickets_error_general_title
    }

@Composable
internal fun TicketsStaleBanner(
    staleAt: Long,
    modifier: Modifier = Modifier,
) {
    val statusColors = LocalHermesStatusColors.current
    Surface(
        modifier = modifier.fillMaxWidth().testTag("tickets_stale_banner"),
        color = statusColors.warningContainer,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = TonalDefaults.CardShape,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.Warning,
                contentDescription = null,
                tint = statusColors.warning,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = stringResource(R.string.tickets_stale_banner, formatTicketTime(staleAt)),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
internal fun TicketsSlotsCard(
    state: TicketsSlotsState,
    t3Available: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val statusColors = LocalHermesStatusColors.current
    TonalCard(
        onClick = onClick,
        modifier = modifier.testTag("tickets_slots_card"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            when (state) {
                is TicketsSlotsState.Known -> {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val visibleMax = state.max.coerceIn(0, 8)
                        val dotColor =
                            if (state.used > state.max) {
                                statusColors.warning
                            } else {
                                MaterialTheme.colorScheme.primary
                            }
                        val emptyColor = MaterialTheme.colorScheme.outlineVariant
                        repeat(visibleMax) { index ->
                            Box(
                                modifier =
                                    Modifier
                                        .size(9.dp)
                                        .clip(CircleShape)
                                        .background(if (index < state.used) dotColor else emptyColor),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.tickets_slots_count, state.used, state.max),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.testTag("tickets_slots_text"),
                    )
                }

                TicketsSlotsState.Unknown -> {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.HelpOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text =
                            if (t3Available) {
                                stringResource(R.string.tickets_slots_unknown)
                            } else {
                                stringResource(R.string.tickets_t3_off)
                            },
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.testTag("tickets_slots_unknown_text"),
                    )
                }
            }
            Spacer(modifier = Modifier.weight(1f))
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
internal fun TicketsSlotsDialog(
    state: TicketsSlotsState,
    slots: TicketsSlots?,
    t3Available: Boolean,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.testTag("tickets_slots_dialog_close")) {
                Text(stringResource(R.string.action_close))
            }
        },
        title = { Text(stringResource(R.string.tickets_slots_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                when (state) {
                    is TicketsSlotsState.Known -> {
                        Text(
                            text = stringResource(R.string.tickets_slots_count, state.used, state.max),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                        )
                        val occupants = slots?.occupiedBy.orEmpty()
                        if (occupants.isEmpty()) {
                            Text(
                                text = stringResource(R.string.tickets_slots_empty),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        } else {
                            occupants.forEach { occupant ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = occupant.ticket,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                    )
                                    occupant.status?.takeIf { it.isNotBlank() }?.let { status ->
                                        Text(
                                            text = " · ${threadStatusText(status)}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    TicketsSlotsState.Unknown -> {
                        Text(
                            text =
                                if (t3Available) {
                                    stringResource(R.string.tickets_slots_unknown)
                                } else {
                                    stringResource(R.string.tickets_slots_unknown_detail)
                                },
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        },
    )
}

@Composable
internal fun phaseLabel(phase: TicketsPhase): String =
    stringResource(
        when (phase) {
            TicketsPhase.NEEDS_YOU -> R.string.tickets_phase_needs_you
            TicketsPhase.WORKING -> R.string.tickets_phase_working
            TicketsPhase.PR_OPEN -> R.string.tickets_phase_pr_open
            TicketsPhase.OPEN -> R.string.tickets_phase_open
            TicketsPhase.DONE -> R.string.tickets_phase_done
            TicketsPhase.UNKNOWN -> R.string.tickets_phase_unknown
        },
    )

@Composable
internal fun reasonLabel(reason: TicketsReason): String? =
    when (reason) {
        TicketsReason.NONE -> null
        TicketsReason.QUESTION -> stringResource(R.string.tickets_reason_question)
        TicketsReason.CI_FAILED -> stringResource(R.string.tickets_reason_ci_failed)
        TicketsReason.NO_OPEN_PR -> stringResource(R.string.tickets_reason_no_open_pr)
        TicketsReason.CI_RUNNING -> stringResource(R.string.tickets_reason_ci_running)
        TicketsReason.READY -> stringResource(R.string.tickets_reason_ready)
        TicketsReason.UNKNOWN -> stringResource(R.string.tickets_reason_unknown)
    }

@Composable
internal fun ciLabel(ci: TicketsCiStatus): String =
    stringResource(
        when (ci) {
            TicketsCiStatus.FAILED -> R.string.tickets_ci_failed
            TicketsCiStatus.RUNNING -> R.string.tickets_ci_running
            TicketsCiStatus.PASSED -> R.string.tickets_ci_passed
            TicketsCiStatus.NONE -> R.string.tickets_ci_none
            TicketsCiStatus.UNKNOWN -> R.string.tickets_ci_unknown
        },
    )

@Composable
internal fun threadStatusText(status: String?): String {
    val normalized = status?.trim()?.lowercase().orEmpty()
    return when (normalized) {
        "waiting" -> stringResource(R.string.tickets_thread_status_waiting)
        "running", "preparing", "queued", "starting" -> stringResource(R.string.tickets_thread_status_working)
        "idle" -> stringResource(R.string.tickets_thread_status_idle)
        "done", "completed", "finished" -> stringResource(R.string.tickets_thread_status_done)
        "" -> stringResource(R.string.tickets_thread_status_unknown)
        else -> status!!.trim()
    }
}

@Composable
internal fun ticketRowSubtitle(
    phase: TicketsPhase,
    reason: TicketsReason,
    model: String?,
    pullRequests: List<TicketsPullRequest>,
    labels: List<String>,
): String {
    val parts = mutableListOf<String>()
    reasonLabel(reason)?.let { parts += it }
    when (phase) {
        TicketsPhase.WORKING -> {
            model?.takeIf { it.isNotBlank() }?.let { parts += it }
        }

        TicketsPhase.PR_OPEN -> {
            pullRequests.firstOrNull()?.let { pr ->
                parts += "#${pr.number} · ${ciLabel(TicketsCiStatus.fromWire(pr.ci))}"
            }
        }

        TicketsPhase.OPEN -> {
            if (labels.isNotEmpty()) parts += labels.joinToString(", ")
        }

        TicketsPhase.NEEDS_YOU -> {
            pullRequests.firstOrNull()?.let { pr -> parts += "#${pr.number}" }
        }

        TicketsPhase.DONE, TicketsPhase.UNKNOWN -> {}
    }
    if (parts.isEmpty()) parts += phaseLabel(phase)
    return parts.joinToString(" · ")
}

@Composable
internal fun defaultOpenUrlHandler(): (String) -> Unit {
    val context = LocalContext.current
    val failed = stringResource(R.string.tickets_open_link_failed)
    return { url ->
        if (!openTicketsUrl(context, url)) {
            Toast.makeText(context, failed, Toast.LENGTH_SHORT).show()
        }
    }
}
