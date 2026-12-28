package com.m57.hermescontrol.ui.bots.group.components

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Computer
import androidx.compose.material.icons.outlined.Lan
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.m57.hermescontrol.R
import com.m57.hermescontrol.applock.AlertDialog
import com.m57.hermescontrol.ui.bots.group.MachineCheck
import com.m57.hermescontrol.ui.bots.group.PeerJoinNotice
import com.m57.hermescontrol.ui.bots.group.REASON_NO_BOTS
import com.m57.hermescontrol.ui.bots.group.REASON_SAME_GATEWAY
import com.m57.hermescontrol.ui.bots.group.REASON_UNCONFIRMED
import com.m57.hermescontrol.ui.bots.group.REASON_UNREADABLE
import com.m57.hermescontrol.ui.bots.group.RemoteBot
import com.m57.hermescontrol.ui.bots.group.RemoteBotPicker
import com.m57.hermescontrol.ui.bots.group.RemoteBotSource
import com.m57.hermescontrol.ui.bots.group.RemoteMachine
import com.m57.hermescontrol.ui.common.SheetRow
import com.m57.hermescontrol.ui.common.ExpressiveCircularProgressIndicator as CircularProgressIndicator
import com.m57.hermescontrol.ui.common.ExpressiveTextButton as TextButton

/**
 * Fork (homie): the picker for a group form. Its machines are read once [load] is true; null when the
 * gateway cannot seat Bots of other machines.
 */
@Composable
internal fun rememberRemoteBotPicker(
    source: RemoteBotSource?,
    load: Boolean,
): RemoteBotPicker? {
    val scope = rememberCoroutineScope()
    val picker = remember(source) { source?.let { RemoteBotPicker(scope, it) } }
    LaunchedEffect(picker, load) {
        if (load && picker != null && picker.machines.isEmpty()) picker.load()
    }
    return picker
}

/** Fork (homie): "Bot from another machine". A machine is asked first; only Bots it lends can be picked. */
@Composable
internal fun RemoteBotsSection(
    picker: RemoteBotPicker,
    enabled: Boolean = true,
) {
    Column(Modifier.fillMaxWidth()) {
        SheetRow(
            label = stringResource(R.string.remote_bot_option),
            icon = Icons.Outlined.Lan,
            enabled = enabled,
            onClick = { picker.expanded = !picker.expanded },
            trailing = {
                Icon(
                    if (picker.expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = null,
                )
            },
            modifier = Modifier.testTag("remote_bot_option"),
        )
        if (picker.expanded) {
            picker.machines.forEach { machine -> MachineRows(picker, machine, enabled) }
        }
    }
}

@Composable
private fun MachineRows(
    picker: RemoteBotPicker,
    machine: RemoteMachine,
    enabled: Boolean,
) {
    val check = picker.checks[machine.connectionId]
    SheetRow(
        label = machine.label,
        icon = Icons.Outlined.Computer,
        enabled = enabled,
        supporting =
            when (check) {
                null -> stringResource(R.string.remote_bot_tap_to_check)
                MachineCheck.Checking -> stringResource(R.string.remote_bot_checking)
                else -> null
            },
        onClick = { picker.check(machine) },
        trailing = {
            if (check == MachineCheck.Checking) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
            }
        },
        modifier = Modifier.testTag("remote_machine_${machine.connectionId}"),
    )
    when (check) {
        is MachineCheck.Refused -> {
            MachineReason(check.reason, "remote_reason_${machine.connectionId}")
        }

        is MachineCheck.Lends -> {
            check.reason?.let { MachineReason(it, "remote_reason_${machine.connectionId}") }
            check.bots.forEach { bot -> RemoteBotRow(picker, bot, enabled) }
        }

        else -> {}
    }
}

@Composable
private fun MachineReason(
    reason: String,
    tag: String,
) {
    Text(
        text = peerReasonText(reason),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.error,
        modifier = Modifier.fillMaxWidth().padding(start = 56.dp, end = 20.dp, bottom = 8.dp).testTag(tag),
    )
}

