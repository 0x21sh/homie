package com.m57.hermescontrol.ui.bots

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.m57.hermescontrol.R
import com.m57.hermescontrol.applock.AlertDialog
import com.m57.hermescontrol.data.model.ProfileInfo
import com.m57.hermescontrol.ui.bots.group.HOSTED_ROOM_MAX_MEMBERS
import com.m57.hermescontrol.ui.bots.group.HOSTED_ROOM_MIN_MEMBERS
import com.m57.hermescontrol.ui.bots.group.RemoteBot
import com.m57.hermescontrol.ui.bots.group.RemoteBotSource
import com.m57.hermescontrol.ui.bots.group.components.RemoteBotsSection
import com.m57.hermescontrol.ui.bots.group.components.rememberRemoteBotPicker
import com.m57.hermescontrol.ui.common.BotAvatar
import com.m57.hermescontrol.ui.common.ExpressiveButton as Button
import com.m57.hermescontrol.ui.common.ExpressiveCircularProgressIndicator as CircularProgressIndicator
import com.m57.hermescontrol.ui.common.ExpressiveTextButton as TextButton
import com.m57.hermescontrol.ui.common.HapticCheckbox as Checkbox

/** What a hosted room form would create; shared by [CreateHostedRoomDialog] and the home sheet. */
internal data class GroupDraft(
    val name: String,
    val duplicateName: Boolean,
    val isValid: Boolean,
)

/** A blank name falls back to the member names; a room needs two bots and an unused name. */
internal fun groupDraft(
    input: String,
    selectedBots: Set<String>,
    existingGroupNames: List<String>,
): GroupDraft {
    val name = input.trim().ifBlank { selectedBots.joinToString(", ") }
    val duplicate = existingGroupNames.any { it.equals(name, ignoreCase = true) }
    return GroupDraft(name, duplicate, isValid = selectedBots.size >= 2 && name.isNotBlank() && !duplicate)
}

/** Creates a hosted room with the members the gateway can seat; no local group fallback exists. */
@Composable
fun CreateHostedRoomDialog(
    availableBots: List<ProfileInfo>,
    onDismiss: () -> Unit,
    onCreateRoom: (roomName: String, selectedBotNames: List<String>, remoteBots: List<RemoteBot>) -> Unit,
    initialBot: String? = null,
    existingRoomNames: List<String> = emptyList(),
    seatableProfiles: Set<String>? = null,
    remoteBotSource: RemoteBotSource? = null,
    creating: Boolean = false,
    error: String? = null,
) {
    val seatableBots =
        remember(availableBots, seatableProfiles) {
            if (seatableProfiles == null) {
                availableBots
            } else {
                availableBots.filter { it.name in seatableProfiles }
            }
        }
    val canSelectInitial = initialBot != null && (seatableProfiles == null || initialBot in seatableProfiles)
    var roomName by remember { mutableStateOf("") }
    var selectedBots by remember(initialBot, seatableProfiles) {
        mutableStateOf(if (canSelectInitial) setOfNotNull(initialBot) else emptySet())
    }

    val picker = rememberRemoteBotPicker(remoteBotSource, load = true)
    val remoteBots = picker?.selected.orEmpty()
    val memberNames = selectedBots + remoteBots.map { it.label }
    val atLimit = memberNames.size >= HOSTED_ROOM_MAX_MEMBERS

    val defaultPlaceholder =
        if (memberNames.isNotEmpty()) {
            memberNames.joinToString(", ")
        } else {
            stringResource(R.string.bots_create_group_name_placeholder)
        }

    val draft = groupDraft(roomName, memberNames, existingRoomNames)
    val duplicateName = draft.duplicateName
    val isValid = draft.isValid && memberNames.size in HOSTED_ROOM_MIN_MEMBERS..HOSTED_ROOM_MAX_MEMBERS

    AlertDialog(
        onDismissRequest = { if (!creating) onDismiss() },
        title = {
            Text(
                text = stringResource(R.string.bots_create_group_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = roomName,
                    onValueChange = { roomName = it },
                    enabled = !creating,
                    label = { Text(stringResource(R.string.bots_create_group_name_label)) },
                    placeholder = { Text(defaultPlaceholder) },
                    singleLine = true,
                    isError = duplicateName,
                    supportingText =
                        if (duplicateName) {
                            { Text(stringResource(R.string.group_name_exists)) }
                        } else {
                            null
                        },
                    modifier = Modifier.fillMaxWidth().testTag("hosted_room_name_field"),
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = stringResource(R.string.bots_create_group_select_bots),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                if (seatableProfiles != null && seatableBots.isEmpty() && picker?.machines.isNullOrEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.hosted_create_no_seatable_bots),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .height(if (picker?.expanded == true) 420.dp else 240.dp)
                            .verticalScroll(rememberScrollState()),
                ) {
                    seatableBots.forEach { bot ->
                        val isChecked = selectedBots.contains(bot.name)
                        val locked = bot.name == initialBot && canSelectInitial
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = !creating && !locked && (isChecked || !atLimit)) {
                                        selectedBots =
                                            if (isChecked) {
                                                selectedBots - bot.name
                                            } else {
                                                selectedBots + bot.name
                                            }
                                    }.padding(vertical = 4.dp)
                                    .testTag("hosted_room_member_${bot.name}"),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = isChecked,
                                enabled = !creating && !locked && (isChecked || !atLimit),
                                onCheckedChange = { checked ->
                                    selectedBots =
                                        if (checked) {
                                            selectedBots + bot.name
                                        } else {
                                            selectedBots - bot.name
                                        }
                                },
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            BotAvatar(
                                name = bot.name,
                                avatar = bot.displayAvatarMeta,
                                size = 28.dp,
                                showPresence = false,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = bot.effectiveTitle,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = "@${bot.name}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    if (picker != null && picker.machines.isNotEmpty()) {
                        RemoteBotsSection(picker, enabled = !creating)
                    }
                }
                if (error != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.testTag("hosted_room_create_error"),
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (isValid && !creating) {
                        onCreateRoom(draft.name, selectedBots.toList(), remoteBots)
                    }
                },
                enabled = isValid && !creating,
                modifier = Modifier.testTag("hosted_room_create_confirm"),
            ) {
                if (creating) {
                    CircularProgressIndicator(
                        modifier = Modifier.padding(end = 8.dp).size(18.dp),
                        strokeWidth = 2.dp,
                    )
                }
                Text(stringResource(R.string.bots_create_group_button))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !creating) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}
