package com.m57.hermescontrol.ui.model.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.model.ModelProvider
import com.m57.hermescontrol.data.model.usageStatus
import com.m57.hermescontrol.theme.Motion
import com.m57.hermescontrol.theme.modelSheetActiveCard
import com.m57.hermescontrol.theme.modelSheetActiveInk
import com.m57.hermescontrol.theme.modelSheetField
import com.m57.hermescontrol.theme.modelSheetInset
import com.m57.hermescontrol.theme.onSurfaceSubtle
import com.m57.hermescontrol.ui.common.HermesTooltip
import com.m57.hermescontrol.ui.common.ExpressiveIconButton as IconButton

/** Fork (homie): card corners of the model sheet (provider cards, pinned group, expanded group). */
internal val SheetCardShape = RoundedCornerShape(16.dp)

/** Fork (homie): pill search field of the model sheet — `#15161B`, hairline, 999dp radius. */
@Composable
internal fun ModelSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val pill = RoundedCornerShape(999.dp)
    BasicTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier.fillMaxWidth(),
        singleLine = true,
        cursorBrush = SolidColor(scheme.primary),
        textStyle = MaterialTheme.typography.bodyMedium.copy(color = scheme.onSurface, fontSize = 14.sp),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        decorationBox = { innerTextField ->
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .clip(pill)
                        .background(scheme.modelSheetField)
                        .border(1.dp, scheme.outlineVariant, pill)
                        .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = null,
                    tint = scheme.onSurfaceSubtle,
                    modifier = Modifier.size(17.dp),
                )
                Box(modifier = Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text(
                            text = placeholder,
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                            color = scheme.onSurfaceSubtle,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    innerTextField()
                }
                if (query.isNotEmpty()) {
                    HermesTooltip(stringResource(R.string.content_desc_clear_search)) {
                        IconButton(
                            onClick = { onQueryChange("") },
                            modifier = Modifier.size(24.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = stringResource(R.string.content_desc_clear_search),
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }
        },
    )
}

/**
 * Fork (homie): container of a provider card — 16dp radius, card tone, hairline, top inset
 * highlight. The active provider (it holds the current model) gets the accent-contoured card.
 */
@Composable
internal fun ProviderCardContainer(
    active: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = SheetCardShape,
        color = if (active) scheme.modelSheetActiveCard else scheme.surfaceContainerHigh,
        contentColor = scheme.onSurface,
        // Fork (homie): the active provider carries a full-strength accent outline (3:1 in both modes).
        border =
            BorderStroke(
                width = if (active) 1.5.dp else 1.dp,
                color = if (active) scheme.primary else scheme.outlineVariant,
            ),
    ) {
        Column(modifier = Modifier.fillMaxWidth().sheetTopHighlight(), content = content)
    }
}

/** Fork (homie): header row of a provider card (monogram, name, subtitle, count pill, chevron). */
@Composable
internal fun ProviderHeaderRow(
    provider: ModelProvider,
    modelCount: Int,
    isExpanded: Boolean,
    active: Boolean,
    currentModelName: String?,
    animationsEnabled: Boolean,
    compact: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val rotation by
        animateFloatAsState(
            targetValue = if (isExpanded) 180f else 0f,
            animationSpec =
                if (animationsEnabled) {
                    tween(
                        Motion.DURATION_SHORT_MS,
                        easing = Motion.Standard,
                    )
                } else {
                    snap()
                },
            label = "provider-chevron",
        )
    val activeState = stringResource(R.string.model_provider_active_state)
    val expandState =
        stringResource(
            if (isExpanded) R.string.model_provider_expanded_state else R.string.model_provider_collapsed_state,
        )
    val selectionState = if (active) "$activeState, $expandState" else expandState
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .testTag("model_provider_header_${provider.slug}")
                .clickable(role = Role.Button, onClick = onClick)
                .semantics {
                    selected = active
                    stateDescription = selectionState
                }.padding(horizontal = 14.dp, vertical = if (compact) 10.dp else 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ProviderMonogram(provider = provider, active = active)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = provider.name,
                style =
                    MaterialTheme.typography.titleMedium.copy(
                        fontSize = 15.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                    ),
                color = if (active) scheme.modelSheetActiveInk else scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            ProviderSubtitleRow(provider = provider, active = active, currentModelName = currentModelName)
        }
        ModelCountPill(count = modelCount)
        Icon(
            imageVector = Icons.Filled.KeyboardArrowDown,
            contentDescription = null,
            tint = if (active) scheme.primary else scheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp).rotate(rotation),
        )
    }
}

