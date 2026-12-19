package com.m57.hermescontrol.ui.bots

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.m57.hermescontrol.R
import com.m57.hermescontrol.ui.common.HermesScaffold
import com.m57.hermescontrol.ui.common.NavIcon
import com.m57.hermescontrol.ui.skills.SkillsActions
import com.m57.hermescontrol.ui.skills.SkillsBody
import com.m57.hermescontrol.ui.skills.SkillsViewMode
import com.m57.hermescontrol.ui.skills.SkillsViewModel
import com.m57.hermescontrol.ui.toolsets.ToolsetsBody
import com.m57.hermescontrol.ui.toolsets.ToolsetsViewModel

// Fork (homie): bot settings open Skills and Toolsets as standalone pages with a back arrow.
// Upstream shows both only as tabs of the Capabilities hub, so the page chrome lives here.

@Composable
internal fun BotSkillsPage(
    viewModel: SkillsViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    HermesScaffold(
        title = { Text(stringResource(R.string.screen_skills)) },
        navigationIcon = NavIcon.Back(onBack),
        drawerGesturesEnabled = false,
        isRefreshing = state.isLoading,
        onRefresh = {
            if (state.viewMode == SkillsViewMode.INSTALLED) {
                viewModel.loadSkills(forceRefresh = true)
            } else {
                viewModel.loadHubSources()
            }
        },
        actions = { SkillsActions(viewModel) },
    ) {
        SkillsBody(viewModel = viewModel, modifier = Modifier.fillMaxSize())
    }
}

@Composable
internal fun BotToolsetsPage(
    onBack: () -> Unit,
    viewModel: ToolsetsViewModel = viewModel { ToolsetsViewModel() },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    HermesScaffold(
        title = { Text(stringResource(R.string.screen_toolsets)) },
        navigationIcon = NavIcon.Back(onBack),
        drawerGesturesEnabled = false,
        isRefreshing = state.isLoading,
        onRefresh = { viewModel.loadToolsets(forceRefresh = true) },
    ) {
        ToolsetsBody(viewModel = viewModel, modifier = Modifier.fillMaxSize())
    }
}
