package com.m57.hermescontrol.ui.profiles

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.local.AgentDisplayName
import com.m57.hermescontrol.data.model.ProfileInfo
import com.m57.hermescontrol.theme.HermesControlTheme
import com.m57.hermescontrol.ui.common.ActionSheet
import com.m57.hermescontrol.ui.common.BotAvatar
import com.m57.hermescontrol.ui.common.SheetHeader
import com.m57.hermescontrol.ui.common.SheetRow
import com.m57.hermescontrol.ui.common.TonalDivider
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

@Composable
internal fun AgentSwitcherMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    profiles: List<ProfileInfo>,
    activeProfileId: String,
    connectionProfileId: String?,
    onSelect: (String) -> Unit,
    onManageProfiles: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    if (!expanded) return
    val avatars =
        remember(profiles) {
            profiles.associateBy({ it.name }, { it.displayAvatarMeta })
        }
    ActionSheet(onDismiss = onDismissRequest, modifier = modifier.testTag("agent_switcher_sheet")) {
        SheetHeader(title = stringResource(R.string.agent_switcher_label), onClose = onDismissRequest)
        if (profiles.isEmpty()) {
            SheetRow(label = stringResource(R.string.agent_switcher_no_profiles), onClick = {}, enabled = false)
        }
        profiles.forEach { profile ->
            val itemLabel = AgentDisplayName.resolve(connectionProfileId, profile.name)
            val isActive = profile.name == activeProfileId
            SheetRow(
                label = itemLabel,
                supporting =
                    when {
                        itemLabel != profile.name -> "@${profile.name}"
                        profile.effectiveDescription.isNotBlank() -> profile.effectiveDescription
                        else -> null
                    },
                selected = isActive,
                onClick = {
                    onDismissRequest()
                    if (!isActive) onSelect(profile.name)
                },
                leading = {
                    BotAvatar(
                        name = itemLabel,
                        avatar = avatars[profile.name],
                        size = 36.dp,
                        showPresence = false,
                        contentDescription = null,
                        backgroundColor = MaterialTheme.colorScheme.background,
                    )
                },
                modifier = Modifier.testTag("agent_switcher_item_${profile.name}"),
            )
        }
        if (onManageProfiles != null) {
            TonalDivider()
            SheetRow(
                label = stringResource(R.string.nav_drawer_manage_profiles),
                icon = Icons.Filled.AccountCircle,
                onClick = {
                    onDismissRequest()
                    onManageProfiles()
                },
                modifier = Modifier.testTag("agent_switcher_manage_profiles"),
            )
        }
    }
}

private fun previewProfiles(): List<ProfileInfo> =
    listOf(
        ProfileInfo(name = "default"),
        ProfileInfo(
            name = "coder",
            ui_meta =
                mapOf(
                    "hermes-bots" to
                        JsonObject(
                            mapOf(
                                "description" to JsonPrimitive("Writes and reviews code"),
                                "avatar" to
                                    JsonObject(
                                        mapOf(
                                            "shape" to JsonPrimitive("circle"),
                                            "color" to JsonPrimitive("#6C5CE7"),
                                            "icon" to JsonPrimitive("code"),
                                        ),
                                    ),
                            ),
                        ),
                ),
        ),
        ProfileInfo(
            name = "research-agent",
            ui_meta =
                mapOf(
                    "hermes-bots" to
                        JsonObject(
                            mapOf(
                                "description" to JsonPrimitive("Deep research, reading, and long-form synthesis"),
                                "avatar" to
                                    JsonObject(
                                        mapOf(
                                            "shape" to JsonPrimitive("circle"),
                                            "color" to JsonPrimitive("#00A896"),
                                            "icon" to JsonPrimitive("psychology"),
                                        ),
                                    ),
                            ),
                        ),
                ),
        ),
    )

@Composable
private fun AgentSwitcherPreviewBar(initiallyExpanded: Boolean = false) {
    var expanded by remember { mutableStateOf(initiallyExpanded) }
    Surface(color = MaterialTheme.colorScheme.surface) {
        Column(modifier = Modifier.width(272.dp)) {
            Box {
                AgentSwitcherMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false },
                    profiles = previewProfiles(),
                    activeProfileId = "coder",
                    connectionProfileId = null,
                    onSelect = {},
                    onManageProfiles = {},
                )
            }
        }
    }
}

@Preview(name = "Light", widthDp = 360)
@Composable
private fun AgentSwitcherMenuLightPreview() {
    HermesControlTheme {
        AgentSwitcherPreviewBar()
    }
}

@Preview(name = "Dark", widthDp = 360, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun AgentSwitcherMenuDarkPreview() {
    HermesControlTheme {
        AgentSwitcherPreviewBar()
    }
}

@Preview(name = "Expanded light", widthDp = 360, heightDp = 640)
@Composable
private fun AgentSwitcherMenuExpandedLightPreview() {
    HermesControlTheme {
        AgentSwitcherPreviewBar(initiallyExpanded = true)
    }
}

@Preview(name = "Expanded dark", widthDp = 360, heightDp = 640, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun AgentSwitcherMenuExpandedDarkPreview() {
    HermesControlTheme {
        AgentSwitcherPreviewBar(initiallyExpanded = true)
    }
}
