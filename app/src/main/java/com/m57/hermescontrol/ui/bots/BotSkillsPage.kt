package com.m57.hermescontrol.ui.bots

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.m57.hermescontrol.R
import com.m57.hermescontrol.ui.common.HermesScaffold
import com.m57.hermescontrol.ui.common.NavIcon
import com.m57.hermescontrol.ui.skills.SkillsActions
import com.m57.hermescontrol.ui.skills.SkillsBody
import com.m57.hermescontrol.ui.skills.SkillsViewMode
import com.m57.hermescontrol.ui.skills.SkillsViewModel

// Fork (homie): bot settings open Skills as a standalone page with a back arrow.

@Composable
internal fun BotSkillsPage(
    viewModel: SkillsViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) { viewModel.loadSkills() }
    HermesScaffold(
        title = { Text(stringResource(R.string.screen_skills)) },
        navigationIcon = NavIcon.Back(onBack),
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
