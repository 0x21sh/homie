package com.m57.hermescontrol.ui.bots

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.m57.hermescontrol.R

/** Replaces the profile colour picker: the accent is one app-wide setting (#146). */
@Composable
internal fun AccentMovedHint() {
    Text(
        text = stringResource(R.string.bots_accent_moved_hint),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.testTag("bot_accent_moved_hint"),
    )
}
