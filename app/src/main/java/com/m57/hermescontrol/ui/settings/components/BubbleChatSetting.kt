package com.m57.hermescontrol.ui.settings.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.local.AgentBubbleStyle
import com.m57.hermescontrol.data.local.AgentDisplayName

// Fork (homie): bubble chat switch in the appearance settings.

@Composable
internal fun BubbleChatSetting(
    connectionProfileId: String?,
    profileName: String?,
    index: Int,
    count: Int,
    modifier: Modifier = Modifier,
) {
    val enabled by AgentBubbleStyle.enabled.collectAsStateWithLifecycle()
    val key = AgentDisplayName.key(connectionProfileId, profileName)
    SettingsSegmentedSwitchItem(
        title = stringResource(R.string.homie_bot_bubble_chat),
        subtitle = stringResource(R.string.homie_bot_bubble_chat_desc),
        checked = key in enabled,
        onCheckedChange = { AgentBubbleStyle.set(connectionProfileId, profileName, it) },
        index = index,
        count = count,
        modifier = modifier.testTag("bot_bubble_chat"),
    )
}
