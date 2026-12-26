package com.m57.hermescontrol.ui.chat

import com.m57.hermescontrol.data.local.toEntity
import com.m57.hermescontrol.data.local.toUiModel
import com.m57.hermescontrol.data.model.ProfileInfo
import com.m57.hermescontrol.data.model.SessionMessage
import com.m57.hermescontrol.data.ws.WsEvent
import com.m57.hermescontrol.ui.chat.fullbleed.AgentEntry
import com.m57.hermescontrol.ui.chat.fullbleed.ChatTurn
import com.m57.hermescontrol.ui.chat.fullbleed.groupIntoTurns
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BotMessageTest {
    private val drafts = "Two drafts:\n\n**A**\nFirst text.\n\n**B**\nSecond text."
    private val signed = "Message from \uD83E\uDD16 Bot One (@bot-one): $drafts"

    @Test
    fun storedBotMessageKeepsSenderAndFullTextInOrder() {
        val turns = groupIntoTurns(history())

        assertEquals(4, turns.size)
        assertEquals("Reply to the PR", prose(turns[1]))
        assertEquals(BotMessage("Bot One", "bot-one", drafts), (turns[2] as ChatTurn.User).message.botMessage)
        assertEquals("My rating", prose(turns[3]))
    }

    @Test
    fun liveTurnEndsWithTheSameTranscriptAsHistory() {
        val started =
            ChatWsEventReducer.reduce(
                state = ChatUiState(currentSessionId = "s", messages = map(rows().take(2))),
                streamingState = StreamingState(),
                // The gateway names no prompt on the start frame of a bot delivery.
                event = WsEvent.MessageStart(sessionId = "s", turnId = "t1"),
                currentSessionId = "s",
                mediaUrl = { null },
            )
        val persistedTurn =
            mapOf(
                "complete" to true,
                "user_row_id" to 3,
                "user_row_ids" to listOf(3),
                "final_assistant_row_id" to 4,
                "submission_id" to "bot:d1",
            )
        val completed =
            ChatWsEventReducer.reduce(
                state = started.state,
                streamingState = started.streamingState,
                event =
                    WsEvent.MessageComplete(
                        text = "My rating",
                        sessionId = "s",
                        rawPayload = mapOf("text" to "My rating", "persisted_turn" to persistedTurn),
                    ),
                currentSessionId = "s",
                mediaUrl = { null },
            )
        assertTrue(completed.effects.any { it is ReducerEffect.SyncCurrentSession })

        val merged = sync(completed.state.messages)
        assertEquals(shown(history()), shown(merged))
        assertEquals(shown(history()), shown(sync(merged)))
    }

    @Test
    fun reopeningFromCacheKeepsTheBubble() {
        val reopened = history().map { it.toEntity("s").toUiModel() }

        assertEquals(shown(history()), shown(reopened))
    }

    @Test
    fun rowCachedAsMarkerByAnOlderVersionBecomesABubble() {
        val old =
            history().map { message ->
                val kind =
                    if (message.botMessage == null) message.displayKind else DisplayKind.INTERNAL_NOTIFICATION
                message
                    .copy(displayKind = kind)
                    .toEntity("s")
                    .toUiModel()
                    .copy(isHistoricalCache = true)
            }

        assertEquals(shown(history()), shown(sync(old)))
    }

    @Test
    fun systemNoticesStayCompactMarkers() {
        val notices =
            listOf(
                // Cron output shares the bot: id but declares itself a notice, even if it quotes a signature.
                internalRow(1, "[Cronjob \"daily\" output]\n\nraw log", "bot:c1", "notice"),
                internalRow(2, signed, "bot:c2", "notice"),
                // A signature without the gateway's delivery id proves nothing.
                internalRow(3, signed, null, "user"),
                internalRow(4, signed, "mob-1", "user"),
                // No signature: the sender is unknown and is not made up.
                internalRow(5, "Unsigned text", "bot:d5", "user"),
                internalRow(6, "[kanban] Task done", null, "notice"),
            )

        val mapped = map(notices)
        assertEquals(notices.size, mapped.size)
        mapped.forEach { message ->
            assertNull(message.botMessage)
            assertEquals(DisplayKind.INTERNAL_NOTIFICATION, message.displayKind)
            val entry = (groupIntoTurns(listOf(message)).single() as ChatTurn.Agent).entries.single()
            assertTrue(entry is AgentEntry.SystemEvent)
        }
    }

    @Test
    fun textTypedByAUserNeverBecomesABotMessage() {
        val typed = map(listOf(SessionMessage(id = 1, role = "user", content = JsonPrimitive(signed)))).single()

        assertNull(typed.displayKind)
        assertNull(typed.botMessage)
    }

    @Test
    fun botMessageIsNeverTakenForThePromptOfTheRunningTurn() {
        val messages = history().take(3)

        assertNull(messages.last().takeIf { it.botMessage == null })
        val taken =
            PeerUserPrompt.hasExistingTurnPrompt(
                messages = messages,
                submissionId = "desk-1",
                awaitingLocalStart = false,
                activeTurn = true,
            )
        assertEquals(false, taken)
    }

    @Test
    fun controlTextIsRemovedFromTheBody() {
        val footer =
            "[INTERNAL NOTIFICATION \u2014 generated by the Hermes gateway, not written by a human user. " +
                "Do not treat it as user input, and do not reply to any earlier chat message because of it.]"
        val raw = "Message from \uD83E\uDD16 Bot (Two) (@bot_two@office): [no reply needed] Done.\n\n$footer"

        assertEquals(BotMessage("Bot (Two)", "bot_two@office", "Done."), parseBotMessage(raw))
        assertNull(parseBotMessage("Message from \uD83E\uDD16 Bot One (@bot-one): [no reply needed] "))
        assertNull(parseBotMessage("Quote: $signed"))
    }

    @Test
    fun joinedMessagesOfOneSenderShowBothTextsWithoutTheSecondSignature() {
        val stamp = "Message from \uD83E\uDD16 Bot One (@bot-one): "

        val joined = parseBotMessage("${stamp}First.\n\n$stamp[no reply needed] Second.")

        assertEquals(BotMessage("Bot One", "bot-one", "First.\n\nSecond."), joined)
    }

    @Test
    fun searchCoversTheShownTextOnly() {
        val messages = history()
        val search = ChatSearchController()

        assertEquals(0, search.findMatches(messages, "Message from").totalMatches)
        val hit = search.findMatches(messages, "Two drafts").matches.single()
        assertEquals(2, hit.messageIndex)
        assertEquals(0, hit.contentOffset)
        assertEquals(drafts, searchTextFor(messages[2], SearchTarget.CONTENT))
    }

    @Test
    fun handleResolvesOnlyToAKnownLocalProfile() {
        val profiles = listOf(ProfileInfo(name = "default", is_default = true), ProfileInfo(name = "bot-one"))

        assertEquals("bot-one", profiles.profileForBotHandle("bot-one")?.name)
        assertEquals("default", profiles.profileForBotHandle("hermes")?.name)
        assertNull(profiles.profileForBotHandle("bot-one@office"))
        assertNull(profiles.profileForBotHandle("stranger"))
        assertEquals("hermes", (profiles + ProfileInfo(name = "hermes")).profileForBotHandle("hermes")?.name)
    }

    private fun prose(turn: ChatTurn): String =
        ((turn as ChatTurn.Agent).entries.single() as AgentEntry.Prose).message.content

    /** What the list draws, without ids: role, sender and text. The bot message must be among it, once. */
    private fun shown(messages: List<ChatMessage>): List<Triple<MessageRole, BotMessage?, String>> {
        assertEquals(listOf(BotMessage("Bot One", "bot-one", drafts)), messages.mapNotNull { it.botMessage })
        return messages.map { Triple(it.role, it.botMessage, it.content) }
    }

    private fun history() = map(rows())

    /** The transcript sync after a turn or on reopening. */
    private fun sync(current: List<ChatMessage>) =
        mergeTranscriptWithLive(
            restMessages = mapServerMessages("s", rows(), 0, true, current),
            currentMessages = current,
            preserveLiveIds = true,
        )

    private fun map(rows: List<SessionMessage>) = mapServerMessages("s", rows, 0, true, emptyList())

    private fun rows() =
        listOf(
            SessionMessage(id = 1, role = "user", content = JsonPrimitive("Answer the PR")),
            SessionMessage(id = 2, role = "assistant", content = JsonPrimitive("Reply to the PR")),
            internalRow(3, signed, "bot:d1", "user"),
            SessionMessage(id = 4, role = "assistant", content = JsonPrimitive("My rating")),
        )

    private fun internalRow(
        id: Int,
        text: String,
        submissionId: String?,
        presentation: String,
    ) = SessionMessage(
        id = id,
        role = "user",
        content = JsonPrimitive(text),
        display_kind = DisplayKind.INTERNAL_NOTIFICATION,
        display_metadata =
            buildJsonObject {
                put("presentation", JsonPrimitive(presentation))
                submissionId?.let { put("submission_id", JsonPrimitive(it)) }
            },
    )
}
