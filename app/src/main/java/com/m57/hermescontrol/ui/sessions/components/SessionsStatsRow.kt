package com.m57.hermescontrol.ui.sessions.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.m57.hermescontrol.R
import com.m57.hermescontrol.theme.HermesStatusColors
import com.m57.hermescontrol.theme.Spacing
import com.m57.hermescontrol.ui.sessions.HistorySection
import com.m57.hermescontrol.ui.sessions.formatCompactCount
import com.m57.hermescontrol.ui.common.ExpressiveTextButton as TextButton

/**
 * Fork (homie): one quiet summary line ("128 chats · 3.4k messages loaded") instead of two
 * stat tiles, with Prune as a text action on the same line.
 */
@Composable
fun SessionsStatsRow(
    total: Int,
    loadedMessageCount: Int,
    section: HistorySection,
    spacing: Spacing,
    statusColors: HermesStatusColors,
    onPruneClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(start = spacing.md + 4.dp, end = spacing.sm)
                .testTag("sessions_summary_row"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text =
                stringResource(
                    R.string.sessions_summary_line,
                    formatCompactCount(total),
                    formatCompactCount(loadedMessageCount),
                ),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (section == HistorySection.CONVERSATIONS) {
            TextButton(
                onClick = onPruneClick,
                contentPadding = PaddingValues(horizontal = spacing.md, vertical = 8.dp),
                colors = ButtonDefaults.textButtonColors(contentColor = statusColors.warning),
                modifier = Modifier.testTag("sessions_action_prune"),
            ) {
                Icon(imageVector = Icons.Filled.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(spacing.xs))
                Text(stringResource(R.string.sessions_action_prune))
            }
        }
    }
}
