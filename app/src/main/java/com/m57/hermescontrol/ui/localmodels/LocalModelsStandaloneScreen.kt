package com.m57.hermescontrol.ui.localmodels

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.local.AuthManager
import com.m57.hermescontrol.ui.common.HermesScaffold
import com.m57.hermescontrol.ui.common.NavIcon

/**
 * Fork (homie): standalone drawer screen kept after upstream folded the local
 * models body into the Models hub (upstream v5.3.x). Wraps upstream's
 * [LocalModelsBody] in the fork's own chrome.
 */
@Composable
fun LocalModelsScreen(
    modifier: Modifier = Modifier,
    onOpenDrawer: (() -> Unit)? = null,
    viewModel: LocalModelsViewModel = viewModel { LocalModelsViewModel() },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val dataScope by AuthManager.dataScopeFlow.collectAsStateWithLifecycle()

    LaunchedEffect(dataScope) {
        viewModel.clearScopeOwnedState()
        viewModel.load()
    }

    HermesScaffold(
        title = { Text(stringResource(R.string.screen_local_models)) },
        navigationIcon = onOpenDrawer?.let { NavIcon.Menu(it) },
        isRefreshing = state.isLoading,
        onRefresh = { viewModel.load() },
        modifier = modifier,
    ) { paddingValues ->
        LocalModelsBody(viewModel = viewModel, modifier = Modifier.padding(paddingValues))
    }
}
