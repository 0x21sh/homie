package com.m57.hermescontrol.ui.model.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.m57.hermescontrol.R
import com.m57.hermescontrol.applock.ModalBottomSheet
import com.m57.hermescontrol.data.model.ModelCapabilities
import com.m57.hermescontrol.data.model.ModelProvider
import com.m57.hermescontrol.data.model.PinnedModel
import com.m57.hermescontrol.data.model.profileReasoningChoicesFor
import com.m57.hermescontrol.data.model.resolveProfileReasoning
import com.m57.hermescontrol.theme.Motion
import com.m57.hermescontrol.theme.rememberAnimationsEnabled
import com.m57.hermescontrol.ui.common.HermesTooltip
import com.m57.hermescontrol.ui.common.LoadingState
import com.m57.hermescontrol.ui.common.SearchBar
import com.m57.hermescontrol.ui.common.SheetHeader
import com.m57.hermescontrol.ui.common.TonalDefaults
import com.m57.hermescontrol.ui.common.ExpressiveIconButton as IconButton
import com.m57.hermescontrol.ui.common.ExpressiveSwitch as Switch

private val GroupOuterCorner = TonalDefaults.CardRadius
private val GroupInnerCorner = 6.dp

/**
 * Reusable model picker used by both the global model screen and the
 * in-session `/model` hot-swap (issue #589). Selecting a provider/model pair
 * invokes [onSelect]; the consumer decides what to do with it (global
 * `config.yaml` assignment vs. a session-scoped `/model` slash command).
 *
 * Fork (homie): rendered as a modal bottom sheet in the redesign style
 * (grouped rounded cards per provider, highlighted active model) instead of
 * the upstream AlertDialog. The API is unchanged apart from [currentModel].
 *
 * [pinnedModels] renders a pinned section at the top (mirrors the global model
 * screen's pin section) so frequently-used models are one tap away.
 * [onPinToggle] allows pinning and unpinning models directly inside the picker.
 * [currentModel] ("provider/model" or bare model id) marks the active row and
 * opens its provider group.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModelPickerDialog(
    providers: List<ModelProvider>,
    title: String,
    isLoading: Boolean = false,
    pinnedModels: List<PinnedModel> = emptyList(),
    onPinToggle: ((provider: String, model: String) -> Unit)? = null,
    showUseDefaultOption: Boolean = false,
    useDefaultEnabled: Boolean = true,
    onUseDefault: (() -> Unit)? = null,
    // Daybreak (issue #420): profile-wide switch, shown only on rows whose
    // `capabilities.daybreak` is true and only when the host wires the toggle.
    daybreakEnabled: Boolean = false,
    daybreakPending: Boolean = false,
    onDaybreakToggle: ((Boolean) -> Unit)? = null,
    currentModel: String? = null,
    // Fork (homie): inline reasoning picker for the main-model sheet. The model's server ladder
    // sits directly above the provider list and the chosen level is handed back with the pick.
    showReasoningSelector: Boolean = false,
    initialReasoning: String? = null,
    onSelectWithReasoning: (
        (
            provider: String,
            model: String,
            reasoning: String?,
            fellBackFrom: String?,
        ) -> Unit
    )? = null,
    onSelect: (provider: String, model: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var pickerQuery by remember { mutableStateOf("") }
    var expandedProviderSlug by remember(providers.isEmpty(), currentModel) {
        mutableStateOf(currentProviderSlug(currentModel, providers))
    }
    val animationsEnabled = rememberAnimationsEnabled()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    // Fork (homie): the inline ladder follows the model's reported levels; the selected level
    // survives a provider switch and falls back to a valid one when the target does not offer it.
    val currentCapabilities = remember(currentModel, providers) { capabilitiesForModel(currentModel, providers) }
    val initialChoices = remember(currentCapabilities) { profileReasoningChoicesFor(currentCapabilities) }
    val initialResolution =
        remember(initialReasoning, initialChoices) { resolveProfileReasoning(initialReasoning, initialChoices) }
    var reasoningChoices by remember(initialChoices) { mutableStateOf(initialChoices) }
    var reasoningEffort by remember(initialResolution) { mutableStateOf(initialResolution.effort) }
    var reasoningFallbackFrom by remember(initialResolution) { mutableStateOf(initialResolution.fellBackFrom) }

    fun chooseModel(
        provider: String,
        model: String,
    ) {
        if (!showReasoningSelector) {
            onSelect(provider, model)
            return
        }
        val capabilities = providers.firstOrNull { it.slug == provider }?.capabilities?.get(model)
        val choices = profileReasoningChoicesFor(capabilities)
        val resolution = resolveProfileReasoning(reasoningEffort, choices)
        reasoningChoices = choices
        reasoningEffort = resolution.effort
        reasoningFallbackFrom = resolution.fellBackFrom
        onSelectWithReasoning?.invoke(provider, model, resolution.effort, resolution.fellBackFrom)
            ?: onSelect(provider, model)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("model_picker_sheet"),
        ) {
            SheetHeader(title = title, onClose = onDismiss, contentPadding = TonalDefaults.InsetSheetHeader)

            if (isLoading && providers.isEmpty() && pinnedModels.isEmpty()) {
                LoadingState(
                    subtitle = stringResource(R.string.model_picker_loading),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 32.dp),
                )
                return@Column
            }
            if (providers.isEmpty() && pinnedModels.isEmpty()) {
                Text(
                    text = stringResource(R.string.model_picker_no_models),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp, bottom = 32.dp),
                )
                return@Column
            }

            val providerBySlug = remember(providers) { providers.associateBy { it.slug } }

            if (showReasoningSelector) {
                ReasoningEffortSelector(
                    choices = reasoningChoices,
                    selected = reasoningEffort,
                    fellBackFrom = reasoningFallbackFrom,
                    modifier = Modifier.padding(top = 4.dp, bottom = 8.dp),
                    onSelect = { effort ->
                        reasoningEffort = effort
                        reasoningFallbackFrom = null
                    },
                )
            }

            // #1697: pinned rows have no provider header to lean on, so
            // search also matches the provider label shown on the row.
            val filteredPinned =
                remember(pickerQuery, pinnedModels, providerBySlug) {
                    if (pickerQuery.isBlank()) {
                        pinnedModels
                    } else {
                        pinnedModels.filter {
                            it.modelName.contains(pickerQuery, ignoreCase = true) ||
                                it.providerSlug.contains(pickerQuery, ignoreCase = true) ||
                                pinnedProviderLabel(it, providerBySlug)
                                    .contains(pickerQuery, ignoreCase = true)
                        }
                    }
                }

            val pinnedSet =
                remember(pinnedModels) {
                    pinnedModels.map { "${it.providerSlug}:${it.modelName}" }.toSet()
                }

            val filteredProvidersWithModels =
                remember(pickerQuery, providers) {
                    providers.mapNotNull { provider ->
                        val matchingModels =
                            provider.models.orEmpty().filter { model ->
                                pickerQuery.isBlank() ||
                                    provider.name.contains(pickerQuery, ignoreCase = true) ||
                                    provider.slug.contains(pickerQuery, ignoreCase = true) ||
                                    model.contains(pickerQuery, ignoreCase = true)
                            }
                        if (matchingModels.isNotEmpty()) provider to matchingModels else null
                    }
                }

            LaunchedEffect(filteredProvidersWithModels) {
                if (
                    expandedProviderSlug != null &&
                    filteredProvidersWithModels.none { (provider, _) -> provider.slug == expandedProviderSlug }
                ) {
                    expandedProviderSlug = null
                }
            }

            SearchBar(
                query = pickerQuery,
                onQueryChange = { pickerQuery = it },
                placeholder = stringResource(R.string.model_picker_search),
            )

            LazyColumn(
                modifier = Modifier.fillMaxWidth().heightIn(max = 560.dp),
                contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                if (showUseDefaultOption && onUseDefault != null && pickerQuery.isBlank()) {
                    item(key = "use-default-model-row") {
                        UseDefaultModelRow(enabled = useDefaultEnabled, onClick = onUseDefault)
                    }
                }

                // ── Pinned section ──
                if (filteredPinned.isNotEmpty()) {
                    item(key = "pinned-header") {
                        SectionLabel(
                            text = stringResource(R.string.model_section_pinned),
                            icon = true,
                        )
                    }
                    itemsIndexed(
                        filteredPinned,
                        key = { _, it -> "pinned:${it.providerSlug}:${it.modelName}" },
                    ) { index, pinned ->
                        val caps = providerBySlug[pinned.providerSlug]?.capabilities?.get(pinned.modelName)
                        ModelItemCard(
                            modelName = pinned.modelName,
                            isPinned = true,
                            isCurrent = isCurrentModel(currentModel, pinned.providerSlug, pinned.modelName),
                            shape = groupShape(index, filteredPinned.size),
                            onPinToggle =
                                onPinToggle?.let { toggle -> { toggle(pinned.providerSlug, pinned.modelName) } },
                            onClick = { chooseModel(pinned.providerSlug, pinned.modelName) },
                            capabilities = caps,
                            providerLabel = pinnedProviderLabel(pinned, providerBySlug),
                            daybreakEnabled = daybreakEnabled,
                            daybreakPending = daybreakPending,
                            onDaybreakToggle = onDaybreakToggle,
                        )
                    }
                    item(key = "pinned-spacer") { Box(Modifier.padding(top = 8.dp)) }
                }

                // ── Providers: one rounded group per provider, models inside when expanded ──
                filteredProvidersWithModels.forEach { (provider, models) ->
                    val isExpanded = expandedProviderSlug == provider.slug
                    val hasCurrent = models.any { isCurrentModel(currentModel, provider.slug, it) }
                    item(key = "header:${provider.slug}") {
                        ProviderHeader(
                            provider = provider,
                            modelCount = models.size,
                            isExpanded = isExpanded,
                            hasCurrent = hasCurrent,
                            animationsEnabled = animationsEnabled,
                            shape =
                                if (isExpanded) {
                                    groupShape(0, models.size + 1)
                                } else {
                                    RoundedCornerShape(GroupOuterCorner)
                                },
                            onClick = { expandedProviderSlug = if (isExpanded) null else provider.slug },
                        )
                    }
                    if (isExpanded) {
                        itemsIndexed(
                            items = models,
                            key = { _, model -> "${provider.slug}:$model" },
                        ) { index, model ->
                            ModelItemCard(
                                modelName = model,
                                isPinned = "${provider.slug}:$model" in pinnedSet,
                                isCurrent = isCurrentModel(currentModel, provider.slug, model),
                                shape = groupShape(index + 1, models.size + 1),
                                onPinToggle = onPinToggle?.let { toggle -> { toggle(provider.slug, model) } },
                                onClick = { chooseModel(provider.slug, model) },
                                capabilities = provider.capabilities?.get(model),
                                daybreakEnabled = daybreakEnabled,
                                daybreakPending = daybreakPending,
                                onDaybreakToggle = onDaybreakToggle,
                            )
                        }
                    }
                    item(key = "gap:${provider.slug}") { Box(Modifier.padding(top = 6.dp)) }
                }
            }
        }
    }
}

/** Fork (homie): capabilities of the model named by [current] ("provider/model" or bare id). */
private fun capabilitiesForModel(
    current: String?,
    providers: List<ModelProvider>,
): ModelCapabilities? {
    if (current.isNullOrBlank()) return null
    providers.forEach { provider ->
        val model =
            provider.models.orEmpty().firstOrNull { isCurrentModel(current, provider.slug, it) } ?: return@forEach
        return provider.capabilities?.get(model)
    }
    return null
}

