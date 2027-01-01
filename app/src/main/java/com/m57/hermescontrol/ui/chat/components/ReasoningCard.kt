package com.m57.hermescontrol.ui.chat.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.InfiniteRepeatableSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import com.m57.hermescontrol.R
import com.m57.hermescontrol.theme.LocalHermesStatusColors
import com.m57.hermescontrol.theme.rememberAnimationsEnabled
import com.m57.hermescontrol.ui.chat.MarkdownText
import com.m57.hermescontrol.ui.chat.buildHighlightedString
import com.m57.hermescontrol.ui.common.TonalDefaults
import com.m57.hermescontrol.util.BidiUtils
import com.m57.hermescontrol.ui.common.ExpressiveTextButton as TextButton

private val PARAGRAPH_BREAK_RE = Regex("""\n\s*\n""")

/**
 * Counts logical reasoning steps instead of raw line wraps.
 * Multi-paragraph traces count non-blank paragraphs; single-paragraph
 * newline-delimited traces count non-blank lines.
 */
internal fun countReasoningSteps(reasoningText: String): Int {
    val trimmed = reasoningText.trim()
    if (trimmed.isEmpty()) return 1
    val paragraphs = trimmed.split(PARAGRAPH_BREAK_RE).count { it.isNotBlank() }
    if (paragraphs > 1) return paragraphs
    return trimmed.lineSequence().count { it.isNotBlank() }.coerceAtLeast(1)
}

internal data class ReasoningStep(
    val id: String,
    val text: String,
    val isStreaming: Boolean,
    val searchQuery: String,
    val isCurrentMatch: Boolean,
    val searchOffset: Int,
)

/**
 * Collapsible card showing the assistant's reasoning trace
 * (reasoning-model thinking steps) before the final answer.
 *
 * Styled like a [com.m57.hermescontrol.ui.chat.ToolBubble] chip (same inset,
 * shape, container, and 14dp icon) so thinking aligns with the tool rows.
 *
 * Collapsed: content-width chip ("Thinking…" with a pulsing dot while
 *            streaming; "Reasoning · {N} steps" once settled) with chevron.
 * Expanded: completed reasoning is Markdown; streaming text stays raw,
 *           capped at ~40% of the
 *           screen height with internal scroll; "Show full" lifts the cap.
 * Long-press anywhere: copies the reasoning trace to the clipboard.
 * Streaming: pulsing indicator while [isStreaming] (inline in the header when
 *            collapsed, at the bottom of the trace when expanded).
 */
