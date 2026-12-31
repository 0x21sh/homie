package com.m57.hermescontrol.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.m57.hermescontrol.R
import com.m57.hermescontrol.ui.common.TonalDefaults

/** Everything the centred hero shows; the visible status line is already resolved to text. */
internal data class HomeHeroState(
    val title: String,
    val isWorking: Boolean,
    val waitingChats: Int,
    val unreadChats: Int,
    val statusText: String,
)

/** Row values of one bot; the avatar and the context sheet are composed by the caller. */
internal data class HomeBotRowState(
    val title: String,
    val preview: String,
    val clock: String,
    val isWorking: Boolean,
    val waitingChats: Int,
    val unreadChats: Int,
)

/**
 * Exactly one status indicator per row: a blue count while the bot waits on you (approval or
 * question), otherwise a single blue dot for unread chats. Never both.
 */
@Composable
internal fun HomeStatusIndicator(
    waiting: Int,
    unreadChats: Int,
    modifier: Modifier = Modifier,
    dotSize: Dp = 8.dp,
) {
    when {
        waiting > 0 -> HomeWaitingCount(waiting, modifier)
        unreadChats > 0 -> HomeUnreadDot(modifier, dotSize)
    }
}

/** Blue count pill of open approvals/questions on home; deliberately distinct from the unread dot. */
@Composable
internal fun HomeWaitingCount(
    count: Int,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier =
            modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(scheme.primary)
                .testTag("home_waiting_count"),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = if (count > MAX_HOME_WAITING_COUNT) "$MAX_HOME_WAITING_COUNT+" else count.toString(),
            style = TonalDefaults.Meta,
            color = scheme.onPrimary,
            maxLines = 1,
        )
    }
}

/** One calm accent dot for unread chats, no number. */
@Composable
internal fun HomeUnreadDot(
    modifier: Modifier = Modifier,
    size: Dp = 8.dp,
) {
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary)
            .testTag("home_unread_dot"),
    )
}

private const val MAX_HOME_WAITING_COUNT = 99

/**
 * The hero's quiet status text, resolved from the live state. Working is not a text state: the
 * work ring on the avatar carries it, the screenreader status comes from `stateDescription`.
 */
@Composable
internal fun homeHeroStatusText(
    waitingChats: Int,
    unreadChats: Int,
    description: String?,
): String =
    when {
        waitingChats > 0 -> stringResource(R.string.bots_status_waiting)
        unreadChats > 0 -> pluralStringResource(R.plurals.home_status_unread_chats, unreadChats, unreadChats)
        else -> description.orEmpty()
    }