@Composable
private fun RemoteBotRow(
    picker: RemoteBotPicker,
    bot: RemoteBot,
    enabled: Boolean,
) {
    val picked = picker.selected.any { it.key == bot.key }
    SheetRow(
        label = bot.title,
        supporting = "@${bot.profile}",
        enabled = enabled,
        onClick = { picker.toggle(bot) },
        leading = {
            Icon(
                if (picked) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                contentDescription = null,
                tint = if (picked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                modifier = Modifier.padding(start = 20.dp).size(22.dp),
            )
        },
        modifier = Modifier.testTag("remote_bot_${bot.key}"),
    )
}

/** The gateway's reason code in words; a code is never shown raw. */
@Composable
internal fun peerReasonText(reason: String): String {
    val known = peerReasonRes(reason)
    // A refusal without a code arrives as the gateway's own sentence.
    return when {
        known != null -> stringResource(known)
        ' ' in reason -> reason
        else -> stringResource(R.string.remote_bot_reason_other)
    }
}

@StringRes
internal fun peerReasonRes(reason: String): Int? =
    when (reason) {
        "unreachable", "peer_unreachable", "offline" -> {
            R.string.remote_bot_reason_unreachable
        }

        "asleep" -> {
            R.string.remote_bot_reason_asleep
        }

        "sign_in_required", "ssh_auth_failed", "ssh_host_key_changed", "ssh_interactive_auth" -> {
            R.string.remote_bot_reason_sign_in
        }

        "member_update_required", "peer_target_unsupported", "text_only_required", "room_link_unavailable",
        "ssh_unsupported_platform",
        -> {
            R.string.remote_bot_reason_update
        }

        "machine_removed" -> {
            R.string.remote_bot_reason_removed
        }

        "gateway_roomlink_secret_unavailable" -> {
            R.string.remote_bot_reason_room_key
        }

        "durable_run_storage_required" -> {
            R.string.remote_bot_reason_run_storage
        }

        "execution_policy_unsupported" -> {
            R.string.remote_bot_reason_approvals
        }

        "api_server_required" -> {
            R.string.remote_bot_reason_api_server
        }

        "persistent_process_required" -> {
            R.string.remote_bot_reason_background
        }

        "endpoint_required" -> {
            R.string.remote_bot_reason_address
        }

        "peer_target_mismatch", "peer_gateway_changed" -> {
            R.string.remote_bot_reason_changed
        }

        "access_lapsed", "access_revoked", "access_unverified" -> {
            R.string.remote_bot_reason_access
        }

        "profile_unknown" -> {
            R.string.remote_bot_reason_profile_gone
        }

        REASON_SAME_GATEWAY, "local_connection" -> {
            R.string.remote_bot_reason_same_gateway
        }

        REASON_NO_BOTS -> {
            R.string.remote_bot_reason_no_bots
        }

        REASON_UNREADABLE -> {
            R.string.remote_bot_reason_unreadable
        }

        REASON_UNCONFIRMED -> {
            R.string.remote_bot_reason_unconfirmed
        }

        else -> {
            null
        }
    }

/** Fork (homie): why a Bot of another machine is not in the group; nothing fails silently. */
@Composable
internal fun PeerJoinNoticeDialog(
    notice: PeerJoinNotice,
    onDismiss: () -> Unit,
    onOpenGroup: ((roomId: String) -> Unit)? = null,
) {
    val roomId = notice.roomId
    val lines =
        notice.failures.map { stringResource(R.string.remote_bot_failure_line, it.label, peerReasonText(it.reason)) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(
                    if (roomId == null) R.string.remote_bot_not_created else R.string.remote_bot_not_joined,
                ),
            )
        },
        text = { Text(lines.joinToString("\n"), modifier = Modifier.testTag("peer_join_notice")) },
        confirmButton = {
            if (roomId != null && onOpenGroup != null) {
                TextButton(onClick = { onOpenGroup(roomId) }) {
                    Text(stringResource(R.string.remote_bot_open_group))
                }
            } else {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_ok)) }
            }
        },
        dismissButton =
            if (roomId != null && onOpenGroup != null) {
                { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) } }
            } else {
                null
            },
    )
}
