package com.m57.hermescontrol.ui.model

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.local.AuthManager
import com.m57.hermescontrol.data.local.DataScope
import com.m57.hermescontrol.data.model.ModelProvider
import com.m57.hermescontrol.data.model.ModelRoute
import com.m57.hermescontrol.data.model.profileReasoningChoicesFor
import com.m57.hermescontrol.data.model.profileReasoningStored
import com.m57.hermescontrol.data.model.resolveProfileReasoning
import com.m57.hermescontrol.ui.common.HermesTooltip
import com.m57.hermescontrol.ui.model.components.reasoningEffortLabel
import com.m57.hermescontrol.ui.settings.components.SettingsGroupHeader
import com.m57.hermescontrol.ui.settings.components.SettingsSegmentedCard
import com.m57.hermescontrol.ui.common.ExpressiveIconButton as IconButton

/** Fork (homie): the ordered backup models; with none configured a hint and the add row show. */
@Composable
internal fun BackupModelsSection(
    state: BackupModelsUiState,
    mainProvider: String,
    mainModel: String,
    providers: List<ModelProvider>,
    dataScope: DataScope?,
    onAdd: () -> Unit,
    onChange: (BackupModel) -> Unit,
    onMove: (BackupModel, Int) -> Unit,
    onRemove: (BackupModel) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val models = state.models
    if (models == null && !state.loadFailed) return
    Column(
        modifier = modifier.fillMaxWidth().testTag("model_backups"),
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
    ) {
        SettingsGroupHeader(title = stringResource(R.string.model_backup_title))
        if (models == null) {
            SettingsSegmentedCard(index = 0, count = 1, onClick = onRetry) {
                Text(
                    text = stringResource(R.string.model_backup_load_failed),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            return@Column
        }
        val caption = if (models.isEmpty()) R.string.model_backup_empty else R.string.model_backup_caption
        Text(
            text = stringResource(caption),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
        )
        val count = models.size + 1
        models.forEachIndexed { index, entry ->
            SettingsSegmentedCard(
                index = index,
                count = count,
                contentPadding = PaddingValues(start = 16.dp, top = 4.dp, end = 4.dp, bottom = 4.dp),
                onClick = if (state.busy) null else ({ onChange(entry) }),
                modifier = Modifier.testTag("model_backup_$index"),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(text = "${index + 1}. ${entry.model}", style = MaterialTheme.typography.bodyLarge)
                        val isMain = entry.sameRoute(mainProvider, mainModel)
                        Text(
                            text =
                                if (isMain) {
                                    stringResource(R.string.model_backup_is_main, entry.provider)
                                } else {
                                    backupModelSubtitle(
                                        provider = entry.provider,
                                        model = entry.model,
                                        providers = providers,
                                        dataScope = dataScope,
                                    )
                                },
                            style = MaterialTheme.typography.bodySmall,
                            color =
                                if (isMain) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                        )
                    }
                    BackupAction(
                        label = stringResource(R.string.model_backup_move_up, entry.model),
                        icon = Icons.Filled.KeyboardArrowUp,
                        enabled = !state.busy && index > 0,
                        onClick = { onMove(entry, -1) },
                    )
                    BackupAction(
                        label = stringResource(R.string.model_backup_move_down, entry.model),
                        icon = Icons.Filled.KeyboardArrowDown,
                        enabled = !state.busy && index < models.lastIndex,
                        onClick = { onMove(entry, 1) },
                    )
                    BackupAction(
                        label = stringResource(R.string.model_backup_remove, entry.model),
                        icon = Icons.Filled.Close,
                        enabled = !state.busy,
                        onClick = { onRemove(entry) },
                    )
                }
            }
        }
        SettingsSegmentedCard(
            index = models.size,
            count = count,
            onClick = if (state.busy) null else onAdd,
            modifier = Modifier.testTag("model_backup_add"),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(text = stringResource(R.string.model_backup_add), style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

/** Fork (homie): shows the saved reasoning level of a backup route beside its provider. */
@Composable
private fun backupModelSubtitle(
    provider: String,
    model: String,
    providers: List<ModelProvider>,
    dataScope: DataScope?,
): String {
    val stored =
        dataScope
            ?.let { AuthManager.getProfileModelReasoning(it).profileReasoningStored(ModelRoute(model, provider)) }
            ?: return provider
    val capabilities = providers.firstOrNull { it.slug == provider }?.capabilities?.get(model)
    val resolved = resolveProfileReasoning(stored, profileReasoningChoicesFor(capabilities)).effort ?: return provider
    return "$provider · ${reasoningEffortLabel(resolved)}"
}

@Composable
private fun BackupAction(
    label: String,
    icon: ImageVector,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    HermesTooltip(label) {
        IconButton(onClick = onClick, enabled = enabled) {
            Icon(icon, contentDescription = label)
        }
    }
}
