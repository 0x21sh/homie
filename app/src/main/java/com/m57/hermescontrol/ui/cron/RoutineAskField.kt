package com.m57.hermescontrol.ui.cron

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import com.m57.hermescontrol.R
import com.m57.hermescontrol.theme.LocalSpacing
import com.m57.hermescontrol.ui.common.HermesIconButton

/** Enter sends, Shift+Enter stays a newline for the multiline field. */
internal fun routineAskHandlesEnter(
    key: Key,
    type: KeyEventType,
    shiftPressed: Boolean,
): Boolean = key == Key.Enter && type == KeyEventType.KeyDown && !shiftPressed

/**
 * One-sentence routine entry above the routines list (issue #199).
 * Stateless so empty/loading/list states and previews share the same field.
 */
@Composable
internal fun RoutineAskField(
    value: String,
    onValueChange: (String) -> Unit,
    onSubmit: () -> Unit,
    blocked: Boolean,
    submitting: Boolean,
    showExamples: Boolean,
    botNote: String?,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalSpacing.current
    val sendLabel = stringResource(R.string.routine_ask_send_desc)
    val examples =
        listOf(
            stringResource(R.string.routine_ask_example_1),
            stringResource(R.string.routine_ask_example_2),
            stringResource(R.string.routine_ask_example_3),
        )
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.md, vertical = spacing.sm),
        verticalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            enabled = !submitting,
            placeholder = { Text(stringResource(R.string.routine_ask_placeholder)) },
            trailingIcon =
                if (value.isNotBlank()) {
                    {
                        HermesIconButton(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            label = sendLabel,
                            onClick = onSubmit,
                            enabled = !submitting,
                        )
                    }
                } else {
                    null
                },
            keyboardOptions =
                KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Send,
                ),
            keyboardActions = KeyboardActions(onSend = { onSubmit() }),
            minLines = 1,
            maxLines = 4,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .testTag("routine_ask_field")
                    .onPreviewKeyEvent { event ->
                        val submit = routineAskHandlesEnter(event.key, event.type, event.isShiftPressed)
                        if (submit) onSubmit()
                        if (event.key == Key.Enter && !event.isShiftPressed) {
                            true
                        } else {
                            false
                        }
                    },
        )
        if (blocked) {
            Text(
                text = stringResource(R.string.routine_ask_blocked),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        if (botNote != null) {
            Text(
                text = botNote,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (showExamples) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                verticalArrangement = Arrangement.spacedBy(spacing.xs),
            ) {
                examples.forEach { example ->
                    SuggestionChip(
                        onClick = { onValueChange(example) },
                        label = { Text(example) },
                    )
                }
            }
        }
    }
}