/** Fork (homie): subtitle line — active chip + current model, usage chip or the auth kind. */
@Composable
private fun ProviderSubtitleRow(
    provider: ModelProvider,
    active: Boolean,
    currentModelName: String?,
) {
    val scheme = MaterialTheme.colorScheme
    val kindLabel = providerKindLabel(provider)
    if (!active && provider.usageStatus() == null && kindLabel == null) return
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (active) {
            AccentPill(text = stringResource(R.string.model_provider_active))
            if (!currentModelName.isNullOrBlank()) {
                Text(
                    text = currentModelName,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        } else {
            ProviderUsageChip(provider)
            if (kindLabel != null) {
                Text(
                    text = kindLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** Fork (homie): auth kind of a provider ("Subscription" / "API key"), null when the catalog says nothing. */
@Composable
private fun providerKindLabel(provider: ModelProvider): String? {
    val auth =
        provider.auth_type
            ?.trim()
            ?.lowercase()
            .orEmpty()
    return when {
        auth in setOf("oauth", "subscription", "login") -> stringResource(R.string.model_provider_subscription)
        auth in setOf("api_key", "apikey", "key", "api-key") -> stringResource(R.string.model_provider_api_key)
        else -> null
    }
}

/** Fork (homie): 38dp monogram tile of a provider card (`#2E313B`; accent tint when active). */
@Composable
private fun ProviderMonogram(
    provider: ModelProvider,
    active: Boolean,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(12.dp)
    val initial =
        provider.name
            .trim()
            .firstOrNull()
            ?.uppercaseChar()
            ?.toString() ?: "?"
    Box(
        modifier =
            modifier
                .size(38.dp)
                .clip(shape)
                .background(if (active) scheme.primaryContainer else scheme.surfaceContainerHighest)
                .border(1.dp, if (active) scheme.primary.copy(alpha = 0.55f) else scheme.outlineVariant, shape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = initial,
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
            color = if (active) scheme.primary else scheme.onSurface,
        )
    }
}

/** Fork (homie): model count as a number-only pill ("64"), with the full count as content description. */
@Composable
private fun ModelCountPill(count: Int) {
    val scheme = MaterialTheme.colorScheme
    val pill = RoundedCornerShape(999.dp)
    val description = pluralStringResource(R.plurals.model_provider_count, count, count)
    Text(
        text = count.toString(),
        modifier =
            Modifier
                .testTag("model_provider_count")
                .clip(pill)
                .background(scheme.modelSheetInset)
                .border(1.dp, scheme.outlineVariant, pill)
                .semantics { contentDescription = description }
                .padding(horizontal = 10.dp, vertical = 3.dp),
        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
        color = scheme.onSurfaceVariant,
        maxLines = 1,
        softWrap = false,
    )
}

/** Fork (homie): accent pill used for "● Active" and the current-model marker. */
@Composable
internal fun AccentPill(
    text: String,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val pill = RoundedCornerShape(999.dp)
    Surface(
        modifier = modifier,
        shape = pill,
        color = scheme.primaryContainer,
        contentColor = scheme.modelSheetActiveInk,
        border = BorderStroke(1.dp, scheme.primary.copy(alpha = 0.55f)),
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            softWrap = false,
        )
    }
}

/** Fork (homie): neutral capability chip on a model row. */
@Composable
internal fun NeutralChip(
    text: String,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val pill = RoundedCornerShape(999.dp)
    Text(
        text = text,
        modifier =
            modifier
                .clip(pill)
                .background(scheme.modelSheetInset)
                .border(1.dp, scheme.outlineVariant, pill)
                .padding(horizontal = 7.dp, vertical = 2.dp),
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
        color = scheme.onSurfaceVariant,
        maxLines = 1,
        softWrap = false,
    )
}

/** Fork (homie): 1dp inset line along the card's top edge (mockup: inset 0 1px 0 rgba(255,255,255,.05)). */
@Composable
internal fun Modifier.sheetTopHighlight(): Modifier {
    val highlight = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f)
    return this.drawBehind {
        drawRect(color = highlight, topLeft = Offset.Zero, size = Size(size.width, 1.dp.toPx()))
    }
}
