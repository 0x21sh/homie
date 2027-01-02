package com.m57.hermescontrol.ui.bots

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.m57.hermescontrol.R
import com.m57.hermescontrol.applock.AlertDialog
import com.m57.hermescontrol.data.local.AuthManager
import com.m57.hermescontrol.ui.common.ErrorState
import com.m57.hermescontrol.ui.common.GroupedCard
import com.m57.hermescontrol.ui.common.GroupedRow
import com.m57.hermescontrol.ui.common.HermesScaffold
import com.m57.hermescontrol.ui.common.LoadingState
import com.m57.hermescontrol.ui.common.NavIcon
import com.m57.hermescontrol.ui.common.ToastEffect
import com.m57.hermescontrol.ui.settings.components.SettingsPageColumn
import com.m57.hermescontrol.ui.common.ExpressiveTextButton as TextButton
import com.m57.hermescontrol.ui.common.HapticRadioButton as RadioButton

/** Fork (homie): memory provider of the active profile, read from its config. */
@Composable
internal fun MemoryProviderScreen(
    onBack: () -> Unit,
    viewModel: MemoryProviderViewModel = viewModel { MemoryProviderViewModel() },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val dataScope by AuthManager.dataScopeFlow.collectAsStateWithLifecycle()
    LaunchedEffect(dataScope?.activeProfileId) { viewModel.load() }
    ToastEffect(
        toastMessage = state.message?.let { stringResource(it) },
        onClearToast = viewModel::clearMessage,
    )
    HermesScaffold(
        title = { Text(stringResource(R.string.homie_memory_provider_title)) },
        navigationIcon = NavIcon.Back(onBack),
        isRefreshing = state.loading && !state.loadFailed,
        onRefresh = { viewModel.load() },
    ) {
        when {
            state.loadFailed -> {
                ErrorState(
                    message = stringResource(R.string.homie_memory_provider_load_failed),
                    onRetry = viewModel::load,
                )
            }

            state.loading -> {
                LoadingState()
            }

            else -> {
                val builtinLabel = stringResource(R.string.homie_memory_provider_builtin)
                SettingsPageColumn {
                    GroupedCard(
                        rows =
                            listOf {
                                GroupedRow(
                                    title = stringResource(R.string.homie_memory_provider_title),
                                    icon = Icons.Outlined.Psychology,
                                    value = state.provider?.takeIf { it.isNotEmpty() } ?: builtinLabel,
                                    enabled = !state.busy,
                                    onClick = viewModel::openPicker,
                                    modifier = Modifier.testTag("memory_provider"),
                                )
                            },
                    )
                }
            }
        }
    }

    if (state.picker) {
        val builtinLabel = stringResource(R.string.homie_memory_provider_builtin)
        val selectedKey = state.provider ?: ""
        AlertDialog(
            onDismissRequest = viewModel::closePicker,
            title = { Text(stringResource(R.string.homie_memory_provider_choose)) },
            text = {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .selectableGroup(),
                ) {
                    for (option in state.options) {
                        val isSelected = option == selectedKey
                        ListItem(
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            trailingContent = { RadioButton(selected = isSelected, onClick = null) },
                            modifier =
                                Modifier.selectable(
                                    selected = isSelected,
                                    role = Role.RadioButton,
                                    onClick = { viewModel.choose(option) },
                                ),
                        ) {
                            Text(
                                text = option.ifEmpty { builtinLabel },
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = viewModel::closePicker) {
                    Text(stringResource(R.string.action_close))
                }
            },
        )
    }
}
