package com.m57.hermescontrol.ui.chat.fullbleed

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import com.m57.hermescontrol.ui.chat.ChatMessage
import com.m57.hermescontrol.ui.chat.ChatSearchState
import com.m57.hermescontrol.ui.chat.SearchTarget
import com.m57.hermescontrol.ui.chat.components.ChatScrollController
import com.m57.hermescontrol.ui.chat.searchTextFor
import kotlinx.coroutines.flow.first

/** Resolve a search hit against emitted lazy rows, including hoisted reasoning and tool rows. */
@Composable
internal fun ChatSearchScrollEffect(
    searchState: ChatSearchState,
    messages: List<ChatMessage>,
    renderedFirstId: String?,
    turns: List<ChatTurn>,
    expandedToolGroupIds: Set<String>,
    groupReasoningSteps: Boolean,
    listState: LazyListState,
    scrollController: ChatScrollController,
) {
    LaunchedEffect(
        searchState.isActive,
        searchState.currentIndex,
        searchState.matchIndices,
        searchState.matchOffsets,
        searchState.matchTargets,
        searchState.currentMatchId,
        messages,
        renderedFirstId,
        expandedToolGroupIds,
        groupReasoningSteps,
    ) {
        val index = searchState.currentIndex
        if (!searchState.isActive || index !in searchState.matchIndices.indices) return@LaunchedEffect
        val messageIndex = searchState.matchIndices[index]
        val message = messages.getOrNull(messageIndex) ?: return@LaunchedEffect
        // Do not scroll to a different row while a presentation transition is being rescanned.
        if (message.id != searchState.currentMatchId) return@LaunchedEffect
        val target = searchState.matchTargets.getOrNull(index) ?: return@LaunchedEffect
        val match =
            com.m57.hermescontrol.ui.chat.SearchMatch(
                messageIndex = messageIndex,
                contentOffset = searchState.matchOffsets.getOrElse(index) { 0 },
                target = target,
            )
        // A hit in a staged history prefix is retried when the prefix enters layout.
        val keys = fullBleedItemKeys(turns, expandedToolGroupIds, groupReasoningSteps)
        val lazyIndex =
            searchMatchToLazyIndex(turns, messages, match, expandedToolGroupIds, groupReasoningSteps)
                ?: return@LaunchedEffect
        // Search may have just expanded an offscreen group. Wait for the new item provider.
        snapshotFlow { listState.layoutInfo.totalItemsCount }.first { it >= keys.size }
        // The card handles within-step positioning for a grouped hit.
        val offset = if (groupReasoningSteps && target == SearchTarget.REASONING) 0 else match.contentOffset
        scrollController.scrollToSearchMatch(lazyIndex, offset, searchTextFor(message, target).length)
    }
}