/**
 * Fork (homie): true when [current] (the session's "provider/model" id, or a bare
 * model id) names [model] served by [providerSlug]. Model ids may contain '/'
 * themselves ("openai/gpt-5"), so a bare match is only exact equality.
 */
internal fun isCurrentModel(
    current: String?,
    providerSlug: String,
    model: String,
): Boolean {
    if (current.isNullOrBlank()) return false
    return current.equals("$providerSlug/$model", ignoreCase = true) ||
        current.equals(model, ignoreCase = true)
}

/** Fork (homie): provider group to open when the picker shows up, the one holding [current]. */
internal fun currentProviderSlug(
    current: String?,
    providers: List<ModelProvider>,
): String? {
    if (current.isNullOrBlank()) return null
    return providers.firstOrNull { p -> p.models.orEmpty().any { current.equals("${p.slug}/$it", true) } }?.slug
        ?: providers.firstOrNull { p -> p.models.orEmpty().any { current.equals(it, true) } }?.slug
}

/** Segmented card shape: outer corners round, inner corners tight (settings group style). */
private fun groupShape(
    index: Int,
    count: Int,
): Shape {
    val top = if (index == 0) GroupOuterCorner else GroupInnerCorner
    val bottom = if (index == count - 1) GroupOuterCorner else GroupInnerCorner
    return RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom)
}

