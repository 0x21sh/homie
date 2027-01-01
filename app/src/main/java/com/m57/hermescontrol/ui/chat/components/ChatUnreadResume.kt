package com.m57.hermescontrol.ui.chat.components

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.m57.hermescontrol.data.local.AuthManager
import com.m57.hermescontrol.data.local.DataScope
import com.m57.hermescontrol.data.session.ChatReadCursorStore
import com.m57.hermescontrol.data.session.SessionAttentionStore
import com.m57.hermescontrol.data.session.sessionAttentionScopeKey
import com.m57.hermescontrol.ui.chat.ChatMessage
import com.m57.hermescontrol.ui.chat.MessageRole
import com.m57.hermescontrol.ui.chat.fullbleed.hasVisibleAgentContent
import com.m57.hermescontrol.ui.chat.knownRowId

internal fun ChatMessage.isUnreadCandidate(): Boolean =
    role == MessageRole.ASSISTANT && !isStreaming && hasVisibleAgentContent()

/** Stops at the first unread reply the viewport has not visited, including unconfirmed live rows. */
internal fun readThroughVisibleReplies(
    replies: List<ChatMessage>,
    cursor: Long,
    seen: Set<String>,
): Long =
    replies
        .asSequence()
        .filter { it.knownRowId?.let { row -> row > cursor } != false }
        .takeWhile { it.knownRowId != null && it.id in seen }
        .lastOrNull()
        ?.knownRowId ?: cursor

internal enum class OpeningStep { WAIT, LOAD_OLDER, RESOLVE }

/** A cached transcript may lack the newest replies, so only a found boundary is final before history settles. */
internal fun openingStep(
    unreadFound: Boolean,
    coversCursor: Boolean,
    historySettled: Boolean,
    canLoadOlder: Boolean,
): OpeningStep =
    when {
        coversCursor && unreadFound -> OpeningStep.RESOLVE
        !historySettled -> OpeningStep.WAIT
        !coversCursor && canLoadOlder -> OpeningStep.LOAD_OLDER
        else -> OpeningStep.RESOLVE
    }

/** True when the loaded transcript reaches back to [cursor], so no unread reply can sit above it. */
private fun reachesCursor(
    messages: List<ChatMessage>,
    cursor: Long,
    hasOlder: Boolean,
): Boolean = !hasOlder || messages.firstNotNullOfOrNull { it.knownRowId }?.let { it <= cursor } == true

internal class ChatUnreadResume(
    openingCursor: Long?,
) {
    val openingCursor = openingCursor
    var readThrough by mutableLongStateOf(openingCursor ?: -1)
    var dividerId by mutableStateOf<String?>(null)
    var jumpId by mutableStateOf<String?>(null)
    var openingResolved by mutableStateOf(false)
    var olderRequests = 0
    val seen = mutableSetOf<String>()
    var isStopped = false
        private set

    /** Explicit Mark unread: what is still on screen must not count as read again. */
    fun stopTracking() {
        isStopped = true
    }
}

@Composable
internal fun rememberChatUnreadResume(
    scope: DataScope?,
    sessionId: String?,
    messages: List<ChatMessage>,
    listState: LazyListState,
    scrollController: ChatScrollController,
    canRead: Boolean,
    explicitDestination: Boolean,
    loading: Boolean,
    historySettled: Boolean,
    hasOlder: Boolean,
    loadingOlder: Boolean,
    loadOlder: () -> Boolean,
): ChatUnreadResume {
    val owner = LocalLifecycleOwner.current
    val resume =
        remember(scope, sessionId) {
            ChatUnreadResume(
                if (scope != null && sessionId != null) {
                    ChatReadCursorStore.cursor(scope, sessionId)
                } else {
                    null
                },
            )
        }
    val replies = remember(messages) { messages.filter(ChatMessage::isUnreadCandidate) }
    LaunchedEffect(resume, loading, historySettled, explicitDestination, replies, hasOlder, loadingOlder) {
        if (resume.openingResolved || loading || loadingOlder || replies.isEmpty()) return@LaunchedEffect
        if (explicitDestination) {
            resume.openingResolved = true
            return@LaunchedEffect
        }
        val cursor = resume.openingCursor
        val covers = cursor != null && reachesCursor(messages, cursor, hasOlder)
        val firstUnread =
            cursor?.let { read -> replies.firstOrNull { reply -> reply.knownRowId?.let { it > read } == true } }
        val step =
            openingStep(
                unreadFound = firstUnread != null,
                coversCursor = covers,
                historySettled = historySettled,
                canLoadOlder = cursor != null && resume.olderRequests < MAX_RESUME_PAGES,
            )
        when (step) {
            OpeningStep.WAIT -> {
                return@LaunchedEffect
            }

            OpeningStep.LOAD_OLDER -> {
                resume.olderRequests++
                if (loadOlder()) return@LaunchedEffect
            }

            OpeningStep.RESOLVE -> {
                if (covers && firstUnread != null) {
                    resume.dividerId = firstUnread.id
                    resume.jumpId = firstUnread.id
                    scrollController.pauseFollowing()
                }
            }
        }
        resume.openingResolved = true
    }

    // Issue #1642: a turn that ends while the reader is at the newest reply leaves no Done/Failed mark.
    LaunchedEffect(resume, canRead, loading, owner) {
        if (scope == null || sessionId == null || !canRead || loading) return@LaunchedEffect
        val attentionKey = sessionAttentionScopeKey(scope)
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            try {
                snapshotFlow {
                    resume.jumpId == null &&
                        listState.layoutInfo.visibleItemsInfo.isNotEmpty() &&
                        listState.isAtBottom()
                }.collect { atBottom ->
                    SessionAttentionStore.setViewing(attentionKey, sessionId.takeIf { atBottom })
                }
            } finally {
                SessionAttentionStore.setViewing(null, null)
            }
        }
    }

    LaunchedEffect(resume, replies, canRead, loading, hasOlder, explicitDestination, owner) {
        if (scope == null || sessionId == null || !canRead || loading || replies.isEmpty()) return@LaunchedEffect
        val byId = replies.associateBy { it.id }
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            snapshotFlow {
                if (!resume.openingResolved || resume.jumpId != null || resume.isStopped) {
                    emptyList()
                } else {
                    ChatReadObserver.findVisibleAssistantMessages(listState.layoutInfo, byId)
                }
            }.collect { visible ->
                if (visible.isEmpty() || AuthManager.currentDataScope() != scope) return@collect
                resume.seen.addAll(visible.map { it.id })
                val latest = replies.last()
                val cursor = resume.readThrough
                val next =
                    when {
                        cursor < 0 && !explicitDestination && latest.id in resume.seen -> latest.knownRowId

                        cursor >= 0 &&
                            reachesCursor(
                                messages,
                                cursor,
                                hasOlder,
                            )
                        -> readThroughVisibleReplies(replies, cursor, resume.seen)

                        else -> null
                    }
                if (next != null && next > cursor) {
                    resume.readThrough = next
                    ChatReadCursorStore.save(scope, sessionId, next)
                    resume.seen.removeAll { byId[it]?.knownRowId?.let { row -> row <= next } == true }
                }
                if (latest.knownRowId == resume.readThrough && visible.any { it.id == latest.id }) {
                    ChatReadCursorStore.setCaughtUp(scope, sessionId, System.currentTimeMillis() / 1000.0)
                    sessionAttentionScopeKey(scope)?.let { SessionAttentionStore.clear(it, sessionId) }
                }
            }
        }
    }
    return resume
}

private const val MAX_RESUME_PAGES = 2
