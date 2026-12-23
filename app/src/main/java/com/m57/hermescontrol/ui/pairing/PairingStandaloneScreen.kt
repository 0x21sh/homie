package com.m57.hermescontrol.ui.pairing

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
 * Fork (homie): standalone drawer screen kept after upstream folded pairing
 * into the Channels hub (upstream v5.3.x). Wraps upstream's [PairingBody] in
 * the fork's own chrome.
 */
@Composable
fun PairingScreen(
    modifier: Modifier = Modifier,
    onOpenDrawer: (() -> Unit)? = null,
    viewModel: PairingViewModel = viewModel { PairingViewModel() },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val dataScope by AuthManager.dataScopeFlow.collectAsStateWithLifecycle()

    LaunchedEffect(dataScope) {
        viewModel.clearScopeOwnedState()
        viewModel.loadPairing()
    }

    HermesScaffold(
        title = { Text(stringResource(R.string.screen_pairing)) },
        navigationIcon = onOpenDrawer?.let { NavIcon.Menu(it) },
        isRefreshing = state.isLoading,
        onRefresh = { viewModel.loadPairing(forceRefresh = true) },
        modifier = modifier,
    ) { paddingValues ->
        PairingBody(viewModel = viewModel, modifier = Modifier.padding(paddingValues))
    }
}
