package com.m57.hermescontrol.ui.model

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.model.AuxiliaryTaskAssignment
import com.m57.hermescontrol.data.model.ModelProvider
import com.m57.hermescontrol.data.model.PinnedModel
import com.m57.hermescontrol.data.model.ProfileInfo
import com.m57.hermescontrol.ui.common.HermesTooltip
import com.m57.hermescontrol.ui.model.components.ModelCapabilitySummary
import com.m57.hermescontrol.ui.model.components.ProviderUsageChip
import com.m57.hermescontrol.ui.settings.components.SettingsGroupHeader
import com.m57.hermescontrol.ui.settings.components.SettingsSegmentedCard
import com.m57.hermescontrol.ui.common.ExpressiveIconButton as IconButton

/*
 * Fork (homie): the Models tab in the segmented settings language (SettingsGroupHeader +
 * ListItemDefaults.segmentedShapes), matching Settings and the bot profile pages.
 */

/** Header plus caption of the "Model settings" group. */
@Composable
internal fun ModelSettingsHeader(modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth()) {
        SettingsGroupHeader(title = stringResource(R.string.model_settings))
        Text(
            text = stringResource(R.string.model_new_sessions),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
        )
    }
}

/** Main model, auxiliary tasks and MoA as three segmented navigation rows. */
@Composable
internal fun ModelSettingsGroup(
    mainProvider: String,
    mainModel: String,
    auxTasks: List<AuxiliaryTaskAssignment>,
    moaEnabled: Boolean,
    moaSummary: String,
    onSetMainModel: () -> Unit,
    onConfigureAux: () -> Unit,
    onConfigureMoa: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val auxOverrideCount = auxTasks.count { a -> a.provider.isNotBlank() && a.provider != "auto" }
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
    ) {
        ModelSettingsItem(
            icon = Icons.Filled.Star,
            label = stringResource(R.string.model_main_label),
            value = if (mainProvider.isNotBlank()) "$mainProvider · $mainModel" else "(unset)",
            index = 0,
            onClick = onSetMainModel,
        )
        ModelSettingsItem(
            icon = Icons.Filled.Build,
            label = stringResource(R.string.model_aux_tasks_label),
            value =
                if (auxOverrideCount > 0) {
                    "$auxOverrideCount override · ${AUX_TASKS.size - auxOverrideCount} auto"
                } else {
                    "${AUX_TASKS.size} tasks · all auto"
                },
            index = 1,
            onClick = onConfigureAux,
        )
        ModelSettingsItem(
            icon = Icons.Filled.Psychology,
            label = stringResource(R.string.model_moa_label),
            value = if (moaEnabled) moaSummary else "not loaded",
            index = 2,
            onClick = onConfigureMoa,
            enabled = moaEnabled,
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ModelSettingsItem(
    icon: ImageVector,
    label: String,
    value: String,
    index: Int,
    onClick: () -> Unit,
    enabled: Boolean = true,
) {
    ListItem(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth(),
        shapes = ListItemDefaults.segmentedShapes(index = index, count = 3),
        colors = ListItemDefaults.segmentedColors(),
        leadingContent = {
            Icon(imageVector = icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        },
        content = { Text(text = label, style = MaterialTheme.typography.bodyLarge) },
        supportingContent = {
            Text(
                text = value,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        trailingContent = {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
    )
}

/** Group header with a trailing expand/collapse toggle (pinned models). */
@Composable
internal fun PinnedModelsHeader(
    isExpanded: Boolean,
    onToggleExpanded: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth().clickable(onClick = onToggleExpanded),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SettingsGroupHeader(
            title = stringResource(R.string.model_section_pinned),
            modifier = Modifier.weight(1f),
        )
        HermesTooltip(stringResource(R.string.content_desc_pinned_section_toggle)) {
            IconButton(onClick = onToggleExpanded) {
                Icon(
                    imageVector = if (isExpanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                    contentDescription = stringResource(R.string.content_desc_pinned_section_toggle),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** Pinned models as one segmented group. */
@Composable
internal fun PinnedModelsGroup(
    pinnedModels: List<PinnedModel>,
    isExpanded: Boolean,
    activeProfile: ProfileInfo?,
    onModelClick: (String, String) -> Unit,
    onUnpin: (String, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(visible = isExpanded, modifier = modifier) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
        ) {
            pinnedModels.forEachIndexed { index, pinned ->
                SettingsSegmentedCard(
                    index = index,
                    count = pinnedModels.size,
                    contentPadding = PaddingValues(0.dp),
                    onClick = { onModelClick(pinned.providerSlug, pinned.modelName) },
                ) {
                    ModelRow(
                        model = pinned.modelName,
                        subtitle = pinned.providerSlug,
                        isActive =
                            activeProfile?.provider == pinned.providerSlug &&
                                activeProfile.model == pinned.modelName,
                        isPinned = true,
                        onTogglePin = { onUnpin(pinned.providerSlug, pinned.modelName) },
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
            }
        }
    }
}

/** One provider as a segmented card; expands to its model list separated by hairlines. */
@Composable
internal fun ProviderSegment(
    provider: ModelProvider,
    index: Int,
    count: Int,
    isExpanded: Boolean,
    isCurrent: Boolean,
    query: String,
    activeProfile: ProfileInfo?,
    pinnedModels: List<PinnedModel>,
    onToggleExpand: () -> Unit,
    onModelClick: (String, String) -> Unit,
    onPin: (String, String) -> Unit,
    onUnpin: (String, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    SettingsSegmentedCard(
        index = index,
        count = count,
        modifier = modifier.animateContentSize(),
        containerColor = if (isCurrent) MaterialTheme.colorScheme.secondaryContainer else null,
        contentColor = if (isCurrent) MaterialTheme.colorScheme.onSecondaryContainer else null,
        onClick = onToggleExpand,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = provider.name, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = stringResource(R.string.model_label_slug, provider.slug),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                ProviderUsageChip(provider, modifier = Modifier.padding(top = 4.dp))
            }
            if (isCurrent) {
                Text(
                    text = stringResource(R.string.model_status_current),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                )
            }
            Icon(
                imageVector = if (isExpanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                contentDescription =
                    stringResource(
                        if (isExpanded) {
                            R.string.content_desc_collapse_provider
                        } else {
                            R.string.content_desc_expand_provider
                        },
                        provider.name,
                    ),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(24.dp),
            )
        }

        provider.warning?.takeIf { it.isNotBlank() }?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(top = 8.dp),
            )
        }

        AnimatedVisibility(visible = isExpanded) {
            Column(modifier = Modifier.padding(top = 12.dp)) {
                Text(
                    text = stringResource(R.string.model_label_available),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(bottom = 4.dp),
                )
                val models = provider.models.orEmpty()
                val filteredModels =
                    if (query.isBlank()) models else models.filter { it.contains(query, ignoreCase = true) }
                if (filteredModels.isEmpty()) {
                    Text(
                        text = stringResource(R.string.model_no_models),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    filteredModels.forEachIndexed { i, model ->
                        if (i > 0) {
                            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                        }
                        val isPinned = pinnedModels.any { it.providerSlug == provider.slug && it.modelName == model }
                        ModelRow(
                            model = model,
                            subtitle = null,
                            capabilities = { ModelCapabilitySummary(provider.capabilities?.get(model)) },
                            isActive = activeProfile?.provider == provider.slug && activeProfile.model == model,
                            isPinned = isPinned,
                            onTogglePin = {
                                if (isPinned) onUnpin(provider.slug, model) else onPin(provider.slug, model)
                            },
                            modifier =
                                Modifier
                                    .clickable { onModelClick(provider.slug, model) }
                                    .padding(vertical = 8.dp),
                        )
                    }
                }
            }
        }
    }
}

/** Model line: name (+ subtitle/capabilities), active check and pin toggle. */
@Composable
private fun ModelRow(
    model: String,
    subtitle: String?,
    isActive: Boolean,
    isPinned: Boolean,
    onTogglePin: () -> Unit,
    modifier: Modifier = Modifier,
    capabilities: (@Composable () -> Unit)? = null,
) {
    val pinLabel =
        stringResource(if (isPinned) R.string.content_desc_unpin_model else R.string.content_desc_pin_model)
    Row(
        modifier = modifier.fillMaxWidth().heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            // Weight + wrap: a long model name grows the row instead of pushing the buttons off-screen.
            Text(
                text = model,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            )
            subtitle?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            capabilities?.invoke()
        }
        if (isActive) {
            Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = stringResource(R.string.content_desc_active_model),
                tint = MaterialTheme.colorScheme.primary,
            )
        }
        HermesTooltip(pinLabel) {
            IconButton(onClick = onTogglePin) {
                Icon(
                    imageVector = if (isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                    contentDescription = pinLabel,
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}
