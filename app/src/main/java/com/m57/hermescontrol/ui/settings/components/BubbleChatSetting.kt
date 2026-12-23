package com.m57.hermescontrol.ui.settings.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.local.AgentBubbleStyle

// Fork (homie): global bubble chat switch in the appearance settings (applies to every bot).

@Composable
internal fun BubbleChatSetting(
    index: Int,
    count: Int,
    modifier: Modifier = Modifier,
) {
    val enabled by AgentBubbleStyle.current.collectAsStateWithLifecycle()
    SettingsSegmentedSwitchItem(
        title = stringResource(R.string.homie_bot_bubble_chat),
        subtitle = stringResource(R.string.homie_bot_bubble_chat_desc),
        checked = enabled,
        onCheckedChange = { AgentBubbleStyle.set(it) },
        index = index,
        count = count,
        modifier = modifier.testTag("bot_bubble_chat"),
    )
}
