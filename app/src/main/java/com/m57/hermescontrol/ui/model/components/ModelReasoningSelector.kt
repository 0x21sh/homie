package com.m57.hermescontrol.ui.model.components

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.model.ModelCapabilities
import com.m57.hermescontrol.data.model.reasoningSupport
import com.m57.hermescontrol.theme.modelAccentDeep
import com.m57.hermescontrol.theme.modelSheetField
import com.m57.hermescontrol.theme.modelSheetInset
import com.m57.hermescontrol.theme.modelSheetStop
import com.m57.hermescontrol.theme.onSurfaceSubtle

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

/** Fork (homie): short label under a dial stop; the off level reads "Off" instead of "No reasoning". */
@Composable
private fun reasoningDialLabel(effort: String): String =
    if (effort == "none") stringResource(R.string.model_reasoning_off_label) else reasoningEffortLabel(effort)

/** Bold lead and explanation of the selected level, e.g. "Fastest. No thinking tokens …". */
@StringRes
private fun reasoningDescTitleRes(effort: String): Int =
    when (effort.lowercase()) {
        "none" -> R.string.model_reasoning_desc_none_title
        "minimal" -> R.string.model_reasoning_desc_minimal_title
        "low" -> R.string.model_reasoning_desc_low_title
        "medium" -> R.string.model_reasoning_desc_medium_title
        else -> R.string.model_reasoning_desc_high_title
    }

@StringRes
private fun reasoningDescBodyRes(effort: String): Int =
    when (effort.lowercase()) {
        "none" -> R.string.model_reasoning_desc_none
        "minimal" -> R.string.model_reasoning_desc_minimal
        "low" -> R.string.model_reasoning_desc_low
        "medium" -> R.string.model_reasoning_desc_medium
        else -> R.string.model_reasoning_desc_high
    }

/**
 * Fork (homie): the reasoning card on top of [ModelPickerDialog]. The levels are the ones the
 * server reported for the model, in the server's order; the card renders them as a stage dial
 * with a value pill, a description line and the fallback ("clamped") note.
 *
 * When there is nothing to choose (model cannot reason, ladder is empty, or only one stage is
 * offered) the card stays as an info block: no dial, no value pill, the explanation names why.
 */
