package com.m57.hermescontrol.ui.chat.fullbleed

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.MediumTest
import com.m57.hermescontrol.ui.chat.ChatMessage
import com.m57.hermescontrol.ui.chat.ChatSearchState
import com.m57.hermescontrol.ui.chat.ChatTimelineState
import com.m57.hermescontrol.ui.chat.ChatUiState
import com.m57.hermescontrol.ui.chat.MessageRole
import com.m57.hermescontrol.ui.chat.SearchTarget
import com.m57.hermescontrol.ui.chat.StreamingState
import com.m57.hermescontrol.ui.chat.ToolStatus
import com.m57.hermescontrol.ui.chat.components.ChatScrollController
import com.m57.hermescontrol.ui.chat.components.LocalMessageMenuActions
import com.m57.hermescontrol.ui.chat.components.MessageMenuActions
import com.m57.hermescontrol.ui.chat.components.rememberChatScrollController
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Instrumented Compose UI tests for the full-bleed chat renderer (issue #866).
 *
 * Validates the parallel renderer's hierarchy contract:
 * - user messages KEEP the bubble (universal anchor)
 * - assistant prose renders full-bleed (no bubble), one turn header per turn
 * - tool rows render as distinct compact rows, NOT full-bleed prose
 * - streaming + clarify still render
 */
@RunWith(AndroidJUnit4::class)
@MediumTest
class FullBleedChatListTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    private fun msg(
        id: String,
        role: MessageRole,
        content: String = "content-$id",
        toolStatus: ToolStatus? = null,
        isStreaming: Boolean = false,
        tokenCount: Int? = null,
        tps: Double? = null,
    ) = ChatMessage(
        id = id,
        role = role,
        content = content,
        toolStatus = toolStatus,
        isStreaming = isStreaming,
        tokenCount = tokenCount,
        tps = tps,
    )

    private fun render(
        messages: List<ChatMessage>,
        streamingMessage: ChatMessage? = null,
        streamingState: StreamingState = StreamingState(streamingMessage = streamingMessage),
        isAgentTyping: Boolean = streamingMessage?.isStreaming == true,
        clarify: Boolean = false,
        messageStatsEnabled: Boolean = false,
        showUserMessageTokens: Boolean = true,
        showAssistantMessageTokens: Boolean = true,
        showTokensPerSecond: Boolean = true,
        searchState: ChatSearchState = ChatSearchState(),
        onController: (ChatScrollController) -> Unit = {},
        onReply: ((ChatMessage) -> Unit)? = null,
        layoutDirection: LayoutDirection = LayoutDirection.Ltr,
    ) {
        composeTestRule.setContent {
            val listState = remember { LazyListState() }
            // Frame-clocked scope, matching ChatScreen: animated scrolls need a MonotonicFrameClock.
            val scrollController = rememberChatScrollController(listState, rememberCoroutineScope())
            SideEffect { onController(scrollController) }
            CompositionLocalProvider(
                LocalMessageMenuActions provides MessageMenuActions(onReply = onReply),
                LocalLayoutDirection provides layoutDirection,
            ) {
                FullBleedChatList(
                    transcript =
                        TranscriptUiState.resolve(
                            chat =
                                ChatUiState(
                                    messages = messages,
                                    isAgentTyping = isAgentTyping,
                                    typingEffectEnabled = false,
                                    typingEffectDelayMs = 30,
                                    messageStatsEnabled = messageStatsEnabled,
                                    showUserMessageTokens = showUserMessageTokens,
                                    showAssistantMessageTokens = showAssistantMessageTokens,
                                    showTokensPerSecond = showTokensPerSecond,
                                    clarifyRequest =
                                        if (clarify) {
                                            com.m57.hermescontrol.ui.chat.ClarifyUi(
                                                text = "pick",
                                                options = listOf("a"),
                                            )
                                        } else {
                                            null
                                        },
                                ),
                            timeline = ChatTimelineState(),
                            streaming = streamingState,
                            savingAttachmentPath = null,
                            speakingMessageId = null,
                        ),
                    actions = testTranscriptActions(),
                    searchState = searchState,
                    listState = listState,
                    scrollController = scrollController,
                )
            }
        }
    }

    @Test
    fun swipeRepliesToUserAndAgentAfterRelease() {
        val replies = mutableListOf<String>()
        render(
            messages =
                listOf(
                    msg("u1", MessageRole.USER, "A user message long enough to drag from its leading edge"),
                    msg("a1", MessageRole.ASSISTANT, "An assistant message"),
                ),
            onReply = { replies.add(it.id) },
        )

        for (tag in listOf("chat_bubble_user", "fullbleed_agent_message")) {
            composeTestRule.onNodeWithTag(tag).performTouchInput {
                down(Offset(20.dp.toPx(), center.y))
                moveBy(Offset(80.dp.toPx(), 0f))
            }
            composeTestRule.runOnIdle {
                assertEquals(if (tag == "chat_bubble_user") emptyList() else listOf("u1"), replies)
            }
            composeTestRule.onNodeWithTag(tag).performTouchInput { up() }
        }
        composeTestRule.runOnIdle { assertEquals(listOf("u1", "a1"), replies) }
    }

    @Test
    fun shortReverseAndCancelledSwipesLeaveReplyUntouched() {
        val replies = mutableListOf<String>()
        render(
            messages = listOf(msg("a1", MessageRole.ASSISTANT, "An assistant message")),
            onReply = { replies.add(it.id) },
        )
        val agent = composeTestRule.onNodeWithTag("fullbleed_agent_message")
        agent.performTouchInput {
            down(center)
            moveBy(Offset(32.dp.toPx(), 0f))
            up()
            down(center)
            moveBy(Offset(80.dp.toPx(), 0f))
            moveBy(Offset(-52.dp.toPx(), 0f))
            up()
            down(center)
            moveBy(Offset(80.dp.toPx(), 0f))
            cancel()
        }
        composeTestRule.runOnIdle { assertEquals(emptyList<String>(), replies) }
    }

    @Test
    fun rtlOnlyRepliesWhenSwipingLeft() {
        val replies = mutableListOf<String>()
        render(
            messages = listOf(msg("a1", MessageRole.ASSISTANT, "An assistant message")),
            onReply = { replies.add(it.id) },
            layoutDirection = LayoutDirection.Rtl,
        )
        val agent = composeTestRule.onNodeWithTag("fullbleed_agent_message")
        agent.performTouchInput {
            down(center)
            moveBy(Offset(80.dp.toPx(), 0f))
            up()
        }
        composeTestRule.runOnIdle { assertEquals(emptyList<String>(), replies) }
        agent.performTouchInput {
            down(center)
            moveBy(Offset(-80.dp.toPx(), 0f))
            up()
        }
        composeTestRule.runOnIdle { assertEquals(listOf("a1"), replies) }
    }

    @Test
    fun rightSwipeOnCodeAtScrollBoundaryDoesNotReply() {
        val replies = mutableListOf<String>()
        val content = "Agent prose\n\n```text\n" + "long code line ".repeat(24) + "\n```"
        render(
            messages = listOf(msg("a1", MessageRole.ASSISTANT, content)),
            onReply = { replies.add(it.id) },
        )
        composeTestRule.onNodeWithTag("code_block", useUnmergedTree = true).performTouchInput {
            down(Offset(center.x, bottom - 10.dp.toPx()))
            moveBy(Offset(80.dp.toPx(), 0f))
            up()
        }
        composeTestRule.runOnIdle { assertEquals(emptyList<String>(), replies) }
    }

    @Test
    fun upwardUserGesture_pausesBottomFollow() {
        lateinit var scrollController: ChatScrollController
        render(
            messages = List(40) { index -> msg("u$index", MessageRole.USER) },
            onController = { scrollController = it },
            onReply = { error("Vertical scrolling triggered reply for ${it.id}") },
        )
        composeTestRule.runOnIdle { scrollController.jumpToBottom() }
        composeTestRule.waitForIdle()
        composeTestRule.onRoot().performTouchInput { swipeDown() }
        composeTestRule.runOnIdle { assertFalse(scrollController.isFollowingBottom) }
    }

    @Test
    fun searchNavigatesToToolRowBeyondInitialViewport() {
        val search =
            ChatSearchState().apply {
                isActive = true
                query = "terminal"
                matchIndices = listOf(30)
                matchOffsets = listOf(0)
                matchTargets = listOf(SearchTarget.TOOL)
                currentIndex = 0
                matchedIds = setOf("tool")
                currentMatchId = "tool"
            }
        render(
            messages =
                List(30) { index -> msg("user-$index", MessageRole.USER) } +
                    ChatMessage("tool", MessageRole.TOOL, "opaque", toolName = "terminal"),
            searchState = search,
        )

        composeTestRule.onNodeWithTag("fullbleed_tool_row").assertIsDisplayed()
        composeTestRule.onNodeWithText("terminal").assertIsDisplayed()
    }

    @Test
    fun userMessages_keepBubble_agentProse_isFullBleed() {
        render(
            listOf(
                msg("u1", MessageRole.USER),
                msg("a1", MessageRole.ASSISTANT),
            ),
        )
        composeTestRule.onNodeWithTag("chat_bubble_user").assertIsDisplayed()
        composeTestRule.onNodeWithTag("fullbleed_agent_message").assertIsDisplayed()
    }

    @Test
    fun agentProse_hasNoBubbleContainer() {
        render(listOf(msg("a1", MessageRole.ASSISTANT)))
        composeTestRule.onNodeWithTag("chat_bubble_assistant").assertDoesNotExist()
        composeTestRule.onNodeWithTag("fullbleed_agent_message").assertIsDisplayed()
    }

    @Test
    fun toolRows_renderCompact_notFullBleed() {
        render(
            listOf(
                msg("a1", MessageRole.ASSISTANT),
                msg("t1", MessageRole.TOOL, toolStatus = ToolStatus.COMPLETED),
            ),
        )
        composeTestRule.onNodeWithTag("fullbleed_tool_row").assertIsDisplayed()
        // exactly one full-bleed message (the prose), not the tool row
        composeTestRule.onAllNodesWithTag("fullbleed_agent_message").assertCountEquals(1)
    }

    @Test
    fun assistantHeader_isRemovedFromEveryAgentTurn() {
        render(
            listOf(
                msg("a1", MessageRole.ASSISTANT),
                msg("t1", MessageRole.TOOL, toolStatus = ToolStatus.COMPLETED),
                msg("a2", MessageRole.ASSISTANT),
                msg("u2", MessageRole.USER),
                msg("a3", MessageRole.ASSISTANT),
            ),
        )
        composeTestRule.onAllNodesWithTag("fullbleed_agent_header").assertCountEquals(0)
        composeTestRule.onNodeWithTag("fullbleed_finish_time").assertDoesNotExist()
    }

    @Test
    fun messageStats_masterOff_hidesAllMetadata() {
        render(
            messages =
                listOf(
                    msg("u1", MessageRole.USER, tokenCount = 123),
                    msg("a1", MessageRole.ASSISTANT, tokenCount = 456, tps = 42.5),
                ),
        )
        composeTestRule.onNodeWithTag("bubble_token_count").assertDoesNotExist()
        composeTestRule.onNodeWithTag("fullbleed_token_count").assertDoesNotExist()
        composeTestRule.onNodeWithTag("fullbleed_tps").assertDoesNotExist()
    }

    @Test
    fun messageStats_userTokensOnly_showsOnlyUserTokens() {
        render(
            messages =
                listOf(
                    msg("u1", MessageRole.USER, tokenCount = 123),
                    msg("a1", MessageRole.ASSISTANT, tokenCount = 456, tps = 42.5),
                ),
            messageStatsEnabled = true,
            showAssistantMessageTokens = false,
            showTokensPerSecond = false,
        )
        composeTestRule.onNodeWithTag("bubble_token_count").assertIsDisplayed()
        composeTestRule.onNodeWithTag("fullbleed_token_count").assertDoesNotExist()
        composeTestRule.onNodeWithTag("fullbleed_tps").assertDoesNotExist()
    }

    @Test
    fun messageStats_assistantTokensOnly_showsOnlyAssistantTokens() {
        render(
            messages =
                listOf(
                    msg("u1", MessageRole.USER, tokenCount = 123),
                    msg("a1", MessageRole.ASSISTANT, tokenCount = 456, tps = 42.5),
                ),
            messageStatsEnabled = true,
            showUserMessageTokens = false,
            showTokensPerSecond = false,
        )
        composeTestRule.onNodeWithTag("bubble_token_count").assertDoesNotExist()
        composeTestRule.onNodeWithTag("fullbleed_token_count").assertIsDisplayed()
        composeTestRule.onNodeWithTag("fullbleed_tps").assertDoesNotExist()
    }

    @Test
    fun messageStats_tpsOnly_showsOnlyAssistantTps() {
        render(
            messages =
                listOf(
                    msg("u1", MessageRole.USER, tokenCount = 123),
                    msg("a1", MessageRole.ASSISTANT, tokenCount = 456, tps = 42.5),
                ),
            messageStatsEnabled = true,
            showUserMessageTokens = false,
            showAssistantMessageTokens = false,
        )
        composeTestRule.onNodeWithTag("bubble_token_count").assertDoesNotExist()
        composeTestRule.onNodeWithTag("fullbleed_token_count").assertDoesNotExist()
        composeTestRule.onNodeWithTag("fullbleed_tps").assertIsDisplayed()
    }

    @Test
    fun messageStats_allEnabled_showsUserTokensAssistantTokensAndTps() {
        render(
            messages =
                listOf(
                    msg("u1", MessageRole.USER, tokenCount = 123),
                    msg("a1", MessageRole.ASSISTANT, tokenCount = 456, tps = 42.5),
                ),
            messageStatsEnabled = true,
        )
        composeTestRule.onNodeWithTag("bubble_token_count").assertIsDisplayed()
        composeTestRule.onNodeWithTag("fullbleed_token_count").assertIsDisplayed()
        composeTestRule.onNodeWithTag("fullbleed_tps").assertIsDisplayed()
        composeTestRule.onAllNodesWithTag("fullbleed_agent_header").assertCountEquals(0)
        composeTestRule.onNodeWithTag("fullbleed_finish_time").assertDoesNotExist()
    }

    @Test
    fun messageStats_nullAndZeroValues_areHidden() {
        render(
            messages =
                listOf(
                    msg("u1", MessageRole.USER, tokenCount = 0),
                    msg("a1", MessageRole.ASSISTANT, tokenCount = 0, tps = 0.0),
                ),
            messageStatsEnabled = true,
        )
        composeTestRule.onNodeWithTag("bubble_token_count").assertDoesNotExist()
        composeTestRule.onNodeWithTag("fullbleed_token_count").assertDoesNotExist()
        composeTestRule.onNodeWithTag("fullbleed_tps").assertDoesNotExist()
    }

    @Test
    fun messageStats_streamingAssistant_hidesFinalMetadata() {
        render(
            messages = listOf(msg("u1", MessageRole.USER)),
            streamingMessage =
                msg(
                    "s1",
                    MessageRole.ASSISTANT,
                    content = "",
                    isStreaming = true,
                    tokenCount = 456,
                    tps = 42.5,
                ),
            isAgentTyping = true,
            messageStatsEnabled = true,
        )
        composeTestRule.onNodeWithTag("fullbleed_token_count").assertDoesNotExist()
        composeTestRule.onNodeWithTag("fullbleed_tps").assertDoesNotExist()
        composeTestRule.onNodeWithTag("typing_indicator").assertIsDisplayed()
    }

    @Test
    fun assistantStats_wrapInsideConstrainedWidth() {
        composeTestRule.setContent {
            Box(
                modifier = Modifier.width(220.dp).testTag("stats_host"),
            ) {
                FullBleedAgentMessage(
                    message = msg("a1", MessageRole.ASSISTANT, tokenCount = 123456789, tps = 9876.5),
                    messageStatsEnabled = true,
                )
            }
        }
        composeTestRule.waitForIdle()
        val host = composeTestRule.onNodeWithTag("stats_host").getUnclippedBoundsInRoot()
        val token = composeTestRule.onNodeWithTag("fullbleed_token_count").getUnclippedBoundsInRoot()
        val tps = composeTestRule.onNodeWithTag("fullbleed_tps").getUnclippedBoundsInRoot()
        assert(token.left >= host.left)
        assert(token.right <= host.right)
        assert(tps.left >= host.left)
        assert(tps.right <= host.right)
    }

    @Test
    fun streaming_and_clarify_stillRender() {
        render(
            messages = listOf(msg("u1", MessageRole.USER)),
            streamingMessage = msg("s1", MessageRole.ASSISTANT, content = "streaming", isStreaming = true),
            clarify = true,
        )
        composeTestRule.onNodeWithTag("fullbleed_agent_message").assertIsDisplayed()
        composeTestRule.onNodeWithTag("clarify_bubble").assertIsDisplayed()
    }

    @Test
    fun emptyStreamingMessage_showsTypingStatus_withoutEmptyAssistantProse() {
        render(
            messages = listOf(msg("u1", MessageRole.USER)),
            streamingMessage = msg("s1", MessageRole.ASSISTANT, content = "", isStreaming = true),
            isAgentTyping = true,
        )
        composeTestRule.onNodeWithTag("typing_indicator").assertIsDisplayed()
        composeTestRule.onNodeWithTag("fullbleed_agent_message").assertDoesNotExist()
    }

    @Test
    fun reasoningStreaming_showsReasoningCard_withoutDuplicateThinkingStatus() {
        val streaming =
            msg(
                "s1",
                MessageRole.ASSISTANT,
                content = "",
                isStreaming = true,
            ).copy(reasoningText = "step")
        render(
            messages = listOf(msg("u1", MessageRole.USER)),
            streamingMessage = streaming,
            streamingState =
                StreamingState(
                    streamingMessage = streaming,
                    isReasoning = true,
                    reasoningText = "step",
                ),
            isAgentTyping = true,
        )
        composeTestRule.onNodeWithTag("reasoning_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("agent_status_thinking").assertDoesNotExist()
        composeTestRule.onNodeWithTag("typing_indicator").assertDoesNotExist()
    }

    @Test
    fun runningVisibleTool_doesNotDuplicateWithTailStatus() {
        render(
            messages =
                listOf(
                    msg("u1", MessageRole.USER),
                    msg("t1", MessageRole.TOOL, toolStatus = ToolStatus.RUNNING).copy(toolName = "web_search"),
                ),
            isAgentTyping = true,
        )
        composeTestRule.onNodeWithTag("fullbleed_tool_row").assertIsDisplayed()
        composeTestRule.onNodeWithTag("agent_status_tool").assertDoesNotExist()
        composeTestRule.onNodeWithTag("typing_indicator").assertDoesNotExist()
    }
}
