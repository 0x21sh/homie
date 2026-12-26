package com.m57.hermescontrol.ui.projects

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.m57.hermescontrol.R
import com.m57.hermescontrol.ui.common.EmptyState
import com.m57.hermescontrol.ui.common.ErrorState
import com.m57.hermescontrol.ui.common.GroupedCard
import com.m57.hermescontrol.ui.common.GroupedRow
import com.m57.hermescontrol.ui.common.HermesScaffold
import com.m57.hermescontrol.ui.common.NavIcon
import com.m57.hermescontrol.ui.common.SkeletonListState
import com.m57.hermescontrol.ui.common.ToastEffect
import com.m57.hermescontrol.ui.settings.components.SettingsPageColumn

@Composable
fun ProjectsScreen(
    modifier: Modifier = Modifier,
    viewModel: ProjectsViewModel = viewModel { ProjectsViewModel() },
    onBack: (() -> Unit)? = null,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ToastEffect(toastMessage = state.toastMessage, onClearToast = viewModel::clearToast)

    HermesScaffold(
        modifier = modifier,
        title = { Text(stringResource(R.string.screen_projects)) },
        navigationIcon = onBack?.let { NavIcon.Back(it) },
        isRefreshing = state.isLoading && state.projects.isNotEmpty(),
        onRefresh = viewModel::load,
    ) {
        when {
            state.errorMessage != null && state.projects.isEmpty() -> {
                ErrorState(message = state.errorMessage.orEmpty(), onRetry = viewModel::load)
            }

            state.isLoading && state.projects.isEmpty() -> {
                SkeletonListState()
            }

            state.projects.isEmpty() -> {
                EmptyState(title = stringResource(R.string.projects_empty_title), icon = Icons.Outlined.Folder)
            }

            else -> {
                SettingsPageColumn {
                    GroupedCard(
                        rows =
                            state.projects.map { project ->
                                {
                                    val active = project.id == state.activeId
                                    GroupedRow(
                                        title = project.name.trim().ifEmpty { project.slug ?: project.id },
                                        subtitle =
                                            project.description?.takeIf(String::isNotBlank)
                                                ?: project.primaryPath,
                                        icon = Icons.Outlined.Folder,
                                        showChevron = false,
                                        enabled = !state.selecting,
                                        onClick = { viewModel.select(project) },
                                        modifier =
                                            Modifier
                                                .semantics { selected = active }
                                                .testTag("project_row_${project.id}"),
                                        trailing = {
                                            if (active) {
                                                Icon(
                                                    Icons.Outlined.Check,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                )
                                            }
                                        },
                                    )
                                }
                            },
                    )
                }
            }
        }
    }
}
