package com.m57.hermescontrol.ui.tickets

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.m57.hermescontrol.R
import com.m57.hermescontrol.applock.ModalBottomSheet
import com.m57.hermescontrol.data.model.TicketsCheckItem
import com.m57.hermescontrol.data.model.TicketsCheckResponse
import com.m57.hermescontrol.theme.LocalHermesStatusColors
import com.m57.hermescontrol.ui.common.ExpressiveTextButton
import com.m57.hermescontrol.ui.common.LoadingState
import com.m57.hermescontrol.ui.common.SheetHeader
import com.m57.hermescontrol.ui.common.TonalDefaults

@Composable
internal fun TicketsSetupBanner(
    setup: TicketsSetupState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val issue = primaryTicketsSetupIssue(setup) ?: return
    val statusColors = LocalHermesStatusColors.current
    val text =
        when (issue) {
            TicketsSetupIssue.RESTART_NEEDED -> stringResource(R.string.tickets_setup_banner_restart)
            TicketsSetupIssue.PLUGIN_OUTDATED -> stringResource(R.string.tickets_setup_banner_plugin_outdated)
            TicketsSetupIssue.HELPER_OUTDATED -> stringResource(R.string.tickets_setup_banner_helper_outdated)
            TicketsSetupIssue.OLD_PLUGIN -> stringResource(R.string.tickets_plugin_update_hint)
            TicketsSetupIssue.MISSING_PLUGIN -> stringResource(R.string.tickets_plugin_missing_body)
        }
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(TonalDefaults.CardShape)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(vertical = 4.dp)
                .testTag(
                    if (issue == TicketsSetupIssue.OLD_PLUGIN) {
                        "tickets_plugin_update_hint"
                    } else {
                        "tickets_setup_banner"
                    },
                ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = Icons.Filled.Warning,
            contentDescription = null,
            tint = statusColors.warning,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = statusColors.warning,
            modifier = Modifier.weight(1f),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TicketsChecklistSheet(
    setup: TicketsSetupState,
    check: TicketsCheckResponse?,
    loading: Boolean,
    failure: TicketsFailure?,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState =
        rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        )
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SheetHeader(title = stringResource(R.string.tickets_checklist_title), onClose = onDismiss)
            Text(
                text = stringResource(R.string.tickets_checklist_versions_title),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            val unknown = stringResource(R.string.tickets_checklist_unknown)
            VersionRow(
                label = stringResource(R.string.tickets_checklist_running_version),
                value = setup.runningVersion ?: check?.runningVersion ?: unknown,
            )
            VersionRow(
                label = stringResource(R.string.tickets_checklist_installed_version),
                value = setup.installedVersion ?: check?.installedVersion ?: unknown,
            )
            VersionRow(
                label = stringResource(R.string.tickets_checklist_helper_version),
                value =
                    stringResource(
                        R.string.tickets_checklist_helper_value,
                        setup.helperVersion ?: check?.helperVersion ?: unknown,
                        setup.requiredHelperVersion ?: check?.requiredHelperVersion ?: unknown,
                    ),
            )
            setup.issues.forEach { issue ->
                SetupIssueRow(issue)
            }
            Text(
                text = stringResource(R.string.tickets_checklist_checks_title),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 4.dp),
            )
            when {
                loading && check == null -> {
                    LoadingState(modifier = Modifier.fillMaxWidth().heightIn(max = 120.dp))
                }

                failure != null && check == null -> {
                    val message =
                        when {
                            failure is TicketsFailure.PluginMissing &&
                                TicketsSetupIssue.OLD_PLUGIN in setup.issues -> {
                                stringResource(R.string.tickets_checklist_next_old_plugin)
                            }

                            failure is TicketsFailure.PluginMissing -> {
                                stringResource(R.string.tickets_checklist_checks_missing)
                            }

                            failure is TicketsFailure.DevUnreachable -> {
                                stringResource(R.string.tickets_dev_unreachable_title)
                            }

                            else -> {
                                stringResource(R.string.tickets_checklist_load_failed)
                            }
                        }
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = LocalHermesStatusColors.current.warning,
                        modifier = Modifier.testTag("tickets_checklist_failure"),
                    )
                    ExpressiveTextButton(
                        onClick = onRetry,
                        modifier = Modifier.testTag("tickets_checklist_retry"),
                    ) {
                        Text(stringResource(R.string.action_retry))
                    }
                }

                check != null -> {
                    if (check.checks.isEmpty()) {
                        Text(
                            text =
                                if (check.ok) {
                                    stringResource(R.string.tickets_checklist_all_ok)
                                } else {
                                    stringResource(R.string.tickets_checklist_load_failed)
                                },
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    check.checks.forEach { item -> CheckRow(item) }
                    ExpressiveTextButton(
                        onClick = onRetry,
                        modifier = Modifier.testTag("tickets_checklist_retry"),
                    ) {
                        Text(stringResource(R.string.action_retry))
                    }
                }
            }
        }
    }
}

