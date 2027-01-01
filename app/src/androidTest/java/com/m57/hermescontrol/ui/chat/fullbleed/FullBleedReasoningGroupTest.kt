package com.m57.hermescontrol.ui.chat.fullbleed

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.m57.hermescontrol.theme.HermesControlTheme
import com.m57.hermescontrol.ui.chat.ChatMessage
import com.m57.hermescontrol.ui.chat.ChatSearchState
import com.m57.hermescontrol.ui.chat.ChatTimelineState
import com.m57.hermescontrol.ui.chat.ChatUiState
import com.m57.hermescontrol.ui.chat.MessageRole
import com.m57.hermescontrol.ui.chat.SearchTarget
import com.m57.hermescontrol.ui.chat.StreamingState
import com.m57.hermescontrol.ui.chat.components.rememberChatScrollController
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FullBleedReasoningGroupTest {
    @get:Rule
    val compose = createComposeRule()

    private val first = ChatMessage("r1", MessageRole.ASSISTANT, "", reasoningText = "Check the request")
    private val tool = ChatMessage("t1", MessageRole.TOOL, "Lookup result", toolName = "web_search")
    private val second = ChatMessage("r2", MessageRole.ASSISTANT, "", reasoningText = "Review the lookup")
    private val answer = ChatMessage("a1", MessageRole.ASSISTANT, "Here is the answer")
    private val grouped = mutableStateOf(true)
    private val streaming = mutableStateOf(StreamingState())

    @Test
    fun reasoningCollapsesTogetherAndGroupingCanChangeInAnOpenChat() {
        showTranscript(listOf(first, tool, second, answer))
        compose.onAllNodesWithTag("reasoning_card").assertCountEquals(1)
        compose.onNodeWithTag("fullbleed_tool_row").assertIsDisplayed()
        compose.onNodeWithText(first.reasoningText).assertDoesNotExist()
        compose.onNodeWithText(second.reasoningText).assertDoesNotExist()

        compose.onNodeWithTag("reasoning_card").performClick()
        compose.onNodeWithText(first.reasoningText).assertIsDisplayed()
        compose.onNodeWithText(second.reasoningText).assertIsDisplayed()
        compose.onNodeWithTag("reasoning_card").performClick()
        compose.onNodeWithText(second.reasoningText).assertDoesNotExist()

        compose.runOnIdle { grouped.value = false }
        compose.onAllNodesWithTag("reasoning_card").assertCountEquals(2)
        compose.runOnIdle { grouped.value = true }
        compose.onAllNodesWithTag("reasoning_card").assertCountEquals(1)
    }

    @Test
    fun streamingAddsToTheAlreadyOpenCard() {
        showTranscript(listOf(first, tool))
        compose.onNodeWithTag("reasoning_card").performClick()
        compose.runOnIdle {
            streaming.value =
                StreamingState(
                    streamingMessage = second.copy(isStreaming = true),
                    isReasoning = true,
                )
        }
        compose.onAllNodesWithTag("reasoning_card").assertCountEquals(1)
        compose.onNodeWithText(first.reasoningText).assertIsDisplayed()
        compose.onNodeWithText(second.reasoningText).assertIsDisplayed()
    }

    @Test
    fun searchOpensTheGroupForALaterStep() {
        val search = ChatSearchState()
        val longFirst = first.copy(reasoningText = List(40) { "Check item ${it + 1}" }.joinToString("\n\n"))
        showTranscript(listOf(longFirst, tool, second, answer), search)
        compose.runOnIdle {
            search.isActive = true
            search.query = "lookup"
            search.matchIndices = listOf(2)
            search.matchOffsets = listOf(11)
            search.matchTargets = listOf(SearchTarget.REASONING)
            search.currentIndex = 0
            search.matchedIds = setOf(second.id)
            search.currentMatchId = second.id
        }
        compose.onNodeWithText(second.reasoningText).assertIsDisplayed()
    }

    @Test
    fun groupedReasoningChipHasAGapAboveTheAgentBubble() {
        showTranscript(listOf(first, tool, second, answer))
        val chip = compose.onNodeWithTag("reasoning_card").getUnclippedBoundsInRoot()
        val bubble = compose.onNodeWithTag("agent_bubble").getUnclippedBoundsInRoot()
        val gap = bubble.top - chip.bottom
        assertTrue("Expected gap between reasoning chip and agent bubble, was $gap", gap >= 5.dp)
    }

    private fun showTranscript(
        messages: List<ChatMessage>,
        search: ChatSearchState = ChatSearchState(),
    ) {
        val listState = LazyListState()
        compose.setContent {
            val controller = rememberChatScrollController(listState, rememberCoroutineScope())
            HermesControlTheme {
                Box(Modifier.size(width = 320.dp, height = 480.dp)) {
                    FullBleedChatList(
                        transcript =
                            TranscriptUiState
                                .resolve(
                                    chat = ChatUiState(messages = messages, currentSessionId = "session"),
                                    timeline = ChatTimelineState(),
                                    streaming = streaming.value,
                                    savingAttachmentPath = null,
                                    speakingMessageId = null,
                                ).copy(groupReasoningSteps = grouped.value),
                        actions = testTranscriptActions(),
                        searchState = search,
                        listState = listState,
                        scrollController = controller,
                    )
                }
            }
        }
    }
}
