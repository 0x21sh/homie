package com.m57.hermescontrol.ui.model.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.m57.hermescontrol.R
import com.m57.hermescontrol.applock.ModalBottomSheet
import com.m57.hermescontrol.data.model.ModelCapabilities
import com.m57.hermescontrol.data.model.ModelProvider
import com.m57.hermescontrol.data.model.PinnedModel
import com.m57.hermescontrol.data.model.profileReasoningChoicesFor
import com.m57.hermescontrol.data.model.reasoningSupport
import com.m57.hermescontrol.data.model.resolveProfileReasoning
import com.m57.hermescontrol.theme.onSurfaceSubtle
import com.m57.hermescontrol.theme.rememberAnimationsEnabled
import com.m57.hermescontrol.ui.common.HermesTooltip
import com.m57.hermescontrol.ui.common.LoadingState
import com.m57.hermescontrol.ui.common.SheetHeader
import com.m57.hermescontrol.ui.common.TonalDefaults
import com.m57.hermescontrol.ui.common.TonalDivider
import com.m57.hermescontrol.ui.common.ExpressiveIconButton as IconButton
import com.m57.hermescontrol.ui.common.ExpressiveSwitch as Switch

/**
 * Reusable model picker used by both the global model screen and the
 * in-session `/model` hot-swap (issue #589). Selecting a provider/model pair
 * invokes [onSelect]; the consumer decides what to do with it (global
 * `config.yaml` assignment vs. a session-scoped `/model` slash command).
 *
 * Fork (homie): rendered as a modal bottom sheet in the model-sheet redesign
 * (provider cards on the sheet tone, accent-contoured card for the provider holding
 * the current model, gradient-tinted row for the current model). The API is unchanged
 * apart from [currentModel], the reasoning parameters and [compact].
 *
 * [pinnedModels] renders a pinned section at the top (mirrors the global model
 * screen's pin section) so frequently-used models are one tap away.
 * [onPinToggle] allows pinning and unpinning models directly inside the picker.
 * [currentModel] ("provider/model" or bare model id) marks the active row and
 * the active provider card; every provider still starts collapsed and opens on tap. [compact]
 * keeps the same cards with tighter spacing for the small inline pickers.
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
    // Fork (homie): tighter spacing for the inline pickers (kanban override, bot model card).
    compact: Boolean = false,
    onSelect: (provider: String, model: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var pickerQuery by remember { mutableStateOf("") }
    // Fork (homie): every provider opens collapsed; the active one is marked on its card and a tap
    // expands its model list.
    var expandedProviderSlug by remember { mutableStateOf<String?>(null) }
    val activeProviderSlug = remember(currentModel, providers) { currentProviderSlug(currentModel, providers) }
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
        // Fork (homie): same sheet geometry in every design; Classic only changes the theme colors.
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
        contentColor = MaterialTheme.colorScheme.onSurface,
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
                    capabilities = currentCapabilities,
                    modifier = Modifier.padding(top = 6.dp, bottom = if (compact) 10.dp else 12.dp),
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

            ModelSearchField(
                query = pickerQuery,
                onQueryChange = { pickerQuery = it },
                placeholder = stringResource(R.string.model_picker_search),
                modifier = Modifier.padding(top = if (compact) 2.dp else 4.dp),
            )

            LazyColumn(
                modifier = Modifier.fillMaxWidth().heightIn(max = 560.dp),
                contentPadding = PaddingValues(top = if (compact) 8.dp else 12.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 10.dp),
            ) {
                if (showUseDefaultOption && onUseDefault != null && pickerQuery.isBlank()) {
                    item(key = "use-default-model-row") {
                        UseDefaultModelRow(enabled = useDefaultEnabled, onClick = onUseDefault)
                    }
                }

                // ── Pinned section: one card, hairline between the rows ──
                if (filteredPinned.isNotEmpty()) {
                    item(key = "pinned-header") {
                        SectionLabel(text = stringResource(R.string.model_section_pinned))
                    }
                    item(key = "pinned-group") {
                        ProviderCardContainer(active = false) {
                            filteredPinned.forEachIndexed { index, pinned ->
                                if (index > 0) TonalDivider()
                                val caps = providerBySlug[pinned.providerSlug]?.capabilities?.get(pinned.modelName)
                                ModelItemRow(
                                    modelName = pinned.modelName,
                                    modifier =
                                        Modifier.testTag("model_item_${pinned.providerSlug}_${pinned.modelName}"),
                                    isPinned = true,
                                    isCurrent = isCurrentModel(currentModel, pinned.providerSlug, pinned.modelName),
                                    compact = compact,
                                    onPinToggle =
                                        onPinToggle?.let { toggle ->
                                            { toggle(pinned.providerSlug, pinned.modelName) }
                                        },
                                    onClick = { chooseModel(pinned.providerSlug, pinned.modelName) },
                                    capabilities = caps,
                                    providerLabel = pinnedProviderLabel(pinned, providerBySlug),
                                    daybreakEnabled = daybreakEnabled,
                                    daybreakPending = daybreakPending,
                                    onDaybreakToggle = onDaybreakToggle,
                                )
                            }
                        }
                    }
                }

                // ── Providers: one card per provider; its models open inside the same card ──
                filteredProvidersWithModels.forEach { (provider, models) ->
                    val isExpanded = expandedProviderSlug == provider.slug
                    val hasCurrent = provider.slug == activeProviderSlug
                    val currentModelName =
                        if (hasCurrent) {
                            models.firstOrNull { isCurrentModel(currentModel, provider.slug, it) }
                        } else {
                            null
                        }
                    item(key = "provider:${provider.slug}") {
                        ProviderCardContainer(
                            active = hasCurrent,
                            modifier = Modifier.testTag("model_provider_card_${provider.slug}"),
                        ) {
                            ProviderHeaderRow(
                                provider = provider,
                                modelCount = models.size,
                                isExpanded = isExpanded,
                                active = hasCurrent,
                                currentModelName = currentModelName,
                                animationsEnabled = animationsEnabled,
                                compact = compact,
                                onClick = { expandedProviderSlug = if (isExpanded) null else provider.slug },
                            )
                            if (isExpanded) {
                                models.forEachIndexed { _, model ->
                                    TonalDivider()
                                    ModelItemRow(
                                        modelName = model,
                                        modifier = Modifier.testTag("model_item_${provider.slug}_$model"),
                                        isPinned = "${provider.slug}:$model" in pinnedSet,
                                        isCurrent = isCurrentModel(currentModel, provider.slug, model),
                                        compact = compact,
                                        onPinToggle =
                                            onPinToggle?.let { toggle -> { toggle(provider.slug, model) } },
                                        onClick = { chooseModel(provider.slug, model) },
                                        capabilities = provider.capabilities?.get(model),
                                        daybreakEnabled = daybreakEnabled,
                                        daybreakPending = daybreakPending,
                                        onDaybreakToggle = onDaybreakToggle,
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

/** Fork (homie): section label — uppercase, letter-spaced, with a hairline running to the right edge. */
@Composable
private fun SectionLabel(text: String) {
    val scheme = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier =
            Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 4.dp, bottom = 2.dp).semantics {
                heading()
            },
    ) {
        Text(
            text = text.uppercase(),
            style =
                MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.5.sp,
                    letterSpacing = 0.6.sp,
                    fontWeight = FontWeight.Medium,
                ),
            color = scheme.onSurfaceSubtle,
            maxLines = 1,
            softWrap = false,
        )
        Box(
            modifier =
                Modifier
                    .weight(1f)
                    .padding(top = 1.dp)
                    .height(1.dp)
                    .background(scheme.outlineVariant)
                    .testTag("model_section_hairline"),
        )
    }
}

