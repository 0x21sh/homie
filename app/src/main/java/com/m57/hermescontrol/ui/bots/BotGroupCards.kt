package com.m57.hermescontrol.ui.bots

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.m57.hermescontrol.R
import com.m57.hermescontrol.applock.AlertDialog
import com.m57.hermescontrol.applock.DropdownMenu
import com.m57.hermescontrol.data.model.BotAvatarMeta
import com.m57.hermescontrol.data.model.ModelRoute
import com.m57.hermescontrol.data.model.ProfileInfo
import com.m57.hermescontrol.data.model.profileReasoningChoices
import com.m57.hermescontrol.data.ws.HostedRoom
import com.m57.hermescontrol.ui.common.BotAvatar
import com.m57.hermescontrol.ui.common.Card
import com.m57.hermescontrol.ui.common.HermesIconButton
import com.m57.hermescontrol.ui.common.SheetRow
import com.m57.hermescontrol.ui.common.TonalDefaults
import com.m57.hermescontrol.ui.common.extractInitials
import com.m57.hermescontrol.ui.model.components.ModelPickerDialog
import com.m57.hermescontrol.ui.common.ExpressiveButton as Button
import com.m57.hermescontrol.ui.common.ExpressiveTextButton as TextButton
import com.m57.hermescontrol.ui.common.HapticDropdownMenuItem as DropdownMenuItem
import com.m57.hermescontrol.ui.common.HapticRadioButton as RadioButton

@Composable
internal fun BotEditorDialogs(
    original: ProfileInfo,
    viewModel: BotsViewModel,
    onDismiss: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val bot = findIconProfile(original, state.profiles) ?: original
    var showIconPicker by remember(original.name) { mutableStateOf(false) }
    val owner = state.connectionOwner
    var showModelPicker by remember(owner, original.name) { mutableStateOf(false) }
    var reasoningRoute by remember(owner, original.name) { mutableStateOf<ModelRoute?>(null) }

    EditBotBottomSheet(
        bot = bot,
        state = state,
        onChangeIcon = {
            viewModel.clearEditIconError()
            showIconPicker = true
        },
        onDismiss = { onDismiss() },
        onSave = { title, description, color, imageUrl, removeAvatar ->
            viewModel.updateBotMeta(bot.name, title, description, color, imageUrl, removeAvatar) {
                onDismiss()
            }
        },
        onDelete = {
            viewModel.deleteBot(bot.name) {
                onDismiss()
            }
        },
        onEditModel = {
            viewModel.loadModelOptions()
            showModelPicker = true
        },
    )

    if (showIconPicker) {
        BotIconPickerDialog(
            state = state,
            ownName = bot.name,
            selected = state.iconFor(bot.name),
            onSelect = { icon ->
                if (icon != null) viewModel.changeBotIcon(bot, icon) { showIconPicker = false }
            },
            onDismiss = { showIconPicker = false },
        )
    }

    if (showModelPicker && owner != null) {
        val route = reasoningRoute
        val choices =
            state.modelProviders
                .firstOrNull { it.slug == route?.provider }
                ?.capabilities
                ?.get(route?.model)
                ?.profileReasoningChoices()
                .orEmpty()

        fun saveModel(
            selection: ModelRoute,
            effort: String?,
            saveEffort: Boolean = true,
        ) {
            viewModel.updateBotModel(owner, bot.name, selection, effort, saveEffort) {
                reasoningRoute = null
                showModelPicker = false
            }
        }

        ModelPickerDialog(
            providers = state.modelProviders,
            title = stringResource(R.string.bots_model_label),
            isLoading = state.isLoadingModelOptions && state.modelProviders.isEmpty(),
            pinnedModels = state.modelPickerPinned,
            onPinToggle = viewModel::togglePinModel,
            currentModel = bot.model?.let { model -> bot.provider?.let { "$it/$model" } ?: model },
            onSelect = { provider, model ->
                if (!state.isSavingBotModel) {
                    val selection = ModelRoute(model, provider)
                    val capabilities =
                        state.modelProviders.firstOrNull { it.slug == provider }?.capabilities?.get(
                            model,
                        )
                    if (capabilities?.profileReasoningChoices().isNullOrEmpty()) {
                        saveModel(selection, null, saveEffort = false)
                    } else {
                        reasoningRoute = selection
                    }
                }
            },
            onDismiss = { if (!state.isSavingBotModel) showModelPicker = false },
        )
        if (route != null && choices.isNotEmpty()) {
            ProfileReasoningDialog(
                model = route.model,
                choices = choices,
                saved = viewModel.savedModelReasoning(owner, bot.name, route)?.takeIf { it in choices },
                saving = state.isSavingBotModel,
                onSelect = { saveModel(route, it) },
                onDismiss = { if (!state.isSavingBotModel) reasoningRoute = null },
            )
        }
    }
}

