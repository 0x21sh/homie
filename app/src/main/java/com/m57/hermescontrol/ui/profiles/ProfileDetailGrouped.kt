package com.m57.hermescontrol.ui.profiles

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.PersonSearch
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.model.ProfileInfo
import com.m57.hermescontrol.ui.common.GroupedCard
import com.m57.hermescontrol.ui.common.GroupedCardDefaults
import com.m57.hermescontrol.ui.common.GroupedCardLabel
import com.m57.hermescontrol.ui.common.GroupedRow
import com.m57.hermescontrol.ui.common.ExpressiveFilledTonalButton as FilledTonalButton

private typealias GroupedRowContent = @Composable () -> Unit

/** Callbacks of the single-profile page; each one is the same action the old card menu fired. */
internal class ProfileDetailActions(
    val onActivate: () -> Unit,
    val onOpenCharacter: () -> Unit,
    val onOpenLearned: () -> Unit,
    val onSetModel: () -> Unit,
    val onEditDescription: () -> Unit,
    val onAutoDescribe: () -> Unit,
    val onRename: () -> Unit,
    val onAgentName: () -> Unit,
    val onLock: () -> Unit,
    val onSetupCommand: () -> Unit,
    val onClone: () -> Unit,
    val onToggleHidden: () -> Unit,
    val onDelete: () -> Unit,
)

/**
 * Fork (homie): the bot's „Profil" page (Bot-Profil → Computer → Profil) in the grouped-card
 * style of the bot profile. Same data and actions as upstream's profile card, regrouped; the
 * dialogs stay in [ProfilesScreen].
 */
@Composable
internal fun ProfileDetailGrouped(
    profile: ProfileInfo,
    isActive: Boolean,
    isHidden: Boolean,
    isShared: Boolean,
    isAutoDescribing: Boolean,
    characterSummary: String?,
    actions: ProfileDetailActions,
) {
    val isDefault = profile.is_default == true
    val none = stringResource(R.string.profile_page_none)
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .testTag("profile_detail_grouped")
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(GroupedCardDefaults.GroupSpacing),
    ) {
        ProfileHeader(profile, isActive, isHidden, isShared, actions.onActivate)

        Section(stringResource(R.string.grouped_general)) {
            GroupedCard(
                rows =
                    listOf<GroupedRowContent>(
                        {
                            GroupedRow(
                                title = stringResource(R.string.profile_page_model),
                                icon = Icons.Outlined.Memory,
                                value = profile.model ?: none,
                                onClick = actions.onSetModel,
                                modifier = Modifier.testTag("profile_detail_model"),
                            )
                        },
                        {
                            GroupedRow(
                                title = stringResource(R.string.profile_page_provider),
                                icon = Icons.Outlined.Cloud,
                                value = profile.provider ?: none,
                                onClick = null,
                            )
                        },
                        {
                            GroupedRow(
                                title = stringResource(R.string.screen_skills),
                                icon = Icons.AutoMirrored.Outlined.MenuBook,
                                value = (profile.skill_count ?: 0).toString(),
                                onClick = null,
                            )
                        },
                    ) +
                        listOfNotNull<GroupedRowContent>(
                            profile.path?.let { path ->
                                {
                                    GroupedRow(
                                        title = stringResource(R.string.profile_page_path),
                                        icon = Icons.Outlined.Folder,
                                        subtitle = path,
                                        onClick = null,
                                    )
                                }
                            },
                        ),
            )
        }

        Section(stringResource(R.string.profile_page_section_behavior)) {
            GroupedCard(
                rows =
                    listOf<GroupedRowContent>(
                        {
                            GroupedRow(
                                title = stringResource(R.string.character_title),
                                icon = Icons.Outlined.Psychology,
                                subtitle = characterSummary,
                                onClick = actions.onOpenCharacter,
                                modifier = Modifier.testTag("profile_detail_character"),
                            )
                        },
                        {
                            GroupedRow(
                                title = stringResource(R.string.profile_page_knows_me),
                                icon = Icons.Outlined.PersonSearch,
                                subtitle = stringResource(R.string.profile_page_coming_later),
                                onClick = {},
                                enabled = false,
                                showChevron = false,
                            )
                        },
                        {
                            GroupedRow(
                                title = stringResource(R.string.profile_page_how_it_works),
                                icon = Icons.Outlined.Tune,
                                subtitle = stringResource(R.string.profile_page_coming_later),
                                onClick = {},
                                enabled = false,
                                showChevron = false,
                            )
                        },
                        {
                            GroupedRow(
                                title = stringResource(R.string.profile_page_learned),
                                icon = Icons.Outlined.School,
                                // Skills and routines pages always show the active bot.
                                subtitle =
                                    stringResource(
                                        if (isActive) {
                                            R.string.profile_page_learned_desc
                                        } else {
                                            R.string.profile_page_learned_inactive
                                        },
                                    ),
                                onClick = actions.onOpenLearned,
                                enabled = isActive,
                                showChevron = isActive,
                                modifier = Modifier.testTag("profile_detail_learned"),
                            )
                        },
                    ),
            )
        }

        Section(stringResource(R.string.profile_page_section_name)) {
            GroupedCard(
                rows =
                    listOfNotNull<GroupedRowContent>(
                        {
                            GroupedRow(
                                title = stringResource(R.string.profiles_action_edit_description),
                                icon = Icons.AutoMirrored.Outlined.Notes,
                                subtitle = profile.description?.takeIf { it.isNotBlank() },
                                onClick = actions.onEditDescription,
                            )
                        },
                        {
                            GroupedRow(
                                title = stringResource(R.string.profiles_action_auto_describe),
                                icon = Icons.Outlined.AutoAwesome,
                                subtitle = stringResource(R.string.profile_page_auto_describe_desc),
                                onClick = actions.onAutoDescribe,
                                enabled = !isAutoDescribing,
                            )
                        },
                        if (isDefault) {
                            null
                        } else {
                            {
                                GroupedRow(
                                    title = stringResource(R.string.profiles_action_rename),
                                    icon = Icons.Outlined.DriveFileRenameOutline,
                                    subtitle = profile.name,
                                    onClick = actions.onRename,
                                )
                            }
                        },
                        {
                            GroupedRow(
                                title = stringResource(R.string.agent_name_menu_item),
                                icon = Icons.Outlined.Badge,
                                subtitle = stringResource(R.string.profile_page_agent_name_desc),
                                onClick = actions.onAgentName,
                                modifier = Modifier.testTag("profiles_action_agent_name"),
                            )
                        },
                    ),
            )
        }

        Section(stringResource(R.string.profile_page_section_manage)) {
            GroupedCard(
                rows =
                    listOfNotNull<GroupedRowContent>(
                        if (isActive) {
                            {
                                GroupedRow(
                                    title = stringResource(R.string.profile_lock_menu_item),
                                    icon = Icons.Outlined.Lock,
                                    onClick = actions.onLock,
                                    modifier = Modifier.testTag("profiles_action_lock"),
                                )
                            }
                        } else {
                            null
                        },
                        {
                            GroupedRow(
                                title = stringResource(R.string.profiles_action_setup_command),
                                icon = Icons.Outlined.Terminal,
                                onClick = actions.onSetupCommand,
                            )
                        },
                        {
                            GroupedRow(
                                title = stringResource(R.string.profiles_action_clone),
                                icon = Icons.Outlined.ContentCopy,
                                onClick = actions.onClone,
                            )
                        },
                        {
                            GroupedRow(
                                title =
                                    stringResource(
                                        if (isHidden) {
                                            R.string.profiles_action_unhide
                                        } else {
                                            R.string.profiles_action_hide
                                        },
                                    ),
                                icon = if (isHidden) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
                                onClick = actions.onToggleHidden,
                                showChevron = false,
                            )
                        },
                    ),
            )
        }

        if (!isDefault) {
            GroupedCard(
                rows =
                    listOf<GroupedRowContent> {
                        GroupedRow(
                            title = stringResource(R.string.action_delete),
                            icon = Icons.Outlined.Delete,
                            onClick = actions.onDelete,
                            danger = true,
                            showChevron = false,
                            modifier = Modifier.testTag("profile_detail_delete"),
                        )
                    },
            )
        }
    }
}

