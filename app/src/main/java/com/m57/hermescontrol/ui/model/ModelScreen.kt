package com.m57.hermescontrol.ui.model

import androidx.annotation.StringRes
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.m57.hermescontrol.NavigationController
import com.m57.hermescontrol.R
import com.m57.hermescontrol.SettingsConnection
import com.m57.hermescontrol.applock.AlertDialog
import com.m57.hermescontrol.data.local.AuthManager
import com.m57.hermescontrol.data.local.DataScope
import com.m57.hermescontrol.theme.HermesControlTheme
import com.m57.hermescontrol.theme.ThemePreference
import com.m57.hermescontrol.ui.common.EmptyState
import com.m57.hermescontrol.ui.common.ErrorState
import com.m57.hermescontrol.ui.common.HermesScaffold
import com.m57.hermescontrol.ui.common.NavIcon
import com.m57.hermescontrol.ui.common.SearchBar
import com.m57.hermescontrol.ui.common.SkeletonListState
import com.m57.hermescontrol.ui.common.ToastEffect
import com.m57.hermescontrol.ui.localmodels.LocalModelsBody
import com.m57.hermescontrol.ui.localmodels.LocalModelsViewModel
import com.m57.hermescontrol.ui.model.components.MoaConfigDialog
import com.m57.hermescontrol.ui.model.components.ModelPickerDialog
import com.m57.hermescontrol.ui.settings.components.SettingsGroupHeader
import com.m57.hermescontrol.ui.settings.components.SettingsSegmentedCard
import com.m57.hermescontrol.ui.settings.components.SettingsSegmentedSwitchItem
import com.m57.hermescontrol.ui.common.ExpressiveButton as Button
import com.m57.hermescontrol.ui.common.ExpressiveCircularProgressIndicator as CircularProgressIndicator
import com.m57.hermescontrol.ui.common.ExpressiveOutlinedButton as OutlinedButton
import com.m57.hermescontrol.ui.common.ExpressiveTextButton as TextButton

