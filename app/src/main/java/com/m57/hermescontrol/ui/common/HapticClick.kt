package com.m57.hermescontrol.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.m57.hermescontrol.data.local.AuthManager

/**
 * Returns a function that plays a short, crisp click via Compose's [LocalHapticFeedback],
 * honoring both the system touch-feedback setting and the in-app toggle in Settings → General.
 */
@Composable
fun rememberHapticClick(): () -> Unit {
    val haptic = LocalHapticFeedback.current
    val enabled by AuthManager.hapticFeedbackEnabledFlow.collectAsStateWithLifecycle()
    return remember(haptic, enabled) {
        {
            if (enabled) {
                haptic.performHapticFeedback(HapticFeedbackType.ContextClick)
            }
        }
    }
}
