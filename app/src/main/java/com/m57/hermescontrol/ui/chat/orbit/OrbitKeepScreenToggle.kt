package com.m57.hermescontrol.ui.chat.orbit

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.m57.hermescontrol.R
import com.m57.hermescontrol.ui.common.rememberHapticClick

/**
 * Fork (homie): Orbit keep-screen toggle for the live call. On is a solid primary button with a
 * filled sun, off is a transparent button with an outline and an outlined sun, so the two states
 * differ in fill, border and icon shape as well as colour. Exposed as a switch for TalkBack.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun OrbitKeepScreenToggle(
    checked: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val haptic = rememberHapticClick()
    val label = stringResource(R.string.voice_live_keep_screen_on)
    val stateLabel =
        stringResource(
            if (checked) {
                R.string.voice_live_keep_screen_state_on
            } else {
                R.string.voice_live_keep_screen_state_off
            },
        )
    val shape = IconButtonDefaults.filledShape
    Box(
        modifier =
            modifier
                .size(48.dp)
                .clip(shape)
                .then(
                    if (checked) {
                        Modifier.background(scheme.primary)
                    } else {
                        Modifier
                            .background(Color.Transparent)
                            .border(1.5.dp, scheme.outline, shape)
                    },
                ).toggleable(
                    value = checked,
                    role = Role.Switch,
                    onValueChange = {
                        haptic()
                        onToggle()
                    },
                ).semantics {
                    contentDescription = label
                    stateDescription = stateLabel
                }.testTag("voice_live_keep_screen_button"),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector =
                if (checked) {
                    Icons.Filled.LightMode
                } else {
                    Icons.Outlined.LightMode
                },
            contentDescription = null,
            tint =
                if (checked) {
                    scheme.onPrimary
                } else {
                    scheme.onSurfaceVariant
                },
            modifier = Modifier.size(24.dp),
        )
    }
}
