package com.m57.hermescontrol.ui.sessions.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.m57.hermescontrol.R
import com.m57.hermescontrol.theme.parseProjectColor
import com.m57.hermescontrol.ui.common.HermesTooltip
import com.m57.hermescontrol.ui.common.ExpressiveIconButton as IconButton

/** Collapsible History group header: the project's color dot, its name and how many chats it holds. */
@Composable
fun ProjectGroupHeader(
    label: String,
    color: String?,
    count: Int,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    onNewChat: (() -> Unit)? = null,
) {
    val dotColor = remember(color) { parseProjectColor(color) }
    SessionListSectionHeader(
        title = label,
        count = count,
        color = MaterialTheme.colorScheme.onSurface,
        onClick = onToggle,
        modifier = modifier,
        leading =
            dotColor?.let { dot ->
                { Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(dot)) }
            },
        trailing = {
            if (onNewChat != null) {
                HermesTooltip(stringResource(R.string.sessions_project_new_chat, label)) {
                    IconButton(onClick = onNewChat, modifier = Modifier.size(48.dp)) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = stringResource(R.string.sessions_project_new_chat, label),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
            Icon(
                imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                contentDescription =
                    stringResource(
                        if (expanded) {
                            R.string.sessions_project_group_collapse
                        } else {
                            R.string.sessions_project_group_expand
                        },
                        label,
                    ),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(24.dp),
            )
        },
    )
}
