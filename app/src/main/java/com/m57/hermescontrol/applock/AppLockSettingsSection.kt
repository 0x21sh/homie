package com.m57.hermescontrol.applock

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.m57.hermescontrol.R
import com.m57.hermescontrol.applock.DropdownMenu
import com.m57.hermescontrol.ui.common.GroupedCardDefaults
import com.m57.hermescontrol.ui.settings.components.SettingsSegmentedCard
import com.m57.hermescontrol.ui.settings.components.SettingsSegmentedSwitchItem
import com.m57.hermescontrol.ui.settings.components.SettingsTonalBlock
import com.m57.hermescontrol.ui.common.HapticDropdownMenuItem as DropdownMenuItem

@Composable
internal fun AppLockSettingsSection() {
    val controller = LocalAppLockController.current ?: return
    val session = controller.session
    val enabled = session.policy.enabled
    val busy = session.pendingAuth != null || session.credentialRequest != null
    val fingerprintAvailable = session.fingerprintAvailability == FingerprintAvailability.AVAILABLE
    val fingerprintHint =
        when (session.fingerprintAvailability) {
            FingerprintAvailability.AVAILABLE -> R.string.app_lock_fingerprint_description
            FingerprintAvailability.NOT_ENROLLED -> R.string.app_lock_fingerprint_not_enrolled
            FingerprintAvailability.UNSUPPORTED -> R.string.app_lock_fingerprint_unsupported
        }
    // Fork (homie): design variant C, one tonal card with hairline-separated rows.
    SettingsTonalBlock {
        SettingsSegmentedSwitchItem(
            title = stringResource(R.string.app_lock_title),
            subtitle = stringResource(R.string.app_lock_description),
            checked = enabled,
            onCheckedChange = { checked ->
                controller.authenticate(if (checked) AppLockAuthAction.ENABLE else AppLockAuthAction.DISABLE)
            },
            index = 0,
            count = 3,
            enabled = !busy,
        )
        SettingsSegmentedSwitchItem(
            title = stringResource(R.string.app_lock_fingerprint_title),
            subtitle = stringResource(fingerprintHint),
            checked = session.usesFingerprint,
            onCheckedChange = session::changeFingerprintUnlock,
            index = 1,
            count = 3,
            enabled = fingerprintAvailable && !busy && !session.policy.blocked,
        )
        TimeoutRow(session = session, enabled = enabled && !busy)
    }
    Text(
        text = stringResource(R.string.app_lock_notifications),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 4.dp),
    )
    session.error?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
}

@Composable
private fun TimeoutRow(
    session: AppLockSession,
    enabled: Boolean,
) {
    var showTimeouts by remember { mutableStateOf(false) }
    val timeoutLabels =
        listOf(
            R.string.app_lock_immediately,
            R.string.app_lock_30_seconds,
            R.string.app_lock_1_minute,
            R.string.app_lock_5_minutes,
        )
    val index = AppLockPolicy.TIMEOUTS.indexOf(session.policy.timeoutMs).coerceAtLeast(0)
    SettingsSegmentedCard(index = 2, count = 3, contentPadding = PaddingValues(0.dp)) {
        Text(
            text = stringResource(R.string.app_lock_timeout, stringResource(timeoutLabels[index])),
            style = MaterialTheme.typography.bodyLarge,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clickable(enabled = enabled, role = Role.Button) { showTimeouts = true }
                    .alpha(if (enabled) 1f else GroupedCardDefaults.DISABLED_ALPHA)
                    .padding(16.dp),
        )
        DropdownMenu(expanded = showTimeouts, onDismissRequest = { showTimeouts = false }) {
            AppLockPolicy.TIMEOUTS.forEachIndexed { timeoutIndex, timeout ->
                DropdownMenuItem(
                    text = { Text(stringResource(timeoutLabels[timeoutIndex])) },
                    onClick = {
                        showTimeouts = false
                        session.changeTimeout(timeout)
                    },
                )
            }
        }
    }
}
