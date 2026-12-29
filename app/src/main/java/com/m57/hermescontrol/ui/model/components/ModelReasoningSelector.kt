package com.m57.hermescontrol.ui.model.components

import androidx.annotation.StringRes
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.m57.hermescontrol.R
import com.m57.hermescontrol.ui.common.HapticFilterChip as FilterChip

/**
 * Fork (homie): label for a reasoning effort reported by the server. Known levels use the
 * existing translations; anything else is shown exactly as the server named it.
 */
@StringRes
internal fun reasoningEffortLabelRes(effort: String): Int? =
    when (effort) {
        "none" -> R.string.chat_reasoning_none_label
        "minimal" -> R.string.kanban_effort_minimal
        "low" -> R.string.kanban_effort_low
        "medium" -> R.string.kanban_effort_medium
        "high" -> R.string.kanban_effort_high
        "xhigh" -> R.string.kanban_effort_xhigh
        "max" -> R.string.kanban_effort_max
        "ultra" -> R.string.kanban_effort_ultra
        else -> null
    }

@Composable
internal fun reasoningEffortLabel(effort: String): String =
    reasoningEffortLabelRes(effort)?.let { stringResource(it) } ?: effort

/**
 * Fork (homie): inline reasoning picker inside [ModelPickerDialog]. The levels are the ones the
 * server reported for the model, in the server's order; the selection stays visible across a
 * provider switch and a dropped level is named under the chips.
 */
@Composable
internal fun ReasoningEffortSelector(
    choices: List<String>,
    selected: String?,
    fellBackFrom: String?,
    modifier: Modifier = Modifier,
    onSelect: (String) -> Unit,
) {
    Column(
        modifier = modifier.fillMaxWidth().testTag("model_reasoning_selector"),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = stringResource(R.string.kanban_reasoning_effort),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (choices.isEmpty()) {
            Text(
                text = stringResource(R.string.model_reasoning_unavailable),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                choices.forEach { effort ->
                    FilterChip(
                        selected = effort == selected,
                        onClick = { onSelect(effort) },
                        label = { Text(reasoningEffortLabel(effort)) },
                        modifier = Modifier.testTag("model_reasoning_$effort"),
                    )
                }
            }
        }
        if (fellBackFrom != null && selected != null) {
            Text(
                text =
                    stringResource(
                        R.string.model_reasoning_fallback_note,
                        reasoningEffortLabel(fellBackFrom),
                        reasoningEffortLabel(selected),
                    ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("model_reasoning_fallback_note"),
            )
        }
    }
}
