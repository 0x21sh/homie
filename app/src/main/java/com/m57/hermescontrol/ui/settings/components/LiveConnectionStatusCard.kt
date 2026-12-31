package com.m57.hermescontrol.ui.settings.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.ws.ConnectionStatus
import com.m57.hermescontrol.theme.LocalHermesStatusColors
import com.m57.hermescontrol.ui.common.ExpressiveTextButton
import com.m57.hermescontrol.ui.common.TonalDefaults

/** Fork (homie): only a fully established live socket counts as active. */
internal fun isLiveConnectionActive(status: ConnectionStatus): Boolean = status == ConnectionStatus.CONNECTED

/**
 * Fork (homie): status block at the top of the notifications settings page. Shows at a glance
 * whether live notifications can arrive right now and offers a direct reconnect while offline.
 */
@Composable
internal fun LiveConnectionStatusBlock(
    connected: Boolean,
    onReconnect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val statusColors = LocalHermesStatusColors.current
    val dotColor = if (connected) statusColors.success else statusColors.warning
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = TonalDefaults.CardShape,
            color = MaterialTheme.colorScheme.surfaceContainer,
            contentColor = MaterialTheme.colorScheme.onSurface,
            border = BorderStroke(TonalDefaults.Hairline, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(Modifier.size(10.dp).background(dotColor, CircleShape))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text =
                            stringResource(
                                if (connected) {
                                    R.string.settings_notifications_live_connection_active_title
                                } else {
                                    R.string.settings_notifications_live_connection_disconnected_title
                                },
                            ),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text =
                            stringResource(
                                if (connected) {
                                    R.string.settings_notifications_live_connection_active_desc
                                } else {
                                    R.string.settings_notifications_live_connection_disconnected_desc
                                },
                            ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (!connected) {
                    ExpressiveTextButton(onClick = onReconnect) {
                        Text(stringResource(R.string.settings_notifications_live_connection_reconnect))
                    }
                }
            }
        }
        if (!connected) {
            Text(
                text = stringResource(R.string.settings_notifications_live_connection_disconnected_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
