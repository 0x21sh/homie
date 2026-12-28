package com.m57.hermescontrol.ui.chat.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.model.PromptCacheMiss

/** Prompt-cache misses of this chat, subagents included. Nothing is shown until one was counted. */
@Composable
internal fun PromptCacheMissRows(miss: PromptCacheMiss?) {
    miss ?: return
    val surprises = miss.surprises + (miss.children?.surprises ?: 0L)
    val expected = miss.expected + (miss.children?.expected ?: 0L)
    if (surprises + expected == 0L) return

    ContextRow(label = stringResource(R.string.prompt_cache_stat_unexpected), value = surprises, isCount = true)
    ContextRow(label = stringResource(R.string.prompt_cache_stat_expected), value = expected, isCount = true)
    (miss.last ?: miss.children?.last)?.let { last ->
        ContextRow(
            label = stringResource(R.string.prompt_cache_last_miss_label),
            value = causeRes(last.cause)?.let { stringResource(it) } ?: last.cause,
        )
    }
}

/** A cause this build does not know keeps the gateway's own word. */
private fun causeRes(cause: String): Int? =
    when (cause) {
        "compaction" -> R.string.prompt_cache_cause_compaction
        "route_change" -> R.string.prompt_cache_cause_route_change
        "new_session" -> R.string.prompt_cache_cause_new_session
        "tools_changed" -> R.string.prompt_cache_cause_tools_changed
        "system_changed" -> R.string.prompt_cache_cause_system_changed
        "history_changed" -> R.string.prompt_cache_cause_history_changed
        "effort_changed" -> R.string.prompt_cache_cause_effort_changed
        "thinking_changed" -> R.string.prompt_cache_cause_thinking_changed
        "expired" -> R.string.prompt_cache_cause_expired
        "upstream_changed" -> R.string.prompt_cache_cause_upstream_changed
        "scope_changed" -> R.string.prompt_cache_cause_scope_changed
        "unexplained" -> R.string.prompt_cache_cause_unexplained
        else -> null
    }
