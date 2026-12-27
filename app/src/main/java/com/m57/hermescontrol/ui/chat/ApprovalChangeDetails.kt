package com.m57.hermescontrol.ui.chat

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.m57.hermescontrol.R
import com.m57.hermescontrol.ui.chat.components.DiffViewCard

/** Fork (homie): the "optional" hint of a suggested job and the change of a file write on an approval card. */
@Composable
internal fun ApprovalChangeDetails(info: ApprovalInfo) {
    if (info.optional) {
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.homie_approval_optional_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.testTag("approval_optional_hint"),
        )
    }
    val change = info.fileDiff ?: return
    Spacer(Modifier.height(8.dp))
    // The full target stays readable: the card title takes the shorter path of the diff header.
    Text(
        text = change.path,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.fillMaxWidth().testTag("approval_diff_path"),
    )
    Spacer(Modifier.height(4.dp))
    DiffViewCard(diffText = change.diff, filePath = change.path)
    if (change.partial) {
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.homie_approval_diff_partial),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.testTag("approval_diff_partial"),
        )
    }
}