@Composable
private fun ProfileReasoningDialog(
    model: String,
    choices: List<String>,
    saved: String?,
    saving: Boolean,
    onSelect: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.kanban_reasoning_effort)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(model)
                (listOf(null) + choices).forEach { effort ->
                    SheetRow(
                        label =
                            stringResource(
                                when (effort) {
                                    "none" -> R.string.chat_reasoning_none_label
                                    "minimal" -> R.string.kanban_effort_minimal
                                    "low" -> R.string.kanban_effort_low
                                    "medium" -> R.string.kanban_effort_medium
                                    "high" -> R.string.kanban_effort_high
                                    "xhigh" -> R.string.kanban_effort_xhigh
                                    "max" -> R.string.kanban_effort_max
                                    "ultra" -> R.string.kanban_effort_ultra
                                    else -> R.string.chat_reasoning_default
                                },
                            ),
                        selected = effort == saved,
                        leading = { RadioButton(selected = effort == saved, onClick = null, enabled = !saving) },
                        enabled = !saving,
                        onClick = { onSelect(effort) },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, enabled = !saving) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}

@Composable
internal fun DisbandGroupDialog(
    groupName: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.bots_group_disband_confirm_title, groupName),
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Text(stringResource(R.string.bots_group_disband_confirm_msg))
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors =
                    ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
            ) {
                Text(stringResource(R.string.bots_group_disband))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
internal fun GroupLeadingIcon(
    hosted: Boolean,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color =
            if (hosted) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh
            },
        modifier = modifier.size(42.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Filled.Group,
                contentDescription = null,
                tint =
                    if (hosted) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

/**
 * A small member chip. The initials fallback is sized in dp rather than sp so it cannot
 * clip out of the circle at large font scales (the text is decorative identity, not content).
 */
@Composable
private fun MemberAvatar(
    name: String,
    avatar: BotAvatarMeta?,
    modifier: Modifier = Modifier,
) {
    val hasVisual = !avatar?.image_url.isNullOrBlank() || avatar?.icon != null
    if (hasVisual) {
        BotAvatar(
            name = name,
            avatar = avatar,
            size = 22.dp,
            showPresence = false,
            modifier = modifier,
        )
        return
    }
    val fontSize = with(LocalDensity.current) { 8.dp.toSp() }
    Box(
        modifier =
            modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = extractInitials(name),
            color = MaterialTheme.colorScheme.onBackground,
            fontSize = fontSize,
            lineHeight = fontSize,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun MemberAvatarRow(
    entries: List<Pair<String, BotAvatarMeta?>>,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        entries.take(4).forEach { (label, avatar) ->
            MemberAvatar(name = label, avatar = avatar)
        }
        if (entries.size > 4) {
            Text(
                text = "+${entries.size - 4}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun GroupCardMenu(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onDisbandClick: () -> Unit,
    testTag: String,
) {
    Box {
        HermesIconButton(
            imageVector = Icons.Filled.MoreVert,
            label = stringResource(R.string.bots_group_disband),
            onClick = { onExpandedChange(true) },
            modifier = Modifier.testTag(testTag),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { onExpandedChange(false) }) {
            DropdownMenuItem(
                text = {
                    Text(
                        text = stringResource(R.string.bots_group_disband),
                        color = MaterialTheme.colorScheme.error,
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                    )
                },
                onClick = {
                    onExpandedChange(false)
                    onDisbandClick()
                },
            )
        }
    }
}

@Composable
internal fun GroupCard(
    group: GroupInfo,
    onClick: () -> Unit,
    onDisbandClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var menuOpen by remember { mutableStateOf(false) }
    Card(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(TonalDefaults.CardShape)
                .clickable(onClick = onClick)
                .testTag("group_card_${group.name}"),
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GroupLeadingIcon(hosted = false)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = group.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.bots_group_members_count, group.members.size),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (group.members.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    MemberAvatarRow(
                        entries = group.members.map { it.name to it.displayAvatarMeta },
                    )
                }
            }
            GroupCardMenu(
                expanded = menuOpen,
                onExpandedChange = { menuOpen = it },
                onDisbandClick = onDisbandClick,
                testTag = "group_disband_button_${group.name}",
            )
        }
    }
}

@Composable
internal fun HostedRoomCard(
    room: HostedRoom,
    profilesByName: Map<String, ProfileInfo>,
    canDisband: Boolean,
    onClick: () -> Unit,
    onDisbandClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var menuOpen by remember { mutableStateOf(false) }
    Card(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(TonalDefaults.CardShape)
                .clickable(onClick = onClick)
                .testTag("hosted_room_card_${room.roomId}"),
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GroupLeadingIcon(hosted = true)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = room.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.bots_group_members_count, room.members.size),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                if (room.members.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    MemberAvatarRow(
                        entries =
                            room.members.map { member ->
                                val matched = member.profile?.lowercase()?.let { profilesByName[it] }
                                val label =
                                    matched?.name
                                        ?: member.profile
                                        ?: member.displayName
                                        ?: member.handle
                                        ?: "?"
                                label to matched?.displayAvatarMeta
                            },
                    )
                }
            }
            if (canDisband) {
                GroupCardMenu(
                    expanded = menuOpen,
                    onExpandedChange = { menuOpen = it },
                    onDisbandClick = onDisbandClick,
                    testTag = "hosted_room_disband_button_${room.roomId}",
                )
            } else {
                Icon(
                    imageVector = Icons.Filled.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp).size(20.dp),
                )
            }
        }
    }
}
