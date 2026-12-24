package com.m57.hermescontrol.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.m57.hermescontrol.R
import com.m57.hermescontrol.applock.ModalBottomSheet
import com.m57.hermescontrol.data.model.BotAvatarMeta
import com.m57.hermescontrol.data.model.BotIcon
import com.m57.hermescontrol.data.model.ProfileInfo
import com.m57.hermescontrol.ui.common.SheetHeader
import com.m57.hermescontrol.ui.common.SheetRow

/** Fork (homie): the tonal "new message" button, as tall as the apps button beside the search. */
internal val HomeNewMessageButtonSize = 48.dp
private val HomeNewMessageButtonShape = RoundedCornerShape(14.dp)

/**
 * Fork (homie): tonal pencil button right of the home search field. Opens the bot picker;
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
                .clip(HomeNewMessageButtonShape)
                .background(MaterialTheme.colorScheme.primaryContainer)
                .clickable(role = Role.Button, onClickLabel = label, onClick = onClick)
                .semantics { contentDescription = label }
                .testTag("home_new_message"),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Filled.Edit,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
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
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        SheetHeader(title = stringResource(R.string.home_new_message), onClose = onDismiss)
        LazyColumn(
            modifier = Modifier.fillMaxWidth().testTag("home_new_message_sheet"),
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            items(profiles, key = { it.name }) { profile ->
                SheetRow(
                    label = profile.effectiveTitle,
                    onClick = { onPick(profile) },
                    modifier = Modifier.testTag("home_new_message_bot_${profile.name}"),
                    leading = {
                        HomeBotAvatar(
                            profile = profile,
                            avatar = avatarFor(profile),
                            mobileIcon = iconFor(profile),
                            motion = null,
                        )
                    },
                )
            }
        }
    }
}