@Composable
private fun SectionLabel(
    text: String,
    icon: Boolean = false,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.padding(start = 4.dp, top = 4.dp, bottom = 6.dp).semantics { heading() },
    ) {
        if (icon) {
            Icon(
                imageVector = Icons.Filled.PushPin,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(14.dp),
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
private fun ProviderHeader(
    provider: ModelProvider,
    modelCount: Int,
    isExpanded: Boolean,
    hasCurrent: Boolean,
    animationsEnabled: Boolean,
    shape: Shape,
    onClick: () -> Unit,
) {
    val rotation by animateFloatAsState(
        targetValue = if (isExpanded) 180f else 0f,
        animationSpec = if (animationsEnabled) tween(Motion.DURATION_SHORT_MS, easing = Motion.Standard) else snap(),
        label = "provider-chevron",
    )
    Surface(
        modifier = Modifier.fillMaxWidth().clip(shape).clickable(onClick = onClick),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = provider.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (hasCurrent) {
                        // Dot marks the group that holds the active model while it is collapsed.
                        Box(
                            Modifier
                                .size(8.dp)
                                .background(MaterialTheme.colorScheme.primary, CircleShape),
                        )
                    }
                }
                ProviderUsageChip(provider)
            }
            Text(
                text = pluralStringResource(R.plurals.model_provider_count, modelCount, modelCount),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Icon(
                imageVector = Icons.Filled.KeyboardArrowDown,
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
                modifier = Modifier.size(24.dp).rotate(rotation),
            )
        }
    }
}

@Composable
private fun ModelItemCard(
    modelName: String,
    isPinned: Boolean,
    onPinToggle: (() -> Unit)?,
    onClick: () -> Unit,
    shape: Shape,
    modifier: Modifier = Modifier,
    isCurrent: Boolean = false,
    capabilities: ModelCapabilities? = null,
    // Only set where no provider header gives context (pinned rows, #1697).
    providerLabel: String? = null,
    daybreakEnabled: Boolean = false,
    daybreakPending: Boolean = false,
    onDaybreakToggle: ((Boolean) -> Unit)? = null,
) {
    val currentLabel = stringResource(R.string.model_picker_current)
    val container =
        if (isCurrent) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh
    val onContainer =
        if (isCurrent) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
    val onContainerVariant =
        if (isCurrent) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
    Surface(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .clip(shape)
                .clickable(onClick = onClick)
                .semantics {
                    selected = isCurrent
                    if (isCurrent) stateDescription = currentLabel
                },
        shape = shape,
        color = container,
        contentColor = onContainer,
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = modelName,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Medium,
                    color = onContainer,
                    // No maxLines/ellipsis: a long model name wraps so the full
                    // name stays readable while the pin button keeps its spot.
                )
                if (providerLabel != null) {
                    Text(
                        text = providerLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = onContainerVariant,
                    )
                }
                ModelCapabilitySummary(capabilities)
                if (capabilities?.daybreak == true && onDaybreakToggle != null) {
                    DaybreakToggleRow(
                        enabled = daybreakEnabled,
                        pending = daybreakPending,
                        onToggle = onDaybreakToggle,
                    )
                }
            }
            if (isCurrent) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    tint = onContainer,
                    modifier = Modifier.padding(horizontal = 4.dp).size(20.dp),
                )
            }
            if (onPinToggle != null) {
                val pinLabel =
                    stringResource(if (isPinned) R.string.content_desc_unpin_model else R.string.content_desc_pin_model)
                HermesTooltip(label = pinLabel) {
                    IconButton(onClick = onPinToggle) {
                        Icon(
                            imageVector = if (isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                            contentDescription = pinLabel,
                            tint =
                                when {
                                    isPinned && isCurrent -> onContainer
                                    isPinned -> MaterialTheme.colorScheme.primary
                                    else -> onContainerVariant.copy(alpha = 0.5f)
                                },
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

/**
 * #1697: pinned rows have no provider header to lean on, so they carry the
 * provider themselves. Prefers the catalog's display name and falls back to
 * the slug while the catalog is still loading or after the provider is gone.
 */
internal fun pinnedProviderLabel(
    pinned: PinnedModel,
    providerBySlug: Map<String, ModelProvider>,
): String = providerBySlug[pinned.providerSlug]?.name?.takeIf { it.isNotBlank() } ?: pinned.providerSlug

/**
 * Daybreak switch (issue #420): profile-wide `agent.daybreak`, not per model or session.
 * The backend applies it only on models this account's catalog lists for Daybreak.
 */
@Composable
private fun DaybreakToggleRow(
    enabled: Boolean,
    pending: Boolean,
    onToggle: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.model_daybreak_label),
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = stringResource(R.string.model_daybreak_profile_wide),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        val daybreakLabel = stringResource(R.string.model_daybreak_label)
        val daybreakState =
            stringResource(if (enabled) R.string.model_daybreak_on else R.string.model_daybreak_off)
        Switch(
            checked = enabled,
            onCheckedChange = onToggle,
            enabled = !pending,
            modifier =
                Modifier.semantics {
                    contentDescription = daybreakLabel
                    stateDescription = daybreakState
                },
        )
    }
}

@Composable
private fun UseDefaultModelRow(
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val tint =
        if (enabled) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
        }
    Surface(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp)
                .heightIn(min = 52.dp)
                .clip(RoundedCornerShape(GroupOuterCorner))
                .clickable(enabled = enabled, onClick = onClick),
        shape = RoundedCornerShape(GroupOuterCorner),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.RestartAlt,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = stringResource(R.string.model_picker_use_default),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = tint,
            )
        }
    }
}

@androidx.compose.ui.tooling.preview.Preview(widthDp = 320, showBackground = true)
@Composable
private fun UseDefaultModelRowPreview() {
    com.m57.hermescontrol.theme.HermesControlTheme {
        Surface {
            Column(modifier = Modifier.padding(12.dp)) {
                UseDefaultModelRow(enabled = true, onClick = {})
                UseDefaultModelRow(enabled = false, onClick = {})
            }
        }
    }
}
