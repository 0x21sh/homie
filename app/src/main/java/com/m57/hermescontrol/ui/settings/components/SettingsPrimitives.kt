package com.m57.hermescontrol.ui.settings.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.m57.hermescontrol.ui.common.TonalCard
import com.m57.hermescontrol.ui.common.TonalDefaults
import com.m57.hermescontrol.ui.common.TonalDivider
import com.m57.hermescontrol.ui.common.TonalSectionLabel
import com.m57.hermescontrol.ui.viewmode.LocalAdvancedEntries
import com.m57.hermescontrol.ui.viewmode.advancedEntryOutline
import com.m57.hermescontrol.ui.viewmode.advancedEntryStroke
import com.m57.hermescontrol.ui.common.ExpressiveSwitch as Switch

/** True inside a [SettingsGroup]: rows draw flat with hairlines instead of their own card. */
internal val LocalInTonalGroup = compositionLocalOf { false }

/** Section header label placed above a grouped M3 Expressive settings block. */
@Composable
internal fun SettingsGroupHeader(
    title: String,
    modifier: Modifier = Modifier,
) {
    // Fork (homie): design variant C section label (12sp Medium, primary).
    TonalSectionLabel(text = title, modifier = modifier)
}

/**
 * M3 Expressive segmented card matching [ListItemDefaults.segmentedShapes] and
 * [ListItemDefaults.segmentedColors], used for custom controls (sliders, dropdowns,
 * previews, pickers) so subpages share the exact surface and radius language of list items.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SettingsSegmentedCard(
    index: Int,
    count: Int,
    modifier: Modifier = Modifier,
    containerColor: Color? = null,
    contentColor: Color? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val inGroup = LocalInTonalGroup.current
    val shape = if (inGroup) RectangleShape else TonalDefaults.CardShape
    val color = containerColor ?: if (inGroup) Color.Transparent else MaterialTheme.colorScheme.surfaceContainer
    val marked = LocalAdvancedEntries.current
    val border =
        when {
            inGroup -> null
            marked -> advancedEntryStroke()
            else -> BorderStroke(TonalDefaults.Hairline, MaterialTheme.colorScheme.outlineVariant)
        }
    val body: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth()) {
            if (inGroup && index > 0) TonalDivider()
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .advancedEntryOutline(marked && inGroup)
                        .padding(contentPadding),
                content = content,
            )
        }
    }
    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier.fillMaxWidth(),
            shape = shape,
            color = color,
            contentColor = contentColor ?: MaterialTheme.colorScheme.onSurface,
            border = border,
            content = body,
        )
    } else {
        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = shape,
            color = color,
            contentColor = contentColor ?: MaterialTheme.colorScheme.onSurface,
            border = border,
            content = body,
        )
    }
}

/**
 * Fork (homie): shared scroll container of every settings page, so the hub and all
 * sub-pages use identical insets and the same 16dp rhythm between groups.
 */
@Composable
internal fun SettingsPageColumn(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        content = content,
    )
}

/** Fork (homie): rows of one settings block inside a single tonal card (design variant C). */
@Composable
internal fun SettingsTonalBlock(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    TonalCard(modifier = modifier) {
        CompositionLocalProvider(LocalInTonalGroup provides true) {
            content()
        }
    }
}

/** Fork (homie): group header plus its segmented rows, spaced like the hub groups. */
@Composable
internal fun SettingsGroup(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        SettingsGroupHeader(title = title)
        // Fork (homie): design variant C — the whole group is one tonal card, rows share hairlines.
        TonalCard {
            CompositionLocalProvider(LocalInTonalGroup provides true) {
                content()
            }
        }
    }
}

/**
 * Full-row toggleable M3 Expressive segmented [ListItem] with a trailing [Switch].
 * Guarantees a >= 48dp accessible touch target and exposes [Role.Switch].
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SettingsSegmentedSwitchItem(
    title: String,
    subtitle: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    index: Int,
    count: Int,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    switchContentDescription: String? = null,
) {
    val inGroup = LocalInTonalGroup.current
    if (inGroup && index > 0) TonalDivider()
    ListItem(
        checked = checked,
        onCheckedChange = onCheckedChange,
        enabled = enabled,
        modifier =
            modifier
                .fillMaxWidth()
                .advancedEntryOutline(LocalAdvancedEntries.current)
                .semantics {
                    role = Role.Switch
                    if (switchContentDescription != null) {
                        contentDescription = switchContentDescription
                    }
                },
        shapes =
            if (inGroup) {
                ListItemDefaults.shapes(shape = RectangleShape)
            } else {
                ListItemDefaults.segmentedShapes(index = index, count = count)
            },
        colors =
            if (inGroup) {
                ListItemDefaults.segmentedColors(containerColor = Color.Transparent).withStaticSelection()
            } else {
                ListItemDefaults
                    .segmentedColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                    .withStaticSelection()
            },
        // Fork (homie): M3 top-aligns three-line rows, which leaves uneven space above and below.
        verticalAlignment = Alignment.CenterVertically,
        content = {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
            )
        },
        supportingContent =
            subtitle?.let { desc ->
                {
                    Text(
                        text = desc,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
        trailingContent = {
            Switch(
                checked = checked,
                onCheckedChange = null,
                enabled = enabled,
            )
        },
    )
}

/**
 * Fork (homie): a checked switch row must not tint the whole row. The switch itself shows
 * the state; selected and disabled containers mirror the default so the background stays static.
 */
internal fun ListItemColors.withStaticSelection(): ListItemColors =
    copy(
        selectedContainerColor = containerColor,
        disabledContainerColor = containerColor,
        selectedContentColor = contentColor,
        selectedLeadingContentColor = leadingContentColor,
        selectedTrailingContentColor = trailingContentColor,
        selectedOverlineContentColor = overlineContentColor,
        selectedSupportingContentColor = supportingContentColor,
    )
