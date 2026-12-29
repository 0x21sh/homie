package com.m57.hermescontrol.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.GroupAdd
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.m57.hermescontrol.R
import com.m57.hermescontrol.applock.ModalBottomSheet
import com.m57.hermescontrol.data.model.BotAvatarMeta
import com.m57.hermescontrol.data.model.BotIcon
import com.m57.hermescontrol.data.model.ProfileInfo
import com.m57.hermescontrol.ui.bots.group.HOSTED_ROOM_MAX_MEMBERS
import com.m57.hermescontrol.ui.bots.group.RemoteBot
import com.m57.hermescontrol.ui.bots.group.RemoteBotSource
import com.m57.hermescontrol.ui.bots.group.components.RemoteBotsSection
import com.m57.hermescontrol.ui.bots.group.components.rememberRemoteBotPicker
import com.m57.hermescontrol.ui.bots.groupDraft
import com.m57.hermescontrol.ui.common.ExpressiveButton
import com.m57.hermescontrol.ui.common.HermesTooltip
import com.m57.hermescontrol.ui.common.SheetHeader
import com.m57.hermescontrol.ui.common.SheetRow
import com.m57.hermescontrol.ui.common.TonalDefaults
import com.m57.hermescontrol.ui.common.TonalDivider
import com.m57.hermescontrol.ui.common.ExpressiveIconButton as IconButton

/** Fork (homie): the tonal "new message" button, as tall as the apps button beside the search. */
internal val HomeNewMessageButtonSize = 48.dp
internal val HomeNewMessageButtonShape = RoundedCornerShape(14.dp)

/**
 * Fork (homie): tonal pencil button right of the home search field. Opens the bot picker;
 * hidden by the caller when there is no bot to write to.
 */
@Composable
internal fun HomeNewMessageButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = stringResource(R.string.home_new_message)
    Box(
        modifier =
            modifier
                .size(HomeNewMessageButtonSize)
                .clip(HomeNewMessageButtonShape)
                .background(MaterialTheme.colorScheme.primaryContainer)
                .clickable(role = Role.Button, onClickLabel = label, onClick = onClick)
                .semantics { contentDescription = label }
                .testTag("home_new_message"),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Filled.Edit,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
        )
    }
}

