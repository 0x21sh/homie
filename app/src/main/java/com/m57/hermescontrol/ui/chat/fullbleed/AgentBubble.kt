package com.m57.hermescontrol.ui.chat.fullbleed

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.m57.hermescontrol.data.local.AgentBubbleStyle

// Fork (homie): optional bubble around agent replies, switched per bot in the bot settings.

internal val AgentMessageBubbleShape =
    RoundedCornerShape(topStart = 6.dp, topEnd = 22.dp, bottomEnd = 22.dp, bottomStart = 22.dp)

/** Wraps the reply body in a bubble when bubble chat is on for the active bot, else passes through. */
@Composable
internal fun AgentBubbleContainer(content: @Composable ColumnScope.() -> Unit) {
    val bubbles by AgentBubbleStyle.current.collectAsStateWithLifecycle()
    AgentBubbleContainer(enabled = bubbles, content = content)
}

@Composable
internal fun AgentBubbleContainer(
    enabled: Boolean,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (!enabled) {
        Column(content = content)
        return
    }
    Surface(
        shape = AgentMessageBubbleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.padding(end = 32.dp).testTag("agent_bubble"),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            content = content,
        )
    }
}
