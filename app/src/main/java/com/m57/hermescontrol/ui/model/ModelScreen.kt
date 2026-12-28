package com.m57.hermescontrol.ui.model

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.m57.hermescontrol.R
import com.m57.hermescontrol.applock.AlertDialog
import com.m57.hermescontrol.data.local.AuthManager
import com.m57.hermescontrol.data.local.DataScope
import com.m57.hermescontrol.data.model.ModelProvider
import com.m57.hermescontrol.data.model.ModelRoute
import com.m57.hermescontrol.data.model.profileReasoningChoicesFor
import com.m57.hermescontrol.data.model.profileReasoningStored
import com.m57.hermescontrol.data.model.resolveProfileReasoning
import com.m57.hermescontrol.ui.common.ErrorState
import com.m57.hermescontrol.ui.common.GroupedCard
import com.m57.hermescontrol.ui.common.GroupedRow
import com.m57.hermescontrol.ui.common.HermesScaffold
import com.m57.hermescontrol.ui.common.NavIcon
import com.m57.hermescontrol.ui.common.SkeletonListState
import com.m57.hermescontrol.ui.common.ToastEffect
import com.m57.hermescontrol.ui.model.components.ModelPickerDialog
import com.m57.hermescontrol.ui.model.components.reasoningEffortLabel
import com.m57.hermescontrol.ui.settings.components.SettingsGroupHeader
import com.m57.hermescontrol.ui.settings.components.SettingsPageColumn
import com.m57.hermescontrol.ui.common.ExpressiveButton as Button
import com.m57.hermescontrol.ui.common.ExpressiveTextButton as TextButton

