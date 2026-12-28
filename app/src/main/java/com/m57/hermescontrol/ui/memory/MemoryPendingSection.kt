package com.m57.hermescontrol.ui.memory

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.m57.hermescontrol.R
import com.m57.hermescontrol.applock.AlertDialog
import com.m57.hermescontrol.data.model.PendingMemoryItem
import com.m57.hermescontrol.ui.common.PillTone
import com.m57.hermescontrol.ui.common.StatusPill
import com.m57.hermescontrol.ui.common.TonalCard
import com.m57.hermescontrol.ui.common.TonalSectionLabel
import com.m57.hermescontrol.ui.common.ExpressiveTextButton as TextButton

/** Held-back memory writes, each to approve or discard. Empty and without a message it draws nothing. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MemoryPendingSection(
    items: List<PendingMemoryItem>,
    error: String?,
    goneCount: Int,
    reviewCount: Int,
    enabled: Boolean,
    onReview: (MemoryReview, String) -> Unit,
    onReviewAll: (MemoryReview, List<String>) -> Unit,
) {
    if (items.isEmpty() && error == null && goneCount == 0) return
    // The ids on screen when the dialog opened; a reload behind it must not widen the discard.
    var discardAll by remember { mutableStateOf<List<String>?>(null) }

    discardAll?.let { ids ->
        AlertDialog(
            onDismissRequest = { discardAll = null },
            title = { Text(stringResource(R.string.memory_pending_discard_all_title)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        discardAll = null
                        onReviewAll(MemoryReview.DISCARD, ids)
                    },
                    modifier = Modifier.testTag("memory_pending_discard_all_confirm"),
                ) {
                    Text(
                        stringResource(R.string.memory_pending_discard_all),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { discardAll = null }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }

    Column(
        modifier = Modifier.fillMaxWidth().testTag("memory_pending_section"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        TonalSectionLabel(stringResource(R.string.memory_pending_title))
        val messages =
            listOfNotNull(
                error,
                goneCount.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.memory_pending_gone, it, it) },
            )
        if (messages.isNotEmpty()) {
            // The tapped card can be far below, so each answered review scrolls to its message.
            val message = remember { BringIntoViewRequester() }
            LaunchedEffect(reviewCount, messages) {
                withFrameNanos {} // A message that just appeared has no position yet.
                message.bringIntoView()
            }
            Text(
                text = messages.joinToString("\n"),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.bringIntoViewRequester(message).testTag("memory_pending_error"),
            )
        }
        if (items.size > 1) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            ) {
                TextButton(
                    onClick = { discardAll = items.map { it.id } },
                    enabled = enabled,
                    modifier = Modifier.testTag("memory_pending_discard_all"),
                ) { Text(stringResource(R.string.memory_pending_discard_all)) }
                TextButton(
                    onClick = { onReviewAll(MemoryReview.APPROVE, items.map { it.id }) },
                    enabled = enabled,
                    modifier = Modifier.testTag("memory_pending_approve_all"),
                ) { Text(stringResource(R.string.memory_pending_approve_all)) }
            }
        }
        items.forEach { item ->
            key(item.id) { PendingMemoryCard(item, enabled, onReview) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PendingMemoryCard(
    item: PendingMemoryItem,
    enabled: Boolean,
    onReview: (MemoryReview, String) -> Unit,
) {
    TonalCard(modifier = Modifier.testTag("memory_pending_item_${item.id}")) {
        Column(
            modifier = Modifier.padding(start = 16.dp, top = 12.dp, end = 8.dp, bottom = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text =
                        stringResource(
                            if (item.target == "user") R.string.memory_group_user else R.string.memory_group_notes,
                        ),
                    style = MaterialTheme.typography.titleSmall,
                )
                if (item.stale) {
                    StatusPill(stringResource(R.string.memory_pending_stale), tone = PillTone.Attention)
                }
                if (item.unpinned) {
                    StatusPill(stringResource(R.string.memory_pending_unpinned), tone = PillTone.Attention)
                }
            }
            Text(text = item.summary, style = MaterialTheme.typography.bodyMedium)
            item.operations.forEach { operation ->
                operation.before?.takeIf { it.isNotBlank() }?.let { before ->
                    val label =
                        if (operation.after == null) {
                            R.string.memory_pending_removes
                        } else {
                            R.string.memory_pending_before
                        }
                    PendingMemoryText(stringResource(label), before)
                }
                operation.after?.takeIf { it.isNotBlank() }?.let { after ->
                    PendingMemoryText(stringResource(R.string.memory_pending_after), after)
                }
            }
            val hint =
                when {
                    item.unpinned -> R.string.memory_pending_unpinned_hint
                    item.stale -> R.string.memory_pending_stale_hint
                    else -> null
                }
            hint?.let {
                Text(
                    text = stringResource(it),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            ) {
                TextButton(
                    onClick = { onReview(MemoryReview.DISCARD, item.id) },
                    enabled = enabled,
                    modifier = Modifier.testTag("memory_pending_discard_${item.id}"),
                ) { Text(stringResource(R.string.memory_pending_discard)) }
                TextButton(
                    onClick = { onReview(MemoryReview.APPROVE, item.id) },
                    enabled = enabled,
                    modifier = Modifier.testTag("memory_pending_approve_${item.id}"),
                ) { Text(stringResource(R.string.memory_pending_approve)) }
            }
        }
    }
}

@Composable
private fun PendingMemoryText(
    label: String,
    text: String,
) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(text = text, style = MaterialTheme.typography.bodySmall)
    }
}