@Composable
internal fun ReasoningEffortSelector(
    choices: List<String>,
    selected: String?,
    fellBackFrom: String?,
    capabilities: ModelCapabilities?,
    modifier: Modifier = Modifier,
    onSelect: (String) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val supported = capabilities?.reasoningSupport != false
    val alwaysOn = capabilities?.can_disable_reasoning == false
    val showDial = supported && choices.size > 1
    val shape = RoundedCornerShape(20.dp)

    Surface(
        modifier = modifier.fillMaxWidth().testTag("model_reasoning_selector"),
        shape = shape,
        color = scheme.surfaceContainerHigh,
        contentColor = scheme.onSurface,
        border = BorderStroke(1.dp, scheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                Box(
                    modifier =
                        Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(scheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Psychology,
                        contentDescription = null,
                        tint = scheme.primary,
                        modifier = Modifier.size(19.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.kanban_reasoning_effort),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium,
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = stringResource(R.string.model_reasoning_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (showDial && selected != null) {
                    ReasoningValuePill(text = reasoningEffortLabel(selected))
                }
            }

            if (showDial) {
                ReasoningDial(
                    choices = choices,
                    selected = selected,
                    onSelect = onSelect,
                )
            }

            ReasoningExplanation(
                choices = choices,
                selected = selected,
                fellBackFrom = fellBackFrom,
                supported = supported,
                alwaysOn = alwaysOn,
            )
        }
    }
}

/** Fork (homie): current level as an accent pill that never wraps. */
@Composable
private fun ReasoningValuePill(text: String) {
    val scheme = MaterialTheme.colorScheme
    val rounded = RoundedCornerShape(999.dp)
    Surface(
        modifier = Modifier.testTag("model_reasoning_value"),
        shape = rounded,
        color = scheme.primaryContainer,
        contentColor = scheme.primary,
        border = BorderStroke(1.dp, scheme.primary.copy(alpha = 0.35f)),
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
        )
    }
}

/**
 * Fork (homie): stage dial — rail with a gradient fill up to the selected stage, one stop per
 * level, labels below. Every stage is one 48dp+ touch target (dot and label share the click).
 */
@Composable
private fun ReasoningDial(
    choices: List<String>,
    selected: String?,
    onSelect: (String) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val selectedIndex = choices.indexOfFirst { it.equals(selected, ignoreCase = true) }.coerceAtLeast(0)
    val stopHeight = 48.dp
    val labels = choices.map { reasoningDialLabel(it) }
    // Five stages read at 11sp; longer server ladders shrink slightly so no label has to truncate.
    val labelSize =
        when {
            choices.size > 7 -> 9.sp
            choices.size > 5 -> 10.sp
            else -> 11.sp
        }

    Box(modifier = Modifier.fillMaxWidth()) {
        // Rail: inset to the centres of the first and last stop, 6dp tall, centred in the dot row.
        Canvas(modifier = Modifier.fillMaxWidth().height(stopHeight)) {
            val inset = size.width / choices.size / 2f
            val railHeight = 6.dp.toPx()
            val top = (size.height - railHeight) / 2f
            val railTopLeft = Offset(inset, top)
            val railSize = Size(size.width - 2f * inset, railHeight)
            val corner = CornerRadius(railHeight / 2f)
            drawRoundRect(
                color = scheme.modelSheetField,
                topLeft = railTopLeft,
                size = railSize,
                cornerRadius = corner,
            )
            drawRoundRect(
                color = scheme.outlineVariant,
                topLeft = railTopLeft,
                size = railSize,
                cornerRadius = corner,
                style =
                    androidx.compose.ui.graphics.drawscope
                        .Stroke(width = 1.dp.toPx()),
            )
            if (choices.size > 1) {
                val fillEnd = inset + (size.width - 2f * inset) * selectedIndex / (choices.size - 1)
                drawRoundRect(
                    brush =
                        Brush.horizontalGradient(
                            colors = listOf(scheme.modelAccentDeep, scheme.primary),
                            startX = inset,
                            endX = size.width - inset,
                        ),
                    topLeft = railTopLeft,
                    size = Size((fillEnd - inset).coerceAtLeast(railHeight), railHeight),
                    cornerRadius = corner,
                )
            }
        }
        Row(modifier = Modifier.fillMaxWidth()) {
            choices.forEachIndexed { index, effort ->
                val isSelected = index == selectedIndex
                val label = labels[index]
                Column(
                    modifier =
                        Modifier
                            .weight(1f)
                            .heightIn(min = stopHeight + 20.dp)
                            .clickable(role = Role.RadioButton) { onSelect(effort) }
                            .semantics {
                                this.selected = isSelected
                                stateDescription = label
                            }.testTag("model_reasoning_$effort"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier.height(stopHeight),
                        contentAlignment = Alignment.Center,
                    ) {
                        DialStop(selected = isSelected)
                    }
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = labelSize, letterSpacing = 0.2.sp),
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isSelected) scheme.onSurface else scheme.onSurfaceSubtle,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** Fork (homie): one dial stop — 14dp muted dot when idle, 20dp accent dot with a 4dp ring when selected. */
@Composable
private fun DialStop(selected: Boolean) {
    val scheme = MaterialTheme.colorScheme
    if (selected) {
        Box(
            modifier =
                Modifier
                    .size(28.dp)
                    .background(scheme.primary.copy(alpha = 0.16f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Box(modifier = Modifier.size(20.dp).background(scheme.primary, CircleShape))
        }
    } else {
        Box(
            modifier =
                Modifier
                    .size(14.dp)
                    .background(scheme.modelSheetStop, CircleShape)
                    .border(1.dp, scheme.outlineVariant, CircleShape),
        )
    }
}

/** Fork (homie): explanation row below the dial (or the info row when the dial is hidden). */
@Composable
private fun ReasoningExplanation(
    choices: List<String>,
    selected: String?,
    fellBackFrom: String?,
    supported: Boolean,
    alwaysOn: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(10.dp)
    val alwaysOnNote = stringResource(R.string.chat_reasoning_always_on)
    val showDial = supported && choices.size > 1

    val body: AnnotatedString
    var tag: String? = "model_reasoning_explanation"
    when {
        !supported || choices.isEmpty() -> {
            body =
                AnnotatedString(
                    if (!supported) {
                        stringResource(R.string.chat_reasoning_unsupported)
                    } else {
                        stringResource(R.string.model_reasoning_unavailable)
                    },
                )
        }

        !showDial && alwaysOn -> {
            body = AnnotatedString("$alwaysOnNote · ${reasoningEffortLabel(choices.first())}")
        }

        fellBackFrom != null && selected != null -> {
            body =
                AnnotatedString(
                    stringResource(
                        R.string.chat_reasoning_clamped_desc,
                        reasoningEffortLabel(fellBackFrom),
                        reasoningEffortLabel(selected),
                    ),
                )
            tag = "model_reasoning_fallback_note"
        }

        else -> {
            val effort = selected ?: choices.firstOrNull().orEmpty()
            val title = stringResource(reasoningDescTitleRes(effort))
            val detail = stringResource(reasoningDescBodyRes(effort))
            body =
                buildAnnotatedString {
                    withStyle(SpanStyle(color = scheme.onSurface, fontWeight = FontWeight.SemiBold)) {
                        append(title)
                    }
                    append(" ")
                    append(detail)
                    if (alwaysOn) {
                        append(" · ")
                        append(alwaysOnNote)
                    }
                }
        }
    }

    Surface(
        modifier = Modifier.fillMaxWidth().then(if (tag != null) Modifier.testTag(tag) else Modifier),
        shape = shape,
        color = scheme.modelSheetInset,
        contentColor = scheme.onSurfaceVariant,
        border = BorderStroke(1.dp, scheme.outlineVariant),
    ) {
        Text(
            text = body,
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
            color = scheme.onSurfaceVariant,
        )
    }
}