/** The model of the active bot. */
@Composable
fun ModelScreen(
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    viewModel: ModelViewModel = viewModel { ModelViewModel() },
    backupViewModel: BackupModelsViewModel = viewModel { BackupModelsViewModel() },
) {
    val backups by backupViewModel.uiState.collectAsStateWithLifecycle()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val dataScope by AuthManager.dataScopeFlow.collectAsStateWithLifecycle()

    LaunchedEffect(dataScope?.activeProfileId) { viewModel.loadAll() }
    ToastEffect(toastMessage = state.toastMessage, onClearToast = viewModel::clearToast)
    LaunchedEffect(dataScope) { backupViewModel.load() }
    ToastEffect(
        toastMessage = backups.message?.let { stringResource(it, backups.messageArg) },
        onClearToast = backupViewModel::clearMessage,
    )

    HermesScaffold(
        modifier = modifier,
        title = { Text(stringResource(R.string.profile_page_model)) },
        navigationIcon = onBack?.let { NavIcon.Back(it) },
        isRefreshing = state.isLoading && state.mainModelModel.isNotEmpty(),
        onRefresh = {
            viewModel.loadAll(refresh = true)
            backupViewModel.load()
        },
    ) {
        when {
            state.mainModelModel.isEmpty() && state.isLoading -> {
                SkeletonListState()
            }

            state.mainModelModel.isEmpty() && state.errorMessage != null -> {
                ErrorState(message = state.errorMessage.orEmpty(), onRetry = { viewModel.loadAll() })
            }

            else -> {
                SettingsPageColumn {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
                    ) {
                        SettingsGroupHeader(title = stringResource(R.string.model_main_label))
                        GroupedCard(
                            rows =
                                listOf(
                                    {
                                        GroupedRow(
                                            title =
                                                state.mainModelModel.ifEmpty {
                                                    stringResource(R.string.profile_page_none)
                                                },
                                            subtitle =
                                                mainModelSubtitle(
                                                    provider = state.mainModelProvider,
                                                    model = state.mainModelModel,
                                                    providers = state.providers,
                                                    dataScope = dataScope,
                                                ),
                                            icon = Icons.Outlined.Memory,
                                            onClick = { viewModel.openMainModelPicker() },
                                            modifier = Modifier.testTag("model_row"),
                                        )
                                    },
                                ),
                        )
                    }
                    BackupModelsSection(
                        state = backups,
                        mainProvider = state.mainModelProvider,
                        mainModel = state.mainModelModel,
                        providers = state.providers,
                        dataScope = dataScope,
                        onAdd = { backupViewModel.openPicker() },
                        onChange = { backupViewModel.openPicker(it) },
                        onMove = backupViewModel::move,
                        onRemove = {
                            backupViewModel.remove(it, state.mainModelProvider, state.mainModelModel)
                        },
                        onRetry = backupViewModel::load,
                    )
                }
            }
        }
    }

    state.modelPickerConfirmMessage?.let { message ->
        AlertDialog(
            onDismissRequest = { viewModel.dismissModelPickerConfirm() },
            title = { Text(stringResource(R.string.model_expensive_title)) },
            text = { Text(message) },
            confirmButton = {
                Button(onClick = { viewModel.confirmModelPickerExpensive() }) {
                    Text(stringResource(R.string.action_continue_homie))
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissModelPickerConfirm() }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    if (state.showMainModelPicker) {
        ModelPickerDialog(
            providers = state.providers,
            title = stringResource(R.string.model_set_main),
            isLoading = (state.isLoading || state.catalogLoading) && state.providers.isEmpty(),
            pinnedModels = state.pinnedModels,
            onPinToggle = { provider, model -> viewModel.togglePinModel(provider, model) },
            currentModel =
                if (state.mainModelProvider.isNotBlank() && state.mainModelModel.isNotBlank()) {
                    "${state.mainModelProvider}/${state.mainModelModel}"
                } else {
                    null
                },
            showReasoningSelector = true,
            initialReasoning = viewModel.storedMainModelReasoning(),
            onSelectWithReasoning = { provider, model, reasoning, fellBackFrom ->
                viewModel.setMainModel(
                    provider,
                    model,
                    reasoning,
                    fellBackFrom,
                    onSaved = backupViewModel::dropMain,
                )
            },
            onSelect = { provider, model ->
                viewModel.setMainModel(provider, model, onSaved = backupViewModel::dropMain)
            },
            onDismiss = { viewModel.closeMainModelPicker() },
        )
    }

    if (backups.pick != null) {
        val replacing = backups.pick?.replacing
        val replacingRoute = replacing?.let { ModelRoute(it.model, it.provider) }
        ModelPickerDialog(
            providers = state.providers,
            title = stringResource(R.string.model_backup_add),
            isLoading = (state.isLoading || state.catalogLoading) && state.providers.isEmpty(),
            pinnedModels = state.pinnedModels,
            onPinToggle = { provider, model -> viewModel.togglePinModel(provider, model) },
            currentModel = replacingRoute?.let { "${it.provider}/${it.model}" },
            showReasoningSelector = true,
            initialReasoning = replacingRoute?.let { backupStoredReasoning(it, dataScope) },
            onSelectWithReasoning = { provider, model, reasoning, _ ->
                val capabilities =
                    state.providers
                        .firstOrNull { it.slug == provider }
                        ?.capabilities
                        ?.get(model)
                backupViewModel.choose(
                    provider = provider,
                    model = model,
                    mainProvider = state.mainModelProvider,
                    mainModel = state.mainModelModel,
                    reasoning = reasoning,
                    capabilities = capabilities,
                )
            },
            onSelect = { provider, model ->
                backupViewModel.choose(provider, model, state.mainModelProvider, state.mainModelModel)
            },
            onDismiss = backupViewModel::closePicker,
        )
    }
}

/** Fork (homie): the saved reasoning level of a backup route, even when it is no longer valid. */
private fun backupStoredReasoning(
    route: ModelRoute,
    dataScope: DataScope?,
): String? =
    dataScope
        ?.let { AuthManager.getProfileModelReasoning(it).profileReasoningStored(route) }

/** Fork (homie): shows the saved reasoning level of the main model beside its provider. */
@Composable
private fun mainModelSubtitle(
    provider: String,
    model: String,
    providers: List<ModelProvider>,
    dataScope: DataScope?,
): String? {
    if (provider.isBlank()) return null
    val stored =
        dataScope
            ?.let { AuthManager.getProfileModelReasoning(it).profileReasoningStored(ModelRoute(model, provider)) }
            ?: return provider
    val capabilities = providers.firstOrNull { it.slug == provider }?.capabilities?.get(model)
    val resolved = resolveProfileReasoning(stored, profileReasoningChoicesFor(capabilities)).effort
    return if (resolved != null) "$provider · ${reasoningEffortLabel(resolved)}" else provider
}
