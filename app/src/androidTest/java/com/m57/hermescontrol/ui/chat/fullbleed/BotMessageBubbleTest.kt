package com.m57.hermescontrol.ui.chat.fullbleed

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.m57.hermescontrol.data.local.AgentBubbleStyle
import com.m57.hermescontrol.data.model.SessionMessage
import com.m57.hermescontrol.theme.AppDesign
import com.m57.hermescontrol.theme.HaloPalette
import com.m57.hermescontrol.theme.HermesControlTheme
import com.m57.hermescontrol.theme.ThemePreference
import com.m57.hermescontrol.ui.chat.BotMessage
import com.m57.hermescontrol.ui.chat.ChatMessage
import com.m57.hermescontrol.ui.chat.ChatSearchState
import com.m57.hermescontrol.ui.chat.ChatTimelineState
import com.m57.hermescontrol.ui.chat.ChatUiState
import com.m57.hermescontrol.ui.chat.MessageRole
import com.m57.hermescontrol.ui.chat.StreamingState
import com.m57.hermescontrol.ui.chat.components.rememberChatScrollController
import com.m57.hermescontrol.ui.chat.mapServerMessages
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BotMessageBubbleTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun botMessageShowsAvatarSenderAndFullTextWhileNoticesStayCompact() {
        val requestedHandles = mutableSetOf<String>()
        show(requestedHandles)

        compose.onAllNodesWithTag("bot_message_avatar").assertCountEquals(1)
        compose.onNodeWithTag("bot_message_avatar", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("Bot One").assertIsDisplayed()
        compose.onNodeWithText("First text.", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Second text.", substring = true).assertIsDisplayed()
        assertEquals(setOf("bot-one"), requestedHandles)

        val reply = compose.onNodeWithText("Reply to the PR").getUnclippedBoundsInRoot()
        val sender = compose.onNodeWithText("Bot One").getUnclippedBoundsInRoot()
        val rating = compose.onNodeWithText("My rating").getUnclippedBoundsInRoot()
        assertTrue(reply.top < sender.top && sender.top < rating.top)

        // Neither the signature nor the log behind a notice reaches the screen.
        compose.onAllNodesWithText("Message from", substring = true).assertCountEquals(0)
        compose.onAllNodesWithText("raw log", substring = true).assertCountEquals(0)
    }

    @Test
    fun botColorsApplyToBothBubbleRenderersWhileBareProseUsesNormalText() {
        val original = AgentBubbleStyle.isEnabled()
        val background = Color(0xFF4F46E5)
        val bubbleText = Color(0xFFE0E7FF)
        val normalText = Color(0xFF1C1B1F)

        try {
            AgentBubbleStyle.set(true)
            compose.setContent {
                HermesControlTheme(
                    themePreference = ThemePreference.LIGHT,
                    appDesign = AppDesign.CLASSIC,
                    haloPalette =
                        HaloPalette(
                            botBackground = background,
                            botText = bubbleText,
                            normalText = normalText,
                        ),
                ) {
                    Column {
                        FullBleedAgentMessage(ChatMessage(role = MessageRole.ASSISTANT, content = "Agent reply"))
                        BotMessageBubble(
                            message = ChatMessage(role = MessageRole.ASSISTANT, content = "Another bot reply"),
                            bot = BotMessage(senderName = "Bot One", handle = "bot-one", body = "Another bot reply"),
                            searchQuery = "",
                            isCurrentMatch = false,
                            onImageClick = {},
                        )
                    }
                }
            }

            val pixels = compose.onNodeWithTag("agent_bubble").captureToImage().toPixelMap()
            assertEquals(background, pixels[5, pixels.height / 2])
            assertEquals(bubbleText, textColor("Agent reply"))
            assertEquals(bubbleText, textColor("Another bot reply"))

            compose.runOnIdle { AgentBubbleStyle.set(false) }
            compose.onNodeWithTag("agent_bubble").assertDoesNotExist()
            assertEquals(normalText, textColor("Agent reply"))
            assertEquals(bubbleText, textColor("Another bot reply"))
        } finally {
            AgentBubbleStyle.set(original)
        }
    }

    private fun textColor(text: String): Color {
        val layouts = mutableListOf<TextLayoutResult>()
        compose.onNodeWithText(text).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        return layouts
            .single()
            .layoutInput.style.color
    }

    private fun show(requestedHandles: MutableSet<String>) {
        val messages =
            mapServerMessages(
                "s",
                listOf(
                    SessionMessage(id = 1, role = "assistant", content = JsonPrimitive("Reply to the PR")),
                    internalRow(
                        2,
                        "Message from \uD83E\uDD16 Bot One (@bot-one): First text.\n\nSecond text.",
                        "bot:d1",
                        "user",
                    ),
                    SessionMessage(id = 3, role = "assistant", content = JsonPrimitive("My rating")),
                    internalRow(4, "[Cronjob \"daily\" output]\n\nraw log", "bot:c1", "notice"),
                ),
                0,
                true,
                emptyList(),
            )
        val listState = LazyListState()
        compose.setContent {
            val scope = rememberCoroutineScope()
            val controller = rememberChatScrollController(listState, scope)
            HermesControlTheme {
                CompositionLocalProvider(
                    LocalBotSenderLook provides { handle ->
                        requestedHandles += handle
                        BotSenderLook(avatar = null, icon = null, defaultLogo = true)
                    },
                ) {
                    Box(Modifier.size(width = 360.dp, height = 640.dp)) {
                        FullBleedChatList(
                            transcript =
                                TranscriptUiState.resolve(
                                    chat = ChatUiState(messages = messages, currentSessionId = "s"),
                                    timeline = ChatTimelineState(),
                                    streaming = StreamingState(),
                                    savingAttachmentPath = null,
                                    speakingMessageId = null,
                                ),
                            actions = testTranscriptActions(),
                            searchState = ChatSearchState(),
                            listState = listState,
                            scrollController = controller,
                        )
                    }
                }
            }
        }
    }

    private fun internalRow(
        id: Int,
        text: String,
        submissionId: String,
        presentation: String,
    ) = SessionMessage(
        id = id,
        role = "user",
        content = JsonPrimitive(text),
        display_kind = "internal_notification",
        display_metadata =
            buildJsonObject {
                put("presentation", JsonPrimitive(presentation))
                put("submission_id", JsonPrimitive(submissionId))
            },
    )
}
