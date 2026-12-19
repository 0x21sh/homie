package com.m57.hermescontrol.ui.bots

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.local.AgentBubbleStyle
import com.m57.hermescontrol.data.local.AgentDisplayName
import com.m57.hermescontrol.ui.settings.components.SettingsSegmentedSwitchItem

// Fork (homie): bubble chat switch on the bot settings overview.

@Composable
internal fun BotChatStyleCard(
    connectionProfileId: String?,
    profileName: String?,
    modifier: Modifier = Modifier,
) {
    val enabled by AgentBubbleStyle.enabled.collectAsStateWithLifecycle()
    val key = AgentDisplayName.key(connectionProfileId, profileName)
    SettingsSegmentedSwitchItem(
        title = stringResource(R.string.homie_bot_bubble_chat),
        subtitle = stringResource(R.string.homie_bot_bubble_chat_desc),
        checked = key in enabled,
        onCheckedChange = { AgentBubbleStyle.set(connectionProfileId, profileName, it) },
        index = 0,
        count = 1,
        modifier = modifier.testTag("bot_bubble_chat"),
    )
}
