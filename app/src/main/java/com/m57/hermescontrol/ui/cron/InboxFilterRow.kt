package com.m57.hermescontrol.ui.cron

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.m57.hermescontrol.R
import com.m57.hermescontrol.theme.LocalSpacing
import com.m57.hermescontrol.ui.common.CountFilterChip

/** Filter of the Automations inbox tab. */
enum class InboxFilter {
    ALL,
    ACTION,
    CRON,
    FINISHED,
}

@Composable
internal fun InboxFilterRow(
    activeFilter: InboxFilter,
    cronSupported: Boolean,
    onSelectFilter: (InboxFilter) -> Unit,
    actionCount: Int = 0,
    cronCount: Int = 0,
    finishedCount: Int = 0,
) {
    val spacing = LocalSpacing.current
    val filters =
        listOfNotNull(
            Triple(InboxFilter.ALL, R.string.inbox_filter_all, 0),
            Triple(InboxFilter.ACTION, R.string.inbox_filter_action, actionCount),
            Triple(InboxFilter.CRON, R.string.inbox_filter_cron, cronCount).takeIf { cronSupported },
            Triple(InboxFilter.FINISHED, R.string.inbox_filter_finished, finishedCount),
        )
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = spacing.md, vertical = spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        filters.forEach { (filter, label, count) ->
            CountFilterChip(
                label = stringResource(label),
                selected = activeFilter == filter,
                onClick = { onSelectFilter(filter) },
                count = count,
                modifier = Modifier.testTag("inbox_filter_${filter.name.lowercase()}"),
            )
        }
    }
}