@Composable
private fun ProfileHeader(
    profile: ProfileInfo,
    isActive: Boolean,
    isHidden: Boolean,
    isShared: Boolean,
    onActivate: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = profile.name.replaceFirstChar { it.uppercase() },
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        val isPlaceholder = profile.description.isNullOrBlank()
        Text(
            text =
                if (isPlaceholder) {
                    stringResource(R.string.profiles_description_placeholder)
                } else {
                    profile.description.orEmpty()
                },
            style = MaterialTheme.typography.bodyMedium,
            fontStyle = if (isPlaceholder) FontStyle.Italic else FontStyle.Normal,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        val badges =
            listOfNotNull(
                if (isActive) stringResource(R.string.profiles_content_desc_active) to true else null,
                if (isHidden) stringResource(R.string.profiles_hidden_badge) to false else null,
                if (isShared) stringResource(R.string.profiles_shared_gateway_badge) to false else null,
                if (profile.description_auto == true) {
                    stringResource(R.string.profiles_badge_auto_generated) to false
                } else {
                    null
                },
            )
        if (badges.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                badges.forEach { (label, accent) -> StatusPill(label, accent) }
            }
        }
        if (!isActive) {
            FilledTonalButton(
                onClick = onActivate,
                shape = CircleShape,
                modifier = Modifier.testTag("profile_detail_activate"),
            ) {
                Text(stringResource(R.string.profiles_action_activate))
            }
        }
    }
}

@Composable
private fun StatusPill(
    label: String,
    accent: Boolean,
) {
    Surface(
        shape = CircleShape,
        color =
            if (accent) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor =
            if (accent) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelMedium,
        )
    }
}

@Composable
private fun Section(
    label: String,
    content: @Composable () -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        GroupedCardLabel(label)
        content()
    }
}
