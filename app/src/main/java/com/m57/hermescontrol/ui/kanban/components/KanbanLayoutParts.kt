package com.m57.hermescontrol.ui.kanban.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.m57.hermescontrol.R

/** Localized column name for the well-known statuses; other names fall back to a capitalized raw name. */
@Composable
internal fun kanbanColumnLabel(name: String): String {
    val res =
        when (name.lowercase()) {
            "triage" -> R.string.kanban_column_triage
            "todo" -> R.string.kanban_column_todo
            "scheduled" -> R.string.kanban_column_scheduled
            "ready" -> R.string.kanban_column_ready
            "running" -> R.string.kanban_column_running
            "blocked" -> R.string.kanban_column_blocked
            "review" -> R.string.kanban_column_review
            "done" -> R.string.kanban_column_done
            "archived" -> R.string.kanban_column_archived
            else -> null
        }
    return res?.let { stringResource(it) } ?: name.replaceFirstChar { it.uppercase() }
}