enum class ModelTab(
    @param:StringRes val labelRes: Int,
    val testTag: String,
) {
    MODELS(R.string.screen_models, "model_tab_models"),
    LOCAL(R.string.screen_local_models, "model_tab_local"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModelScreen(
    modifier: Modifier = Modifier,
    onOpenDrawer: (() -> Unit)? = null,
    initialTab: ModelTab = ModelTab.MODELS,
    viewModel: ModelViewModel = viewModel { ModelViewModel() },
    localModelsViewModel: LocalModelsViewModel = viewModel { LocalModelsViewModel() },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val localState by localModelsViewModel.uiState.collectAsStateWithLifecycle()
    val dataScope by AuthManager.dataScopeFlow.collectAsStateWithLifecycle()
    var selectedTab by rememberSaveable { mutableStateOf(initialTab) }
    val tabState = rememberSaveableStateHolder()
    var expandedProviderSlug by remember { mutableStateOf<String?>(null) }
    var query by rememberSaveable { mutableStateOf("") }

    var scopeInitialized by remember { mutableStateOf(false) }
    var activeScope by remember { mutableStateOf<DataScope?>(null) }
    var localLoaded by remember { mutableStateOf(false) }

    val filteredProviders =
        remember(query, state.providers) {
            state.providers.filter { provider ->
                provider.name.contains(query, ignoreCase = true) ||
                    provider.slug.contains(query, ignoreCase = true) ||
                    provider.models.orEmpty().any { model ->
                        model.contains(query, ignoreCase = true)
                    }
            }
        }

    // Fork (homie): reload when the profile changes (e.g. via the header selector).
    var loadedProfileId by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(dataScope?.activeProfileId) {
        val profileId = dataScope?.activeProfileId
        viewModel.loadAll(refresh = loadedProfileId != null && loadedProfileId != profileId)
        loadedProfileId = profileId
    }

    LaunchedEffect(dataScope, selectedTab) {
        if (!scopeInitialized || activeScope != dataScope) {
            scopeInitialized = true
            activeScope = dataScope
            localLoaded = false
            localModelsViewModel.clearScopeOwnedState()
        }
        if (selectedTab == ModelTab.LOCAL && !localLoaded) {
            localLoaded = true
            localModelsViewModel.load()
        }
    }

    ToastEffect(toastMessage = state.toastMessage, onClearToast = viewModel::clearToast)

    val isRefreshing =
        when (selectedTab) {
            ModelTab.MODELS -> state.isLoading || state.catalogLoading
            ModelTab.LOCAL -> localState.isLoading
        }

    val onRefresh: () -> Unit = {
        when (selectedTab) {
            ModelTab.MODELS -> viewModel.loadAll(refresh = true)
            ModelTab.LOCAL -> localModelsViewModel.load()
        }
    }

    ModelChrome(
        selectedTab = selectedTab,
        onSelectTab = { selectedTab = it },
        onOpenDrawer = onOpenDrawer,
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier,
        header = { ModelProfileSelector() },
    ) {
        tabState.SaveableStateProvider(selectedTab.name) {
            when (selectedTab) {
                ModelTab.LOCAL -> {
                    LocalModelsBody(
                        viewModel = localModelsViewModel,
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                ModelTab.MODELS -> {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        SettingsSegmentedSwitchItem(
                            title = stringResource(R.string.model_show_unconfigured),
                            subtitle = null,
                            checked = state.showUnconfiguredProviders,
                            onCheckedChange = viewModel::setShowUnconfiguredProviders,
                            index = 0,
                            count = 1,
                            modifier = Modifier.padding(start = 16.dp, top = 8.dp, end = 16.dp),
                        )
                        when {
                            state.isLoading && state.mainModelProvider.isEmpty() && state.providers.isEmpty() &&
                                state.pinnedModels.isEmpty() -> {
                                SkeletonListState()
                            }

                            state.errorMessage != null &&
                                state.providers.isEmpty() &&
                                state.mainModelProvider.isEmpty() &&
                                state.pinnedModels.isEmpty() -> {
                                ErrorState(
                                    message = state.errorMessage ?: "",
                                    onRetry = { viewModel.loadAll() },
                                )
                            }

                            !state.isLoading &&
                                !state.catalogLoading &&
                                state.providers.isEmpty() &&
                                state.mainModelProvider.isEmpty() &&
                                state.pinnedModels.isEmpty() -> {
                                EmptyState(
                                    title = stringResource(R.string.model_empty_title),
                                    subtitle = stringResource(R.string.model_empty_desc),
                                    actionLabel = stringResource(R.string.empty_action_configure_model),
                                    onAction = { NavigationController.navigateTo(SettingsConnection) },
                                )
                            }

                            else -> {
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding =
                                        PaddingValues(
                                            start = 16.dp,
                                            top = 8.dp,
                                            end = 16.dp,
                                            bottom = 24.dp,
                                        ),
                                ) {
                                    item(key = "model_settings") {
                                        Column {
                                            ModelSettingsHeader()
                                            ModelSettingsGroup(
                                                mainProvider = state.mainModelProvider,
                                                mainModel = state.mainModelModel,
                                                auxTasks = state.auxTasks,
                                                moaEnabled = state.moaConfig != null,
                                                moaSummary =
                                                    state.moaConfig?.let { mc ->
                                                        val shortAgg = shortModelName(mc.aggregator.model)
                                                        "${mc.reference_models.size} ref · ${mc.aggregator.provider}/$shortAgg"
                                                    } ?: "",
                                                onSetMainModel = { viewModel.openMainModelPicker() },
                                                onConfigureAux = { viewModel.openAuxDialog() },
                                                onConfigureMoa = { viewModel.openMoaDialog() },
                                            )
                                        }
                                    }

                                    item(key = "model_search") {
                                        SearchBar(
                                            query = query,
                                            onQueryChange = { query = it },
                                            placeholder = stringResource(R.string.model_search_placeholder),
                                            modifier = Modifier.padding(top = 16.dp),
                                        )
                                    }

                                    if (state.pinnedModels.isNotEmpty()) {
                                        item(key = "model_pinned") {
                                            var isPinnedSectionExpanded by rememberSaveable { mutableStateOf(true) }
                                            val filteredPinned =
                                                remember(query, state.pinnedModels) {
                                                    if (query.isBlank()) {
                                                        state.pinnedModels
                                                    } else {
                                                        state.pinnedModels.filter {
                                                            it.modelName.contains(query, ignoreCase = true) ||
                                                                it.providerSlug.contains(query, ignoreCase = true)
                                                        }
                                                    }
                                                }
                                            if (filteredPinned.isNotEmpty()) {
                                                Column(modifier = Modifier.padding(top = 16.dp).animateContentSize()) {
                                                    PinnedModelsHeader(
                                                        isExpanded = isPinnedSectionExpanded,
                                                        onToggleExpanded = {
                                                            isPinnedSectionExpanded =
                                                                !isPinnedSectionExpanded
                                                        },
                                                    )
                                                    PinnedModelsGroup(
                                                        pinnedModels = filteredPinned,
                                                        isExpanded = isPinnedSectionExpanded,
                                                        activeProfile = state.activeProfile,
                                                        onModelClick = {
                                                            slug,
                                                            model,
                                                            ->
                                                            viewModel.selectModel(slug, model)
                                                        },
                                                        onUnpin = { slug, model -> viewModel.unpinModel(slug, model) },
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    item(key = "model_providers_header") {
                                        SettingsGroupHeader(
                                            title = stringResource(R.string.screen_providers),
                                            modifier = Modifier.padding(top = 16.dp),
                                        )
                                    }
                                    if (state.catalogLoading && state.providers.isEmpty()) {
                                        item(key = "model_providers_loading") {
                                            Box(
                                                modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                CircularProgressIndicator()
                                            }
                                        }
                                    } else {
                                        itemsIndexed(filteredProviders, key = { _, p -> p.slug }) { index, provider ->
                                            val isExpanded = expandedProviderSlug == provider.slug
                                            ProviderSegment(
                                                provider = provider,
                                                index = index,
                                                count = filteredProviders.size,
                                                isExpanded = isExpanded,
                                                isCurrent = provider.is_current == true,
                                                query = query,
                                                activeProfile = state.activeProfile,
                                                pinnedModels = state.pinnedModels,
                                                onToggleExpand = {
                                                    expandedProviderSlug =
                                                        if (isExpanded) null else provider.slug
                                                },
                                                onModelClick = { slug, model -> viewModel.selectModel(slug, model) },
                                                onPin = { slug, model -> viewModel.pinModel(slug, model) },
                                                onUnpin = { slug, model -> viewModel.unpinModel(slug, model) },
                                                modifier =
                                                    Modifier.padding(
                                                        top =
                                                            if (index >
                                                                0
                                                            ) {
                                                                ListItemDefaults.SegmentedGap
                                                            } else {
                                                                0.dp
                                                            },
                                                    ),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // ── Dialogs ──

    // Expensive model confirmation
    if (state.modelPickerConfirmMessage != null) {
        AlertDialog(
            onDismissRequest = { viewModel.dismissModelPickerConfirm() },
            title = { Text(stringResource(R.string.model_expensive_title)) },
            text = { Text(state.modelPickerConfirmMessage!!) },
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

    // Main model picker dialog
    if (state.showMainModelPicker) {
        ModelPickerDialog(
            providers = state.providers,
            title = stringResource(R.string.model_set_main),
            isLoading = (state.isLoading || state.catalogLoading) && state.providers.isEmpty(),
            pinnedModels = state.pinnedModels,
            onPinToggle = { provider, model -> viewModel.togglePinModel(provider, model) },
            onSelect = { provider, model ->
                viewModel.setMainModel(provider, model)
            },
            onDismiss = { viewModel.closeMainModelPicker() },
        )
    }

    // Auxiliary tasks dialog
    if (state.showAuxDialog) {
        AuxTasksDialog(
            auxTasks = state.auxTasks,
            busy = state.modelPickerBusy,
            onSetTask = { task -> viewModel.openAuxModelPicker(task) },
            onResetAll = { viewModel.resetAllAuxTasks() },
            onDismiss = { viewModel.closeAuxDialog() },
        )
    }

    // Auxiliary model picker dialog
    if (state.showAuxModelPicker) {
        ModelPickerDialog(
            providers = state.providers,
            title = stringResource(R.string.model_set_aux, state.auxPickerTask),
            isLoading = (state.isLoading || state.catalogLoading) && state.providers.isEmpty(),
            pinnedModels = state.pinnedModels,
            onPinToggle = { provider, model -> viewModel.togglePinModel(provider, model) },
            onSelect = { provider, model ->
                viewModel.setAuxTask(state.auxPickerTask, provider, model)
            },
            onDismiss = { viewModel.closeAuxModelPicker() },
        )
    }

    // MOA config dialog
    if (state.showMoaDialog && state.moaConfig != null) {
        MoaConfigDialog(
            config = state.moaConfig!!,
            providers = state.providers,
            busy = state.modelPickerBusy,
            onSave = { viewModel.saveMoaConfig(it) },
            onDismiss = { viewModel.closeMoaDialog() },
        )
    }
}

// ────────────────────────────────────────────────────────────────────
// Auxiliary Tasks Dialog
// ────────────────────────────────────────────────────────────────────

@Composable
private fun AuxTasksDialog(
    auxTasks: List<com.m57.hermescontrol.data.model.AuxiliaryTaskAssignment>,
    busy: Boolean,
    onSetTask: (String) -> Unit,
    onResetAll: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.model_aux_tasks_title)) },
        text = {
            Column {
                Text(
                    text =
                        "Auxiliary tasks handle side-jobs like vision, session" +
                            " search, and compression. \"auto\" means use the main model.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(12.dp))

                AUX_TASKS.forEach { info ->
                    val cur = auxTasks.find { it.task == info.key }
                    val isAuto = cur == null || cur.provider.isBlank() || cur.provider == "auto"

                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = info.label,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                )
                                Text(
                                    text = info.hint,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                text =
                                    if (isAuto) {
                                        "auto (use main model)"
                                    } else {
                                        "${cur.provider} · ${cur.model.ifBlank { "(provider default)" }}"
                                    },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        OutlinedButton(
                            onClick = { onSetTask(info.key) },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        ) {
                            Text(
                                stringResource(R.string.action_change_homie),
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                }

                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onResetAll,
                    enabled = !busy,
                    colors =
                        ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error,
                        ),
                ) {
                    Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.model_reset_all_auto))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) }
        },
    )
}

/** Shorten a model name for display. */
private fun shortModelName(model: String): String {
    val parts = model.split("/")
    return parts.lastOrNull() ?: model
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ModelChrome(
    selectedTab: ModelTab,
    onSelectTab: (ModelTab) -> Unit,
    onOpenDrawer: (() -> Unit)?,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    header: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    HermesScaffold(
        modifier = modifier,
        title = { Text(stringResource(R.string.screen_models)) },
        navigationIcon = onOpenDrawer?.let { NavIcon.Menu(it) },
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
    ) {
        Column(Modifier.fillMaxSize()) {
            header?.invoke()
            PrimaryTabRow(
                selectedTabIndex = selectedTab.ordinal,
                modifier = Modifier.fillMaxWidth().testTag("model_tabs"),
            ) {
                ModelTab.entries.forEach { tab ->
                    Tab(
                        selected = tab == selectedTab,
                        onClick = { onSelectTab(tab) },
                        modifier = Modifier.heightIn(min = 48.dp).testTag(tab.testTag),
                        text = {
                            Text(
                                text = stringResource(tab.labelRes),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                    )
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                content()
            }
        }
    }
}

@Composable
private fun ModelHubPreviewSample(
    themePreference: ThemePreference,
    selectedTab: ModelTab = ModelTab.MODELS,
) {
    HermesControlTheme(themePreference = themePreference) {
        Surface {
            ModelChrome(
                selectedTab = selectedTab,
                onSelectTab = {},
                onOpenDrawer = {},
                isRefreshing = false,
                onRefresh = {},
            ) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SettingsSegmentedCard(index = 0, count = 1) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text =
                                    if (selectedTab == ModelTab.MODELS) {
                                        "Default model"
                                    } else {
                                        "Local engine"
                                    },
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text =
                                    if (selectedTab == ModelTab.MODELS) {
                                        "anthropic / claude-sonnet-4"
                                    } else {
                                        "Idle · No downloads active"
                                    },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Preview(widthDp = 360, heightDp = 640)
@Composable
private fun ModelHubLightPreview() {
    ModelHubPreviewSample(ThemePreference.LIGHT)
}

@Preview(widthDp = 360, heightDp = 640)
@Composable
private fun ModelHubDarkPreview() {
    ModelHubPreviewSample(ThemePreference.DARK, selectedTab = ModelTab.LOCAL)
}

@Preview(widthDp = 320, heightDp = 640, fontScale = 1.5f)
@Composable
private fun ModelHubCompactLargeFontPreview() {
    ModelHubPreviewSample(ThemePreference.DARK, selectedTab = ModelTab.LOCAL)
}

@Preview(widthDp = 360, heightDp = 640, locale = "ar")
@Composable
private fun ModelHubRtlPreview() {
    ModelHubPreviewSample(ThemePreference.DARK, selectedTab = ModelTab.MODELS)
}
