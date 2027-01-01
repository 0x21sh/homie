package com.m57.hermescontrol.ui.chat.fullbleed

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.m57.hermescontrol.data.model.BotAvatarMeta
import com.m57.hermescontrol.data.model.BotIcon
import com.m57.hermescontrol.theme.ChatReadingTypography
import com.m57.hermescontrol.theme.LocalDefaultSurfaceText
import com.m57.hermescontrol.theme.LocalHaloPalette
import com.m57.hermescontrol.theme.botBubble
import com.m57.hermescontrol.ui.chat.BotMessage
import com.m57.hermescontrol.ui.chat.ChatMessage
import com.m57.hermescontrol.ui.chat.ImageViewerModel
import com.m57.hermescontrol.ui.chat.MarkdownText
import com.m57.hermescontrol.ui.chat.MessageRole
import com.m57.hermescontrol.ui.chat.components.LocalMessageMenuActions
import com.m57.hermescontrol.ui.chat.components.MessageTapMenu
import com.m57.hermescontrol.ui.common.BotAvatar

/** How a sending bot looks in this app. */
internal data class BotSenderLook(
    val avatar: BotAvatarMeta?,
    val icon: BotIcon?,
    val defaultLogo: Boolean,
)

/** Looks up a sender by handle; null for a bot this app does not know, which then shows its initials. */
internal val LocalBotSenderLook = compositionLocalOf<(String) -> BotSenderLook?> { { null } }

/** A message another bot sent into this chat: avatar, sender name and the full text. */
@Composable
internal fun BotMessageBubble(
    message: ChatMessage,
    bot: BotMessage,
    searchQuery: String,
    isCurrentMatch: Boolean,
    onImageClick: (ImageViewerModel) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val palette = LocalHaloPalette.current
    val defaultText = LocalDefaultSurfaceText.current.takeOrElse { scheme.onSurface }
    val colors = palette.botBubble(scheme.surfaceContainerHigh, defaultText)
    val senderColor =
        if (palette.botBackground != Color.Unspecified || palette.botText != Color.Unspecified) {
            colors.text
        } else {
            scheme.onSurfaceVariant
        }
    val look = LocalBotSenderLook.current(bot.handle)
    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).testTag("bot_message_${message.id}")) {
        BotAvatar(
            name = bot.senderName,
            avatar = look?.avatar,
            mobileIcon = look?.icon,
            defaultLogo = look?.defaultLogo == true,
            size = 32.dp,
            showPresence = false,
            animateImage = false,
            contentDescription = null,
            modifier = Modifier.testTag("bot_message_avatar"),
        )
        Spacer(modifier = Modifier.width(8.dp))
        // A quoted reply can only name the user or this chat's bot, so replying is not offered here.
        val menuActions = LocalMessageMenuActions.current.copy(onReply = null)
        CompositionLocalProvider(LocalMessageMenuActions provides menuActions) {
            MessageTapMenu(
                content = bot.body,
                message = message.copy(role = MessageRole.ASSISTANT, content = bot.body),
                modifier = Modifier.weight(1f, fill = false),
            ) {
                Surface(
                    shape = AgentMessageBubbleShape,
                    color = colors.background,
                    contentColor = colors.text,
                ) {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                        Text(
                            text = bot.senderName,
                            style = MaterialTheme.typography.labelLarge,
                            color = senderColor,
                            modifier = Modifier.padding(bottom = 4.dp),
                        )
                        ChatReadingTypography {
                            MarkdownText(
                                text = bot.body,
                                textColor = colors.text,
                                searchQuery = searchQuery,
                                isCurrentMatch = isCurrentMatch,
                                onImageClick = onImageClick,
                            )
                        }
                    }
                }
            }
        }
    }
}
