package com.m57.hermescontrol.ui.chat.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.m57.hermescontrol.R
import com.m57.hermescontrol.ui.chat.SideChatTab
import com.m57.hermescontrol.ui.chat.SideChatsUi
import com.m57.hermescontrol.ui.common.TonalDefaults

/**
 * Fork (homie): tab strip under the bot chat's app bar — "Haupt" plus the branch sessions of
 * this chat plus "+ Neu". Tapping a chip switches sessions, long-pressing a side chat removes it.
 */
@Composable
internal fun SideChatTabStrip(
    tabs: SideChatsUi,
    currentSessionId: String?,
    canCreate: Boolean,
    onSelect: (String) -> Unit,
    onNew: () -> Unit,
    onRemove: (SideChatTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val rootId = tabs.rootSessionId ?: return
    val sideChatIds = tabs.sideChats.mapTo(HashSet()) { it.id }
    val mainSelected = currentSessionId == rootId || currentSessionId !in sideChatIds
    val removeLabel = stringResource(R.string.chat_side_chat_remove)
    Row(
        modifier =
            modifier
                .heightIn(min = 40.dp)
                .background(MaterialTheme.colorScheme.background)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SideChatChip(
            label = stringResource(R.string.chat_side_chat_main),
            selected = mainSelected,
            onClick = { onSelect(rootId) },
            modifier = Modifier.testTag("side_chat_tab_main"),
        )
        tabs.sideChats.forEach { tab ->
            SideChatChip(
                label = tab.title,
                selected = tab.id == currentSessionId,
                onClick = { onSelect(tab.id) },
                onLongClick = { onRemove(tab) },
                onLongClickLabel = removeLabel,
                modifier = Modifier.testTag("side_chat_tab_${tab.id}"),
            )
        }
        if (!tabs.isFull) {
            SideChatChip(
                label = stringResource(R.string.chat_side_chat_new),
                selected = false,
                onClick = onNew,
                enabled = canCreate && !tabs.isCreating,
                modifier = Modifier.testTag("side_chat_tab_new"),
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SideChatChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onLongClick: (() -> Unit)? = null,
    onLongClickLabel: String? = null,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier =
            modifier
                .heightIn(min = 32.dp)
                .widthIn(max = 148.dp)
                .clip(TonalDefaults.ChipShape)
                .then(
                    if (selected) {
                        Modifier.background(scheme.primaryContainer)
                    } else {
                        Modifier.border(TonalDefaults.Hairline, scheme.outline, TonalDefaults.ChipShape)
                    },
                ).combinedClickable(
                    enabled = enabled,
                    role = Role.Tab,
                    onLongClickLabel = onLongClickLabel,
                    onLongClick = onLongClick,
                    onClick = onClick,
                ).semantics { this.selected = selected }
                .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color =
                when {
                    !enabled -> scheme.onSurfaceVariant.copy(alpha = 0.6f)
                    selected -> scheme.onPrimaryContainer
                    else -> scheme.onSurfaceVariant
                },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
