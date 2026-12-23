package com.m57.hermescontrol.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.m57.hermescontrol.R
import com.m57.hermescontrol.applock.ModalBottomSheet
import com.m57.hermescontrol.data.model.BotAvatarMeta
import com.m57.hermescontrol.data.model.BotIcon
import com.m57.hermescontrol.data.model.ProfileInfo

/** Fork (homie): size of the round "new message" button, matching the apps button beside the search. */
internal val HomeNewMessageButtonSize = 48.dp

/**
 * Fork (homie): round pencil button right of the home search field. Opens the bot picker;
 * hidden by the caller when there is no bot to write to.
 */
@Composable
internal fun HomeNewMessageButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = stringResource(R.string.home_new_message)
    Box(
        modifier =
            modifier
                .size(HomeNewMessageButtonSize)
                .shadow(3.dp, CircleShape)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .clickable(role = Role.Button, onClickLabel = label, onClick = onClick)
                .semantics { contentDescription = label }
                .testTag("home_new_message"),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Filled.Edit,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
        )
    }
}

/**
 * Fork (homie): compact bot picker behind [HomeNewMessageButton]. One tap on a bot is the whole
 * choice: the sheet closes and [onPick] opens that bot's chat ready to type. No check, no OK.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HomeNewMessageSheet(
    profiles: List<ProfileInfo>,
    avatarFor: (ProfileInfo) -> BotAvatarMeta?,
    iconFor: (ProfileInfo) -> BotIcon?,
    onPick: (ProfileInfo) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth().testTag("home_new_message_sheet"),
            contentPadding =
                androidx.compose.foundation.layout
                    .PaddingValues(start = 12.dp, end = 12.dp, bottom = 24.dp),
        ) {
            item {
                Text(
                    text = stringResource(R.string.home_new_message),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp).semantics { heading() },
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            items(profiles, key = { it.name }) { profile ->
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .clickable(role = Role.Button) { onPick(profile) }
                            .padding(vertical = 4.dp)
                            .testTag("home_new_message_bot_${profile.name}"),
                    // Avatar and name sit as one centred group; long names ellipsize instead of pushing it.
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Same avatar as the home rows, scaled down: the 88dp slot draws a 52dp circle.
                    Box(Modifier.size(HomeNewMessageAvatarSlot), contentAlignment = Alignment.Center) {
                        Box(Modifier.requiredSize(HomeBotRowAvatarSlot).scale(HomeNewMessageAvatarScale)) {
                            HomeBotAvatar(
                                profile = profile,
                                avatar = avatarFor(profile),
                                mobileIcon = iconFor(profile),
                                motion = null,
                            )
                        }
                    }
                    Text(
                        text = profile.effectiveTitle,
                        modifier = Modifier.weight(1f, fill = false).padding(start = 8.dp, end = 4.dp),
                        color = MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

private const val HomeNewMessageAvatarScale = 0.75f
private val HomeNewMessageAvatarSlot = 48.dp