/**
 * Fork (homie): one model row inside a provider or pinned card. Monospace name, capability chips,
 * provider label / "current" marker; the current model carries the accent gradient and a check.
 */
@Composable
private fun ModelItemRow(
    modelName: String,
    isPinned: Boolean,
    onPinToggle: (() -> Unit)?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isCurrent: Boolean = false,
    compact: Boolean = false,
    capabilities: ModelCapabilities? = null,
    // Only set where no provider header gives context (pinned rows, #1697).
    providerLabel: String? = null,
    daybreakEnabled: Boolean = false,
    daybreakPending: Boolean = false,
    onDaybreakToggle: ((Boolean) -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val currentLabel = stringResource(R.string.model_picker_current)
    val gradient =
        if (isCurrent) {
            Brush.horizontalGradient(
                colors = listOf(scheme.primary.copy(alpha = 0.14f), scheme.primary.copy(alpha = 0.05f)),
            )
        } else {
            null
        }
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .then(if (gradient != null) Modifier.background(gradient) else Modifier)
                .clickable(onClick = onClick)
                .semantics {
                    selected = isCurrent
                    if (isCurrent) stateDescription = currentLabel
                }.padding(
                    start = 14.dp,
                    end = 4.dp,
                    top = if (compact) 8.dp else 10.dp,
                    bottom = if (compact) 8.dp else 10.dp,
                ),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = modelName,
                    style =
                        MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 13.5.sp,
                            lineHeight = 18.sp,
                        ),
                    fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (isCurrent) scheme.primary else scheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                ModelRowMeta(
                    capabilities = capabilities,
                    isCurrent = isCurrent,
                    providerLabel = providerLabel,
                    currentLabel = currentLabel,
                )
                capabilities?.configured_effort?.takeIf { it.isNotBlank() }?.let { effort ->
                    val label =
                        if (effort == "none") {
                            stringResource(R.string.model_reasoning_off_label)
                        } else {
                            reasoningEffortLabel(effort)
                        }
                    Text(
                        text = stringResource(R.string.homie_model_configured_effort, label),
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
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
                    tint = scheme.primary,
                    modifier = Modifier.size(18.dp),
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
                            tint = if (isPinned) scheme.primary else scheme.onSurfaceSubtle,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }
}

/** Fork (homie): chips + labels under a model name (Reasoning / Tools / Vision, provider, "current"). */
@Composable
private fun ModelRowMeta(
    capabilities: ModelCapabilities?,
    isCurrent: Boolean,
    providerLabel: String?,
    currentLabel: String,
) {
    val scheme = MaterialTheme.colorScheme
    val caps = capabilities
    val meta =
        buildList {
            caps?.context_window?.let { add("${it / 1000}K ctx") }
            caps?.max_output_tokens?.let { add("${it / 1000}K output") }
            caps?.model_family?.takeIf { it.isNotBlank() }?.let { add(it) }
        }
    val hasReasoning = caps?.reasoningSupport == true
    val alwaysOn = caps?.can_disable_reasoning == false
    if (!hasReasoning && !alwaysOn && meta.isEmpty() && providerLabel == null && !isCurrent) return
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (hasReasoning) {
            if (isCurrent) {
                AccentPill(text = stringResource(R.string.model_cap_reasoning))
            } else {
                NeutralChip(text = stringResource(R.string.model_cap_reasoning))
            }
        }
        if (caps != null && caps.reasoningSupport == false) {
            NeutralChip(text = stringResource(R.string.model_cap_no_reasoning))
        }
        if (alwaysOn) {
            NeutralChip(text = stringResource(R.string.chat_reasoning_always_on))
        }
        if (caps?.supports_tools == true) {
            NeutralChip(text = stringResource(R.string.model_cap_tools))
        }
        if (caps?.supports_vision == true) {
            NeutralChip(text = stringResource(R.string.model_cap_vision))
        }
        if (providerLabel != null) {
            Text(
                text = providerLabel,
                style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (isCurrent) {
            Text(
                text = currentLabel,
                style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
            )
        }
        if (meta.isNotEmpty()) {
            Text(
                text = meta.joinToString(" · "),
                style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurfaceSubtle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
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
    val scheme = MaterialTheme.colorScheme
    val tint =
        if (enabled) {
            scheme.primary
        } else {
            scheme.onSurface.copy(alpha = 0.38f)
        }
    Surface(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .clip(SheetCardShape)
                .clickable(enabled = enabled, onClick = onClick),
        shape = SheetCardShape,
        color = scheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, scheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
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
