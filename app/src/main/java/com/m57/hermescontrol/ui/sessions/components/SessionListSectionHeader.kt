package com.m57.hermescontrol.ui.sessions.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.m57.hermescontrol.R
import com.m57.hermescontrol.ui.sessions.SessionDayBucket

/** Fork (homie): minimum height of every list section header, so the clickable ones are full touch targets. */
private val SectionHeaderMinHeight = 48.dp

/**
 * Fork (homie): group header of the history list in the settings header style (titleSmall,
 * primary), optionally clickable for collapsible groups. [leading] and [trailing] hold the
 * project dot, pin icon, "+" button or expand chevron.
 */
@Composable
fun SessionListSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    count: Int? = null,
    color: Color = MaterialTheme.colorScheme.primary,
    onClick: (() -> Unit)? = null,
    leading: (@Composable RowScope.() -> Unit)? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = SectionHeaderMinHeight)
                .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
                .padding(start = 4.dp, top = 8.dp, bottom = 4.dp)
                .semantics { heading() },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Start,
    ) {
        if (leading != null) {
            leading()
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall.copy(textDirection = TextDirection.Content),
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        if (count != null) {
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(modifier = Modifier.weight(1f))
        trailing?.invoke(this)
    }
}

/** Fork (homie): label of a day section in the flat history list. */
@Composable
fun sessionDayBucketLabel(bucket: SessionDayBucket): String =
    stringResource(
        when (bucket) {
            SessionDayBucket.TODAY -> R.string.sessions_day_today
            SessionDayBucket.YESTERDAY -> R.string.sessions_day_yesterday
            SessionDayBucket.THIS_WEEK -> R.string.sessions_day_this_week
            SessionDayBucket.THIS_MONTH -> R.string.sessions_day_this_month
            SessionDayBucket.OLDER -> R.string.sessions_day_older
            SessionDayBucket.UNKNOWN -> R.string.sessions_day_unknown
        },
    )
