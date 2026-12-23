package com.m57.hermescontrol.ui.model

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.local.AgentDisplayName
import com.m57.hermescontrol.data.local.AuthManager
import com.m57.hermescontrol.profilelock.ProfileLock
import com.m57.hermescontrol.ui.common.BotAvatar
import com.m57.hermescontrol.ui.common.ExpressiveCircularProgressIndicator
import com.m57.hermescontrol.ui.profiles.AgentSwitcherMenu
import com.m57.hermescontrol.ui.profiles.AgentSwitcherViewModel

/**
 * Fork (homie): "Einstellungen für: <Bot> ▾" row in the model settings header, so the
 * profile the settings apply to is visible and switchable. Switching is the app-wide
 * profile switch (same flow as the drawer header); the screen reloads on dataScope.
 */
@Composable
internal fun ModelProfileSelector(
    modifier: Modifier = Modifier,
    switcherViewModel: AgentSwitcherViewModel = viewModel(),
) {
    val context = LocalContext.current
    val dataScope by AuthManager.dataScopeFlow.collectAsStateWithLifecycle()
    val token by AuthManager.tokenFlow.collectAsStateWithLifecycle()
    val lockState by ProfileLock.state.collectAsStateWithLifecycle()
    val agentName by AgentDisplayName.current.collectAsStateWithLifecycle()
    val profiles by switcherViewModel.agentProfiles.collectAsStateWithLifecycle()
    val loading by switcherViewModel.agentSwitchLoading.collectAsStateWithLifecycle()
    val switchError by switcherViewModel.switchError.collectAsStateWithLifecycle()
    var expanded by remember { mutableStateOf(false) }
    val hasToken = !token.isNullOrBlank()
    val canSwitch = hasToken && !lockState.locked
    val activeId = dataScope?.activeProfileId ?: AuthManager.DEFAULT_PROFILE_ID

    LaunchedEffect(dataScope) {
        if (hasToken) switcherViewModel.loadAgents()
    }
    LaunchedEffect(switchError) {
        switchError?.let {
            Toast.makeText(context, it, Toast.LENGTH_LONG).show()
            switcherViewModel.clearSwitchError()
        }
    }
    val avatar =
        remember(profiles, activeId) {
            profiles.firstOrNull { it.name == activeId }?.displayAvatarMeta?.copy(shape = "circle")
        }
    val switchLabel = stringResource(R.string.agent_switcher_label)

    Box(modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable(enabled = canSwitch, onClickLabel = switchLabel) {
                        expanded = true
                        if (profiles.isEmpty()) switcherViewModel.loadAgents()
                    }.padding(horizontal = 16.dp, vertical = 6.dp)
                    .testTag("model_profile_selector"),
        ) {
            Text(
                text = stringResource(R.string.model_settings_for),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.width(8.dp))
            BotAvatar(
                name = agentName,
                avatar = avatar,
                size = 28.dp,
                showPresence = false,
                contentDescription = null,
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = agentName,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false).testTag("model_profile_name"),
            )
            if (canSwitch) {
                Spacer(Modifier.width(4.dp))
                if (loading) {
                    ExpressiveCircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Icon(
                        imageVector = Icons.Filled.KeyboardArrowDown,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
        AgentSwitcherMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            profiles = profiles,
            activeProfileId = activeId,
            connectionProfileId = dataScope?.connectionProfileId,
            onSelect = { name ->
                expanded = false
                switcherViewModel.onAgentSelected(name)
            },
        )
    }
}