@Composable
private fun VersionRow(
    label: String,
    value: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun SetupIssueRow(issue: TicketsSetupIssue) {
    val statusColors = LocalHermesStatusColors.current
    val titleRes =
        when (issue) {
            TicketsSetupIssue.RESTART_NEEDED -> R.string.tickets_checklist_issue_restart
            TicketsSetupIssue.PLUGIN_OUTDATED -> R.string.tickets_checklist_issue_plugin_outdated
            TicketsSetupIssue.HELPER_OUTDATED -> R.string.tickets_checklist_issue_helper_outdated
            TicketsSetupIssue.OLD_PLUGIN -> R.string.tickets_checklist_issue_old_plugin
            TicketsSetupIssue.MISSING_PLUGIN -> R.string.tickets_checklist_issue_missing
        }
    val nextRes =
        when (issue) {
            TicketsSetupIssue.RESTART_NEEDED -> R.string.tickets_checklist_next_restart
            TicketsSetupIssue.PLUGIN_OUTDATED -> R.string.tickets_checklist_next_plugin_outdated
            TicketsSetupIssue.HELPER_OUTDATED -> R.string.tickets_checklist_next_helper_outdated
            TicketsSetupIssue.OLD_PLUGIN -> R.string.tickets_checklist_next_old_plugin
            TicketsSetupIssue.MISSING_PLUGIN -> R.string.tickets_checklist_next_missing
        }
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(vertical = 2.dp)
                .testTag("tickets_checklist_issue_${issue.name.lowercase()}"),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.Warning,
                contentDescription = null,
                tint = statusColors.warning,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = stringResource(titleRes),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = statusColors.warning,
            )
        }
        Text(
            text = stringResource(R.string.tickets_checklist_next_step, stringResource(nextRes)),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun CheckRow(item: TicketsCheckItem) {
    val statusColors = LocalHermesStatusColors.current
    val label = ticketCheckNameLabel(item.name)
    Column(
        modifier = Modifier.fillMaxWidth().testTag("tickets_checklist_check_${item.name}"),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = if (item.ok) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                contentDescription = null,
                tint = if (item.ok) statusColors.success else statusColors.warning,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = if (label != null) "$label: ${item.message}" else item.message,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        item.nextStep?.takeIf { it.isNotBlank() && !item.ok }?.let { step ->
            Text(
                text = stringResource(R.string.tickets_checklist_next_step, step),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ticketCheckNameLabel(name: String): String? =
    when (name) {
        "helper" -> stringResource(R.string.tickets_checklist_check_helper)
        "t3" -> stringResource(R.string.tickets_checklist_check_t3)
        "gh" -> stringResource(R.string.tickets_checklist_check_gh)
        "projects" -> stringResource(R.string.tickets_checklist_check_projects)
        "models" -> stringResource(R.string.tickets_checklist_check_models)
        else -> null
    }