@Composable
fun ReasoningCard(
    reasoningText: String,
    isStreaming: Boolean = false,
    modifier: Modifier = Modifier,
    searchQuery: String = "",
    isCurrentMatch: Boolean = false,
    searchOffset: Int = 0,
) = ReasoningCard(
    steps = listOf(ReasoningStep("", reasoningText, isStreaming, searchQuery, isCurrentMatch, searchOffset)),
    modifier = modifier,
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ReasoningCard(
    steps: List<ReasoningStep>,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val isStreaming = steps.any { it.isStreaming }
    val currentMatch = steps.firstOrNull { it.isCurrentMatch && it.searchQuery.isNotBlank() }
    var expanded by remember { mutableStateOf(false) }
    LaunchedEffect(currentMatch?.id, currentMatch?.searchQuery, currentMatch?.searchOffset) {
        if (currentMatch != null) expanded = true
    }
    var fullHeight by remember { mutableStateOf(false) }
    // Copy feedback: briefly show "Copied" then revert
    var copied by rememberCopyFeedback()
    val scrollState = rememberScrollState()
    var matchPosition by remember(currentMatch?.id, currentMatch?.searchOffset) { mutableStateOf<Int?>(null) }
    LaunchedEffect(expanded, fullHeight, matchPosition, scrollState.maxValue) {
        val position = matchPosition
        if (expanded && !fullHeight && position != null) {
            scrollState.scrollTo(position.coerceIn(0, scrollState.maxValue))
        }
    }
    val stepCount =
        if (steps.size == 1) {
            val text = steps.single().text
            remember(text) { countReasoningSteps(text) }
        } else {
            steps.size
        }
    val capHeight = with(LocalConfiguration.current) { (screenHeightDp * 0.4f).dp }

    val shape = TonalDefaults.CardShape
    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 1.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Card(
            modifier =
                Modifier
                    .then(if (expanded) Modifier.fillMaxWidth() else Modifier)
                    .then(if (!isStreaming) Modifier.animateContentSize() else Modifier)
                    .clip(shape)
                    .combinedClickable(
                        onClick = { expanded = !expanded },
                        onLongClick = {
                            val clipboard =
                                context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    ?: return@combinedClickable
                            clipboard.setPrimaryClip(
                                ClipData.newPlainText(null, steps.joinToString("\n\n") { it.text }),
                            )
                            copied = true
                        },
                    ).testTag("reasoning_card"),
            colors =
                CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
            shape = shape,
            border = BorderStroke(TonalDefaults.Hairline, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Psychology,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text =
                            if (isStreaming) {
                                stringResource(R.string.chat_agent_status_thinking)
                            } else {
                                stringResource(R.string.message_reasoning_steps, stepCount)
                            },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = if (expanded) Modifier.weight(1f) else Modifier,
                    )
                    if (isStreaming && !expanded) {
                        Spacer(Modifier.width(6.dp))
                        ReasoningPulsingDot()
                    }
                    if (copied) {
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.reasoning_copied),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = if (expanded) "Collapse reasoning" else "Expand reasoning",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
                AnimatedVisibility(visible = expanded) {
                    Column {
                        val contentModifier =
                            Modifier
                                .padding(top = 4.dp)
                                .then(
                                    if (!fullHeight) {
                                        // Capped at ~40% of the screen with internal scroll.
                                        Modifier.heightIn(max = capHeight).verticalScroll(scrollState)
                                    } else {
                                        // "Show full": render the whole trace at natural height.
                                        // A scrollable must NEVER be measured with an infinite
                                        // max height — inside a LazyColumn item (unbounded main
                                        // axis) that combination throws IllegalStateException.
                                        Modifier
                                    },
                                )
                        Column(
                            modifier = contentModifier,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            steps.forEach { step ->
                                key(step.id) {
                                    val stepModifier =
                                        if (step === currentMatch) {
                                            Modifier.onPlaced { coordinates ->
                                                val fraction =
                                                    step.searchOffset.toFloat() / step.text.length.coerceAtLeast(1)
                                                matchPosition =
                                                    (
                                                        coordinates.positionInParent().y +
                                                            coordinates.size.height * fraction
                                                    ).toInt()
                                            }
                                        } else {
                                            Modifier
                                        }
                                    ReasoningStepText(step, stepModifier)
                                }
                            }
                        }
                        if (isStreaming) {
                            ReasoningPulsingDot(modifier = Modifier.padding(top = 6.dp))
                        }
                        if (fullHeight) {
                            TextButton(onClick = { fullHeight = false }) {
                                Text(stringResource(R.string.reasoning_show_less))
                            }
                        } else if (scrollState.maxValue > 0) {
                            TextButton(onClick = { fullHeight = true }) {
                                Text(stringResource(R.string.reasoning_show_full))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReasoningStepText(
    step: ReasoningStep,
    modifier: Modifier,
) {
    if (step.isStreaming) {
        val direction =
            remember(step.text) {
                if (BidiUtils.isRtlText(step.text)) TextDirection.Rtl else TextDirection.ContentOrLtr
            }
        Text(
            text =
                buildHighlightedString(
                    step.text,
                    step.searchQuery,
                    step.isCurrentMatch,
                    LocalHermesStatusColors.current,
                ),
            style = MaterialTheme.typography.bodySmall.copy(textDirection = direction),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = modifier,
        )
    } else {
        MarkdownText(
            text = step.text,
            textColor = MaterialTheme.colorScheme.onSurfaceVariant,
            searchQuery = step.searchQuery,
            isCurrentMatch = step.isCurrentMatch,
            modifier = modifier,
        )
    }
}

/**
 * Small pulsing dot shown at the bottom of [ReasoningCard] while streaming.
 */
@Composable
private fun ReasoningPulsingDot(modifier: Modifier = Modifier) {
    val animate = rememberAnimationsEnabled()
    val infiniteTransition = rememberInfiniteTransition(label = "reasoning_pulse")
    val pulseSpec: InfiniteRepeatableSpec<Float> =
        remember {
            infiniteRepeatable(
                animation = tween(600, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            )
        }
    val alpha by infiniteTransition.animateFloat(
        initialValue = 0.3f,
        targetValue = 1f,
        animationSpec = pulseSpec,
        label = "reasoning_dot_alpha",
    )
    Box(
        modifier =
            modifier
                .size(8.dp)
                .clip(CircleShape)
                .graphicsLayer { this.alpha = if (animate) alpha else 1f }
                .testTag("reasoning_pulsing_dot"),
    ) {
        Surface(
            modifier = Modifier.size(8.dp),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primary,
        ) {}
    }
}
