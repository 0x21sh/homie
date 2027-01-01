package com.m57.hermescontrol.ui.chat.fullbleed

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.m57.hermescontrol.data.local.AgentBubbleStyle
import com.m57.hermescontrol.theme.AppDesign
import com.m57.hermescontrol.theme.LocalAppDesign
import com.m57.hermescontrol.theme.LocalDefaultSurfaceText
import com.m57.hermescontrol.theme.LocalHaloPalette
import com.m57.hermescontrol.theme.botBubble
import com.m57.hermescontrol.ui.chat.orbit.OrbitAgentBubbleShape
import com.m57.hermescontrol.ui.common.TonalDefaults

// Fork (homie): optional bubble around agent replies, controlled by the device-wide bubble chat setting.

internal val AgentMessageBubbleShape =
    RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomEnd = 18.dp, bottomStart = 6.dp)

/** Wraps the reply body in a bubble when bubble chat is on for the active bot, else passes through. */
@Composable
internal fun AgentBubbleContainer(content: @Composable ColumnScope.(Color) -> Unit) {
    val bubbles by AgentBubbleStyle.current.collectAsStateWithLifecycle()
    AgentBubbleContainer(enabled = bubbles, content = content)
}

@Composable
internal fun AgentBubbleContainer(
    enabled: Boolean,
    content: @Composable ColumnScope.(Color) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    if (!enabled) {
        Column { content(scheme.onSurface) }
        return
    }
    val orbit = LocalAppDesign.current == AppDesign.ORBIT
    val defaultText = LocalDefaultSurfaceText.current.takeOrElse { scheme.onSurface }
    val colors = LocalHaloPalette.current.botBubble(scheme.surfaceContainer, defaultText)
    Surface(
        shape = if (orbit) OrbitAgentBubbleShape else AgentMessageBubbleShape,
        color = colors.background,
        contentColor = colors.text,
        border =
            if (orbit) {
                null
            } else {
                BorderStroke(TonalDefaults.Hairline, MaterialTheme.colorScheme.outlineVariant)
            },
        modifier = Modifier.padding(end = 32.dp).testTag("agent_bubble"),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        ) { content(colors.text) }
    }
}
