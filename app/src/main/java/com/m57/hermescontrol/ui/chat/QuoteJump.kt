package com.m57.hermescontrol.ui.chat

import com.m57.hermescontrol.data.model.ReplyToTarget
import com.m57.hermescontrol.data.remote.NetworkError
import com.m57.hermescontrol.data.remote.NetworkMonitor

enum class QuoteJumpError {
    MISSING_REFERENCE,
    OTHER_CONVERSATION,
    UNAVAILABLE,
    DELETED,
    OFFLINE,
    LOAD_FAILED,
}

/** Scroll/highlight request for a pinned message source (#170). */
data class PinnedJump(
    val targetId: String,
)

data class QuoteJump(
    val replyId: String,
    val replyScrollOffset: Int,
    val returnWindow: ChatTimelineState,
    val retryReply: ChatMessage,
    val targetId: String? = null,
    val returning: Boolean = false,
    val shown: Boolean = false,
)

internal fun ReplyToTarget.isFromAnotherSession(sessionId: String?): Boolean {
    val id = messageId ?: return false
    if (!RestMessageId.isRest(id)) return false
    return sessionId == null || id.substringBeforeLast('-') != RestMessageId.sessionPrefix(sessionId).dropLast(1)
}

internal fun List<ChatMessage>.findQuotedMessage(target: ReplyToTarget): ChatMessage? =
    singleOrNull { message ->
        val author =
            when (message.role) {
                MessageRole.USER -> "user"
                MessageRole.ASSISTANT -> "assistant"
                else -> null
            }
        author == target.author &&
            if (target.rowId != null) {
                message.serverRowId == target.rowId
            } else {
                val id = target.messageId
                id != null && !RestMessageId.isRest(id) && message.id == id
            }
    }

internal fun ChatTimelineState.historyWindowFailure(
    quoteJump: QuoteJump?,
    message: String,
    quoteError: QuoteJumpError = QuoteJumpError.LOAD_FAILED,
): ChatTimelineState =
    if (quoteJump == null) {
        copy(windowErrorMessage = message)
    } else {
        copy(quoteError = quoteError)
    }

internal fun NetworkError.toQuoteJumpError(): QuoteJumpError =
    when {
        !NetworkMonitor.isConnected.value -> QuoteJumpError.OFFLINE
        this is NetworkError.Http && code == 410 -> QuoteJumpError.DELETED
        this is NetworkError.Http && code in setOf(404, 405, 501) -> QuoteJumpError.UNAVAILABLE
        else -> QuoteJumpError.LOAD_FAILED
    }
