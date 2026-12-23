package com.m57.hermescontrol.ui.chat.fullbleed

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.m57.hermescontrol.R
import com.m57.hermescontrol.theme.rememberAnimationsEnabled
import com.m57.hermescontrol.ui.chat.ChatMessage
import com.m57.hermescontrol.ui.chat.MessageRole
import com.m57.hermescontrol.ui.chat.StreamingState
import com.m57.hermescontrol.ui.chat.components.TypingIndicator
import com.m57.hermescontrol.ui.chat.isToolRunning
import com.m57.hermescontrol.ui.chat.isUserTurnBoundary
import kotlin.math.abs

/** Live status for an agent turn before visible assistant prose is available. */
internal sealed interface AgentStatus {
    data object Typing : AgentStatus

    data object Thinking : AgentStatus

    data class Tool(
        val name: String?,
    ) : AgentStatus
}

/**
 * Derives the one status that should occupy the agent turn's live tail.
 *
 * Keeps strictly one live signal on screen at a time without duplicating an
 * already-visible running tool row, an already-streaming reasoning card, or
 * visible streaming prose:
 * - A running *hidden* tool (no visible ToolRow) surfaces [AgentStatus.Tool].
 * - A running *visible* tool row already renders its own live indicator -> null.
 * - Visible streaming prose already shows live output -> null.
 * - Streaming reasoning with a visible [ReasoningCard] already pulses on the
 *   card itself -> null.
 * - Thinking/reasoning before any card text arrives -> [AgentStatus.Thinking].
 * - Any remaining live gap (post-send or between tool completion and next token)
 *   -> [AgentStatus.Typing].
 */
internal fun deriveAgentStatus(
    isAgentTyping: Boolean,
    streamingState: StreamingState,
    messages: List<ChatMessage>,
): AgentStatus? {
    if (!isAgentTyping) return null

    val currentTurnStart = messages.indexOfLast { it.isUserTurnBoundary() }
    val currentTurnMessages =
        if (currentTurnStart >= 0) {
            messages.drop(currentTurnStart + 1)
        } else {
            emptyList()
        }
    val activeTool =
        currentTurnMessages
            .asReversed()
            .firstOrNull {
                it.role == MessageRole.TOOL &&
                    it.isToolRunning
            }
    val hasVisibleStreamingContent = streamingState.streamingMessage?.content?.isNotBlank() == true
    val hasVisibleReasoningCard = streamingState.streamingMessage?.reasoningText?.isNotBlank() == true

    return when {
        activeTool != null -> if (activeTool.isHiddenTool()) AgentStatus.Tool(activeTool.toolName) else null
        hasVisibleStreamingContent -> null
        (streamingState.isThinking || streamingState.isReasoning) && hasVisibleReasoningCard -> null
        streamingState.isThinking || streamingState.isReasoning -> AgentStatus.Thinking
        isAgentTyping -> AgentStatus.Typing
        else -> null
    }
}

/** Streaming prose is already a visible sign of activity. */
internal fun compactAgentStatus(
    isWorking: Boolean,
    streamingMessage: ChatMessage?,
): AgentStatus? = AgentStatus.Typing.takeIf { isWorking && streamingMessage?.hasVisibleAgentContent() != true }

/** Maps existing canonical tool names to compact, user-facing activity text. */
internal fun toolStatusLabelRes(toolName: String?): Int =
    when (toolName?.lowercase()) {
        "web_search",
        "search_files",
        "session_search",
        "tool_search",
        "x_search",
        -> R.string.chat_agent_status_searching

        "read_file",
        -> R.string.chat_agent_status_reading

        "web_extract",
        "browser_navigate",
        "browser_click",
        "browser_type",
        "browser_scroll",
        "browser_back",
        "browser_press",
        "browser_snapshot",
        "browser_get_images",
        "browser_console",
        "browser_cdp",
        "browser_dialog",
        "browser_vision",
        -> R.string.chat_agent_status_browsing

        "terminal",
        "execute_code",
        "process",
        "process_manage",
        -> R.string.chat_agent_status_running_command

        else -> R.string.chat_agent_status_using_tool
    }

@Composable
internal fun AgentStatusIndicator(
    status: AgentStatus,
    modifier: Modifier = Modifier,
) {
    when (status) {
        AgentStatus.Typing -> {
            TypingIndicator(modifier = modifier)
        }

        AgentStatus.Thinking -> {
            StatusText(
                text = stringResource(R.string.chat_agent_status_working),
                modifier = modifier.testTag("agent_status_thinking"),
            )
        }

        is AgentStatus.Tool -> {
            val labelRes = toolStatusLabelRes(status.name)
            StatusText(
                text = stringResource(labelRes),
                modifier = modifier.testTag("agent_status_tool"),
            )
        }
    }
}

/**
 * GrokBot-style quiet work line: three pulsing dots followed by the status text. The pulse phase
 * is read only inside the draw lambda, so the line redraws without recomposing.
 */
@Composable
private fun StatusText(
    text: String,
    modifier: Modifier = Modifier,
) {
    val tint = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        WorkingDots(color = tint)
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = tint,
        )
    }
}

@Composable
private fun WorkingDots(color: Color) {
    val animate = rememberAnimationsEnabled()
    val phase: State<Float> =
        if (animate) {
            rememberInfiniteTransition(label = "working_dots").animateFloat(
                initialValue = 0f,
                targetValue = 3f,
                animationSpec = infiniteRepeatable(tween(1200, easing = LinearEasing), RepeatMode.Restart),
                label = "working_dots_phase",
            )
        } else {
            remember { mutableStateOf(-1f) }
        }
    Canvas(modifier = Modifier.size(width = 22.dp, height = 8.dp)) {
        val r = size.height / 2f
        val step = (size.width - 2 * r) / 2f
        val p = phase.value
        for (i in 0 until 3) {
            val alpha =
                if (p < 0f) {
                    0.7f
                } else {
                    val d = abs(p - i - 0.5f).coerceAtMost(1.5f)
                    1f - 0.6f * (d / 1.5f)
                }
            drawCircle(color = color.copy(alpha = alpha), radius = r * 0.8f, center = Offset(r + i * step, r))
        }
    }
}