/**
 * Fork (homie): compact bot picker behind [HomeNewMessageButton]. One tap on a bot is the whole
 * choice: the sheet closes and [onPick] opens that bot's chat ready to type. No check, no OK.
 * The round button in the header turns the same sheet into the group form and back.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HomeNewMessageSheet(
    profiles: List<ProfileInfo>,
    avatarFor: (ProfileInfo) -> BotAvatarMeta?,
    iconFor: (ProfileInfo) -> BotIcon?,
    onPick: (ProfileInfo) -> Unit,
    onDismiss: () -> Unit,
    existingGroupNames: List<String> = emptyList(),
    creatingGroup: Boolean = false,
    remoteBotSource: RemoteBotSource? = null,
    allowGroupChat: Boolean = true,
    seatableProfiles: Set<String>? = null,
    onCreateGroup: (name: String, botNames: List<String>, remoteBots: List<RemoteBot>) -> Unit = { _, _, _ -> },
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        HomeNewMessageContent(
            profiles,
            avatarFor,
            iconFor,
            onPick,
            onDismiss,
            existingGroupNames,
            creatingGroup,
            remoteBotSource,
            allowGroupChat,
            seatableProfiles,
            onCreateGroup,
        )
    }
}

@Composable
private fun ColumnScope.HomeNewMessageContent(
    profiles: List<ProfileInfo>,
    avatarFor: (ProfileInfo) -> BotAvatarMeta?,
    iconFor: (ProfileInfo) -> BotIcon?,
    onPick: (ProfileInfo) -> Unit,
    onDismiss: () -> Unit,
    existingGroupNames: List<String>,
    creatingGroup: Boolean,
    remoteBotSource: RemoteBotSource?,
    allowGroupChat: Boolean,
    seatableProfiles: Set<String>?,
    onCreateGroup: (name: String, botNames: List<String>, remoteBots: List<RemoteBot>) -> Unit,
) {
    // A picker that only starts a call never creates a group, so its group state stays off.
    var groupMode by remember(allowGroupChat) { mutableStateOf(false) }
    var selectedBots by remember { mutableStateOf(emptySet<String>()) }
    var groupName by remember { mutableStateOf("") }
    val scheme = MaterialTheme.colorScheme
    val groupCandidates =
        remember(profiles, seatableProfiles) {
            if (seatableProfiles == null) profiles else profiles.filter { it.name in seatableProfiles }
        }
    // With a single bot of its own, another machine's is what makes a group possible.
    val picker =
        rememberRemoteBotPicker(
            remoteBotSource,
            load =
                allowGroupChat && (groupMode || groupCandidates.size < 2),
        )
    val canGroup = groupCandidates.size >= 2 || picker?.machines?.isNotEmpty() == true
    val shownProfiles = if (groupMode) groupCandidates else profiles

    SheetHeader(
        title = stringResource(if (groupMode) R.string.home_new_group else R.string.home_new_message),
        onClose = onDismiss,
        // A group needs two bots, so with a single one there is nothing to switch to.
        actions = {
            if (allowGroupChat && canGroup) {
                HomeGroupModeButton(active = groupMode, enabled = !creatingGroup) {
                    groupMode = !groupMode
                }
            }
        },
    )
    LazyColumn(
        modifier = Modifier.fillMaxWidth().weight(1f, fill = false).testTag("home_new_message_sheet"),
        contentPadding = PaddingValues(bottom = if (groupMode) 8.dp else 24.dp),
    ) {
        items(shownProfiles, key = { it.name }) { profile ->
            val isSelected = groupMode && profile.name in selectedBots
            SheetRow(
                label = profile.effectiveTitle,
                enabled = !creatingGroup,
                onClick = {
                    when {
                        !groupMode -> {
                            onPick(profile)
                        }

                        isSelected -> {
                            selectedBots -= profile.name
                        }

                        else -> {
                            val remoteCount = picker?.selected.orEmpty().size
                            if (selectedBots.size + remoteCount < HOSTED_ROOM_MAX_MEMBERS) {
                                selectedBots += profile.name
                            }
                        }
                    }
                },
                modifier =
                    Modifier
                        // The bubble shows the choice, so the row keeps its colour but still announces it.
                        .semantics { selected = isSelected }
                        .testTag("home_new_message_bot_${profile.name}"),
                leading = {
                    HomeBotAvatar(
                        profile = profile,
                        avatar = avatarFor(profile),
                        mobileIcon = iconFor(profile),
                        motion = null,
                    )
                },
                trailing = {
                    if (groupMode) {
                        Icon(
                            if (isSelected) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                            contentDescription = null,
                            tint = if (isSelected) scheme.primary else scheme.outline,
                        )
                    }
                },
            )
        }
        if (groupMode && picker != null && picker.machines.isNotEmpty()) {
            item(key = "remote_bots") { RemoteBotsSection(picker, enabled = !creatingGroup) }
        }
    }
    if (groupMode) {
        // Hidden or removed bots must not stay members just because they were tapped earlier.
        val members = selectedBots.filterTo(LinkedHashSet()) { name -> groupCandidates.any { it.name == name } }
        HomeGroupForm(
            name = groupName,
            onNameChange = { groupName = it },
            members = members,
            remoteBots = picker?.selected.orEmpty(),
            existingGroupNames = existingGroupNames,
            creating = creatingGroup,
            onCreate = onCreateGroup,
        )
    }
}

/** Round group switch in the sheet header; red while the group form is open. */
@Composable
private fun HomeGroupModeButton(
    active: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val label = stringResource(R.string.bots_action_create_group)
    HermesTooltip(label) {
        IconButton(
            onClick = onClick,
            enabled = enabled,
            shape = CircleShape,
            colors =
                IconButtonDefaults.iconButtonColors(
                    containerColor = if (active) scheme.error else scheme.surfaceContainerHigh,
                    contentColor = if (active) scheme.onError else scheme.onSurface,
                ),
            modifier = Modifier.semantics { selected = active }.testTag("home_group_mode"),
        ) {
            Icon(Icons.Outlined.GroupAdd, contentDescription = label)
        }
    }
}

@Composable
private fun HomeGroupForm(
    name: String,
    onNameChange: (String) -> Unit,
    members: Set<String>,
    remoteBots: List<RemoteBot>,
    existingGroupNames: List<String>,
    creating: Boolean,
    onCreate: (name: String, botNames: List<String>, remoteBots: List<RemoteBot>) -> Unit,
) {
    val draft = groupDraft(name, members + remoteBots.map { it.label }, existingGroupNames)
    val focusManager = LocalFocusManager.current
    TonalDivider()
    Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 16.dp)) {
        OutlinedTextField(
            value = name,
            onValueChange = onNameChange,
            modifier = Modifier.fillMaxWidth().testTag("home_group_name"),
            enabled = !creating,
            label = { Text(stringResource(R.string.bots_create_group_name_label)) },
            placeholder = {
                Text(draft.name.ifBlank { stringResource(R.string.bots_create_group_name_placeholder) }, maxLines = 1)
            },
            supportingText = {
                Text(
                    stringResource(
                        if (draft.duplicateName) R.string.group_name_exists else R.string.bots_create_group_select_bots,
                    ),
                )
            },
            isError = draft.duplicateName,
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
            shape = TonalDefaults.FieldShape,
        )
        ExpressiveButton(
            onClick = { onCreate(draft.name, members.toList(), remoteBots) },
            enabled = draft.isValid && !creating && members.size + remoteBots.size <= HOSTED_ROOM_MAX_MEMBERS,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp).testTag("home_group_create"),
        ) {
            Text(stringResource(R.string.bots_create_group_button))
        }
    }
}
