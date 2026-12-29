package com.m57.hermescontrol.ui.chat.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.m57.hermescontrol.R
import com.m57.hermescontrol.ui.common.ExpressiveButton
import com.m57.hermescontrol.ui.common.TonalDefaults
import com.m57.hermescontrol.ui.common.ExpressiveTextButton as TextButton

/**
 * Fork (homie): banner above the transcript that offers to pick up the last live call of this
 * chat within 30 minutes ("Weiter, wo ihr aufgehört habt").
 */
@Composable
fun VoiceCallResumeBanner(
    entry: VoiceCallEntry,
    onResume: () -> Unit,
    onRestart: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .testTag("chat_voice_call_resume_banner"),
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        shape = TonalDefaults.CardShape,
    ) {
        Column(
            modifier = Modifier.padding(start = 14.dp, top = 12.dp, end = 8.dp, bottom = 6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = stringResource(R.string.voice_call_resume_title),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text =
                    stringResource(
                        R.string.voice_call_resume_body,
                        formatVoiceCallDuration(entry.durationSeconds),
                    ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f),
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ExpressiveButton(
                    onClick = onResume,
                    shape = TonalDefaults.ChipShape,
                    modifier = Modifier.testTag("chat_voice_call_resume_continue"),
                ) {
                    Text(stringResource(R.string.voice_call_resume_continue))
                }
                TextButton(
                    onClick = onRestart,
                    modifier = Modifier.testTag("chat_voice_call_resume_restart"),
                ) {
                    Text(stringResource(R.string.voice_call_resume_restart))
                }
            }
        }
    }
}
