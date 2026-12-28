package com.m57.hermescontrol.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.ws.ConnectionStatus
import com.m57.hermescontrol.ui.common.ExpressiveTextButton
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** How long home stays quiet while the connection is set up after a start, a return or a drop. */
internal const val HOME_CONNECTION_GRACE_MS = 10_000L

/**
 * Fork (homie): false while the app is only just (re)connecting, so home shows no error for it.
 * The wait starts over whenever the app comes to the foreground and whenever [connected] changes.
 */
@Composable
internal fun rememberHomeErrorsVisible(connected: Boolean): Boolean {
    val scope = rememberCoroutineScope()
    var visible by remember(connected) { mutableStateOf(false) }
    LifecycleStartEffect(connected) {
        val wait =
            scope.launch {
                delay(HOME_CONNECTION_GRACE_MS)
                visible = true
            }
        onStopOrDispose {
            wait.cancel()
            // Reset on the way out: the first frame after returning must already be quiet.
            visible = false
        }
    }
    return visible
}

/** Fork (homie): a connection that stays down, told in plain words and without error colours. */
@Composable
internal fun HomeConnectionNotice(
    status: ConnectionStatus,
    onReconnect: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = 4.dp,
                    vertical = 8.dp,
                ).testTag("home_connection_notice"),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text =
                stringResource(
                    when (status) {
                        ConnectionStatus.CONNECTING -> R.string.chat_status_connecting
                        ConnectionStatus.RECONNECTING -> R.string.chat_status_reconnecting
                        ConnectionStatus.NO_NETWORK -> R.string.chat_status_no_network
                        ConnectionStatus.AUTH_EXPIRED -> R.string.chat_status_auth_expired
                        else -> R.string.chat_status_disconnected
                    },
                ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        // The other states retry by themselves or need a new sign-in.
        if (status == ConnectionStatus.DISCONNECTED || status == ConnectionStatus.NO_NETWORK) {
            ExpressiveTextButton(onClick = onReconnect) { Text(stringResource(R.string.chat_action_reconnect)) }
        }
    }
}
