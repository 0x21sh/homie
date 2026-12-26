package com.m57.hermescontrol.ui.model

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Memory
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
import com.m57.hermescontrol.ui.common.ErrorState
import com.m57.hermescontrol.ui.common.GroupedCard
import com.m57.hermescontrol.ui.common.GroupedRow
import com.m57.hermescontrol.ui.common.HermesScaffold
import com.m57.hermescontrol.ui.common.NavIcon
import com.m57.hermescontrol.ui.common.SkeletonListState
import com.m57.hermescontrol.ui.common.ToastEffect
import com.m57.hermescontrol.ui.model.components.ModelPickerDialog
import com.m57.hermescontrol.ui.settings.components.SettingsPageColumn
import com.m57.hermescontrol.ui.common.ExpressiveButton as Button
import com.m57.hermescontrol.ui.common.ExpressiveTextButton as TextButton

/** The model of the active bot. */
@Composable
fun ModelScreen(
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    viewModel: ModelViewModel = viewModel { ModelViewModel() },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val dataScope by AuthManager.dataScopeFlow.collectAsStateWithLifecycle()

    LaunchedEffect(dataScope?.activeProfileId) { viewModel.loadAll() }
    ToastEffect(toastMessage = state.toastMessage, onClearToast = viewModel::clearToast)

    HermesScaffold(
        modifier = modifier,
        title = { Text(stringResource(R.string.profile_page_model)) },
        navigationIcon = onBack?.let { NavIcon.Back(it) },
        isRefreshing = state.isLoading && state.mainModelModel.isNotEmpty(),
        onRefresh = { viewModel.loadAll(refresh = true) },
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
                    GroupedCard(
                        rows =
                            listOf(
                                {
                                    GroupedRow(
                                        title =
                                            state.mainModelModel.ifEmpty {
                                                stringResource(R.string.profile_page_none)
                                            },
                                        subtitle = state.mainModelProvider.ifEmpty { null },
                                        icon = Icons.Outlined.Memory,
                                        onClick = { viewModel.openMainModelPicker() },
                                        modifier = Modifier.testTag("model_row"),
                                    )
                                },
                            ),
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
            onSelect = { provider, model -> viewModel.setMainModel(provider, model) },
            onDismiss = { viewModel.closeMainModelPicker() },
        )
    }
}
