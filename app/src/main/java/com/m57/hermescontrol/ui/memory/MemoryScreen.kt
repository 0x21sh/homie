package com.m57.hermescontrol.ui.memory

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.m57.hermescontrol.R
import com.m57.hermescontrol.applock.AlertDialog
import com.m57.hermescontrol.ui.common.EmptyState
import com.m57.hermescontrol.ui.common.ErrorState
import com.m57.hermescontrol.ui.common.HermesScaffold
import com.m57.hermescontrol.ui.common.HermesTooltip
import com.m57.hermescontrol.ui.common.NavIcon
import com.m57.hermescontrol.ui.common.SkeletonListState
import com.m57.hermescontrol.ui.common.ToastEffect
import com.m57.hermescontrol.ui.common.TonalDivider
import com.m57.hermescontrol.ui.settings.components.SettingsGroup
import com.m57.hermescontrol.ui.settings.components.SettingsPageColumn
import com.m57.hermescontrol.ui.common.ExpressiveIconButton as IconButton
import com.m57.hermescontrol.ui.common.ExpressiveTextButton as TextButton

@Composable
fun MemoryScreen(
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    viewModel: MemoryViewModel = viewModel { MemoryViewModel() },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var deleteTarget by remember { mutableStateOf<MemoryEntry?>(null) }

    LaunchedEffect(Unit) { viewModel.load() }
    ToastEffect(toastMessage = state.toastMessage, onClearToast = viewModel::clearToast)

    deleteTarget?.let { entry ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text(stringResource(R.string.memory_delete_title)) },
            text = { Text(entry.text.take(200)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        deleteTarget = null
                        viewModel.delete(entry)
                    },
                    modifier = Modifier.testTag("memory_delete_confirm"),
                ) {
                    Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }

    HermesScaffold(
        modifier = modifier,
        title = { Text(stringResource(R.string.screen_memory)) },
        navigationIcon = onBack?.let { NavIcon.Back(it) },
        isRefreshing = state.isLoading && state.entries != null,
        onRefresh = viewModel::load,
    ) {
        val entries = state.entries
        val pending = state.pending.orEmpty()
        // A review message alone must not replace the load error and its retry button.
        val hasReview =
            pending.isNotEmpty() || (entries != null && (state.pendingError != null || state.pendingGone > 0))
        when {
            entries == null && !hasReview && state.errorMessage != null -> {
                ErrorState(message = state.errorMessage.orEmpty(), onRetry = viewModel::load)
            }

            entries == null && !hasReview -> {
                SkeletonListState()
            }

            entries?.isEmpty() == true && !hasReview -> {
                EmptyState(
                    title = stringResource(R.string.memory_empty_title),
                    subtitle = stringResource(R.string.memory_empty_desc),
                )
            }

            else -> {
                SettingsPageColumn {
                    MemoryPendingSection(
                        items = pending,
                        error = state.pendingError,
                        goneCount = state.pendingGone,
                        reviewCount = state.reviewCount,
                        enabled = !state.reviewing,
                        onReview = viewModel::review,
                        onReviewAll = viewModel::reviewAll,
                    )
                    if (entries == null) {
                        state.errorMessage?.let {
                            Text(it, color = MaterialTheme.colorScheme.error)
                        }
                    }
                    entries.orEmpty().groupBy { it.aboutUser }.forEach { (aboutUser, group) ->
                        SettingsGroup(
                            title =
                                stringResource(
                                    if (aboutUser) R.string.memory_group_user else R.string.memory_group_notes,
                                ),
                        ) {
                            group.forEachIndexed { index, entry ->
                                MemoryEntryRow(
                                    entry = entry,
                                    divider = index > 0,
                                    enabled = state.deletingId == null,
                                    onDelete = { deleteTarget = entry },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MemoryEntryRow(
    entry: MemoryEntry,
    divider: Boolean,
    enabled: Boolean,
    onDelete: () -> Unit,
) {
    if (divider) TonalDivider()
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, top = 8.dp, end = 4.dp, bottom = 8.dp)) {
        Text(
            text = entry.text,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f).align(Alignment.CenterVertically),
        )
        HermesTooltip(stringResource(R.string.action_delete)) {
            IconButton(onClick = onDelete, enabled = enabled, modifier = Modifier.testTag("memory_delete")) {
                Icon(Icons.Outlined.Delete, contentDescription = stringResource(R.string.action_delete))
            }
        }
    }
}
