package com.m57.hermescontrol.ui.profiles

import android.content.ClipData
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.m57.hermescontrol.R
import com.m57.hermescontrol.applock.AlertDialog
import com.m57.hermescontrol.data.local.AuthManager
import com.m57.hermescontrol.ui.common.EmptyState
import com.m57.hermescontrol.ui.common.ErrorState
import com.m57.hermescontrol.ui.common.HermesScaffold
import com.m57.hermescontrol.ui.common.NavIcon
import com.m57.hermescontrol.ui.common.SkeletonListState
import com.m57.hermescontrol.ui.common.ToastEffect
import com.m57.hermescontrol.ui.common.TonalDefaults
import com.m57.hermescontrol.ui.profiles.character.openCharacter
import com.m57.hermescontrol.ui.profiles.character.rememberCharacterSummary
import kotlinx.coroutines.launch
import com.m57.hermescontrol.ui.common.ExpressiveButton as Button
import com.m57.hermescontrol.ui.common.ExpressiveCircularProgressIndicator as CircularProgressIndicator
import com.m57.hermescontrol.ui.common.ExpressiveTextButton as TextButton

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfilesScreen(
    modifier: Modifier = Modifier,
    viewModel: ProfilesViewModel = viewModel { ProfilesViewModel() },
    onBack: (() -> Unit)? = null,
    profileName: String,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val dataScope by AuthManager.dataScopeFlow.collectAsStateWithLifecycle()
    val profile = state.profiles.firstOrNull { it.name == profileName }

    var cloneProfileName by remember { mutableStateOf<String?>(null) }
    var newCloneName by remember { mutableStateOf("") }

    var descEditProfileName by remember { mutableStateOf<String?>(null) }
    var tempDescription by remember { mutableStateOf("") }

    var renameProfileName by remember { mutableStateOf<String?>(null) }
    var newRenameName by remember { mutableStateOf("") }

    var deleteProfileName by remember { mutableStateOf<String?>(null) }

    var setupCmdProfileName by remember { mutableStateOf<String?>(null) }
    var copiedSetupCmd by remember { mutableStateOf(false) }

    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()

    var agentNameProfile by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(dataScope) {
        viewModel.clearScopeOwnedState()
        viewModel.loadProfiles()
    }

    ToastEffect(toastMessage = state.toastMessage, onClearToast = viewModel::clearToast)

    agentNameProfile?.let { name ->
        AgentNameDialog(
            connectionProfileId = dataScope?.connectionProfileId,
            profileName = name,
            onDismiss = { agentNameProfile = null },
        )
    }

    HermesScaffold(
        title = { Text(stringResource(R.string.bot_settings_profile)) },
        navigationIcon = onBack?.let { NavIcon.Back(it) },
        isRefreshing = state.isLoading,
        onRefresh = { viewModel.loadProfiles(forceRefresh = true) },
    ) { paddingValues ->
            when {
                state.isLoading && state.profiles.isEmpty() -> {
                    SkeletonListState()
                }

                state.errorMessage != null -> {
                    ErrorState(
                        message = state.errorMessage ?: "",
                        onRetry = { viewModel.loadProfiles() },
                    )
                }

                profile == null -> {
                    EmptyState(
                        title = stringResource(R.string.profiles_empty_title),
                        subtitle = stringResource(R.string.profiles_empty_desc),
                        onAction = { viewModel.loadProfiles() },
                        actionLabel = stringResource(R.string.content_desc_refresh),
                    )
                }

                else -> {
                    val isActive = profile.name == state.activeProfileName
                    val isHidden = profile.name in state.hiddenProfiles || profile.botMeta()?.hidden == true
                    ProfileDetailGrouped(
                        profile = profile,
                        isActive = isActive,
                        isHidden = isHidden,
                        isShared = profile.name in state.sharedGatewayProfiles,
                        isAutoDescribing = state.isAutoDescribing,
                        characterSummary = rememberCharacterSummary(dataScope, profile.name),
                        actions =
                            ProfileDetailActions(
                                onActivate = { viewModel.selectActiveProfile(profile.name) },
                                onOpenCharacter = { openCharacter(profile.name) },
                                onEditDescription = {
                                    descEditProfileName = profile.name
                                    tempDescription = profile.description ?: ""
                                },
                                onAutoDescribe = { viewModel.autoDescribeProfile(profile.name) },
                                onRename = {
                                    renameProfileName = profile.name
                                    newRenameName = profile.name
                                },
                                onAgentName = { agentNameProfile = profile.name },
                                onSetupCommand = { setupCmdProfileName = profile.name },
                                onClone = {
                                    cloneProfileName = profile.name
                                    newCloneName = ""
                                },
                                onToggleHidden = {
                                    if (isHidden) {
                                        viewModel.unhideProfile(profile.name)
                                    } else {
                                        viewModel.hideProfile(profile.name)
                                    }
                                },
                                onDelete = { deleteProfileName = profile.name },
                            ),
                    )
                }
            }

    }


    if (cloneProfileName != null) {
        AlertDialog(
            onDismissRequest = { cloneProfileName = null },
            title = {
                Text(
                    text =
                        stringResource(
                            R.string.profiles_title_clone,
                            cloneProfileName.orEmpty(),
                        ),
                )
            },
            text = {
                val errorMsg = if (newCloneName.isNotEmpty()) validateProfileName(newCloneName) else null
                OutlinedTextField(
                    value = newCloneName,
                    onValueChange = { newCloneName = it },
                    label = { Text(stringResource(R.string.profiles_label_new_name_input)) },
                    isError = errorMsg != null,
                    supportingText = errorMsg?.let { { Text(it) } },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val sourceName = cloneProfileName
                        if (sourceName != null && newCloneName.isNotBlank() &&
                            validateProfileName(newCloneName) == null
                        ) {
                            viewModel.cloneProfile(sourceName, newCloneName)
                        }
                        cloneProfileName = null
                    },
                    enabled = newCloneName.isNotBlank() && validateProfileName(newCloneName) == null,
                ) {
                    Text(stringResource(R.string.profiles_action_clone))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { cloneProfileName = null },
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    if (descEditProfileName != null) {
        AlertDialog(
            onDismissRequest = { descEditProfileName = null },
            title = {
                Text(
                    text =
                        stringResource(
                            R.string.profiles_title_edit_description,
                            descEditProfileName.orEmpty(),
                        ),
                )
            },
            text = {
                OutlinedTextField(
                    value = tempDescription,
                    onValueChange = { tempDescription = it },
                    label = { Text(stringResource(R.string.profiles_label_description_input)) },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 4,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val profileName = descEditProfileName
                        if (profileName != null) {
                            viewModel.updateProfileDescription(profileName, tempDescription)
                        }
                        descEditProfileName = null
                    },
                ) {
                    Text(stringResource(R.string.action_ok))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { descEditProfileName = null },
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    if (renameProfileName != null) {
        AlertDialog(
            onDismissRequest = { renameProfileName = null },
            title = {
                Text(
                    text =
                        stringResource(
                            R.string.profiles_title_rename,
                            renameProfileName.orEmpty(),
                        ),
                )
            },
            text = {
                val errorMsg = if (newRenameName.isNotEmpty()) validateProfileName(newRenameName) else null
                OutlinedTextField(
                    value = newRenameName,
                    onValueChange = { newRenameName = it },
                    label = { Text(stringResource(R.string.profiles_label_new_name_input)) },
                    isError = errorMsg != null,
                    supportingText = errorMsg?.let { { Text(it) } },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val oldName = renameProfileName
                        if (oldName != null) {
                            viewModel.renameProfile(oldName, newRenameName.trim())
                        }
                        renameProfileName = null
                    },
                    enabled =
                        newRenameName.isNotBlank() &&
                            newRenameName != renameProfileName &&
                            validateProfileName(newRenameName) == null,
                ) {
                    Text(stringResource(R.string.profiles_action_rename))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { renameProfileName = null },
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    if (deleteProfileName != null) {
        val profileToDelete = state.profiles.firstOrNull { it.name == deleteProfileName }
        AlertDialog(
            onDismissRequest = { deleteProfileName = null },
            title = {
                Text(
                    text =
                        stringResource(
                            R.string.profiles_title_delete,
                            deleteProfileName.orEmpty(),
                        ),
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text =
                            stringResource(
                                R.string.profiles_delete_warning,
                                deleteProfileName.orEmpty(),
                            ),
                    )
                    profileToDelete?.path?.let {
                        Text(
                            text = stringResource(R.string.profiles_delete_path, it),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (profileToDelete?.gateway_running == true) {
                        Text(
                            text = stringResource(R.string.profiles_delete_gateway_warning),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val name = deleteProfileName
                        if (name != null) {
                            viewModel.deleteProfile(name)
                        }
                        deleteProfileName = null
                    },
                ) {
                    Text(
                        text = stringResource(R.string.action_delete),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { deleteProfileName = null },
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    if (setupCmdProfileName != null) {
        LaunchedEffect(setupCmdProfileName) {
            copiedSetupCmd = false
            setupCmdProfileName?.let { viewModel.fetchSetupCommand(it) }
        }
        AlertDialog(
            onDismissRequest = { setupCmdProfileName = null },
            title = {
                Text(
                    text =
                        stringResource(
                            R.string.profiles_title_setup_command,
                            setupCmdProfileName.orEmpty(),
                        ),
                )
            },
            text = {
                if (state.isLoadingSetupCommand) {
                    Box(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .height(80.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator()
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = stringResource(R.string.profiles_setup_command_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .clip(TonalDefaults.ChipShape)
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                    .padding(12.dp),
                        ) {
                            Text(
                                text = state.setupCommand.orEmpty(),
                                style =
                                    MaterialTheme.typography.bodyMedium.copy(
                                        fontFamily = FontFamily.Monospace,
                                    ),
                            )
                        }
                    }
                }
            },
            confirmButton = {
                if (!state.isLoadingSetupCommand && state.setupCommand != null) {
                    Button(
                        onClick = {
                            val text = AnnotatedString(state.setupCommand.orEmpty())
                            scope.launch { clipboard.setClipEntry(ClipEntry(ClipData.newPlainText(null, text))) }
                            copiedSetupCmd = true
                        },
                    ) {
                        Text(
                            text =
                                stringResource(
                                    if (copiedSetupCmd) {
                                        R.string.profiles_action_copied
                                    } else {
                                        R.string.profiles_action_copy
                                    },
                                ),
                        )
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { setupCmdProfileName = null },
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}


// ---------------------------------------------------------------------
// Profile Builder Wizard
// ---------------------------------------------------------------------

private fun validateProfileName(name: String): String? =
    "Only letters, numbers, hyphens, and underscores allowed"
        .takeUnless { name.matches(Regex("^[a-zA-Z0-9_-]+$")) }
