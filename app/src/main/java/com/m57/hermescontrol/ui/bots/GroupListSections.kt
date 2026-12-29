package com.m57.hermescontrol.ui.bots

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.ws.HostedRoom
import com.m57.hermescontrol.theme.LocalSpacing
import com.m57.hermescontrol.ui.common.ExpressiveTextButton
import com.m57.hermescontrol.ui.common.LoadingState
import com.m57.hermescontrol.ui.common.TonalSectionLabel

internal enum class HostedRoomsStatus { LOADING, ERROR, UNSUPPORTED, EMPTY, READY }

/** Hosted rooms the list shows; [botName] narrows them to the rooms that bot is a member of. */
internal fun BotsUiState.hostedRoomsFor(botName: String?): List<HostedRoom> =
    if (botName == null) {
        activeHostedRooms
    } else {
        activeHostedRooms.filter { room -> room.members.any { it.profile == botName } }
    }

/** EMPTY only after a confirmed read: a pending or failed read must not look like "no rooms". */
internal fun BotsUiState.hostedRoomsStatus(rooms: List<HostedRoom>): HostedRoomsStatus =
    when {
        rooms.isNotEmpty() -> HostedRoomsStatus.READY
        hostedRoomsLoading -> HostedRoomsStatus.LOADING
        hostedRoomsError != null -> HostedRoomsStatus.ERROR
        hostedCapabilities == null -> HostedRoomsStatus.LOADING
        !hostedCapabilities.supported -> HostedRoomsStatus.UNSUPPORTED
        else -> HostedRoomsStatus.EMPTY
    }

/** Groups are hosted rooms only; the page reports its own loading, error and empty state. */
@Composable
internal fun GroupListContent(
    state: BotsUiState,
    botName: String?,
    onOpenRoom: (HostedRoom) -> Unit,
    onDisbandRoom: (HostedRoom) -> Unit,
    onRetryRooms: () -> Unit,
) {
    val spacing = LocalSpacing.current
    val rooms = state.hostedRoomsFor(botName)
    val roomsStatus = state.hostedRoomsStatus(rooms)
    val profilesByName = remember(state.profiles) { state.profiles.associateBy { it.name.lowercase() } }
    val capabilities = state.hostedCapabilities
    val createUnavailable = capabilities?.supported == true && !state.canCreateHostedRooms
    val disbandUnavailable = capabilities?.supported == true && !state.canDisbandHostedRooms

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(spacing.md),
        verticalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        item(key = "section_hosted_rooms") {
            TonalSectionLabel(
                text = stringResource(R.string.hosted_rooms_title),
                modifier = Modifier.testTag("hosted_rooms_section"),
            )
        }
        if (createUnavailable) {
            item(key = "hosted_create_unavailable") {
                SectionHint(stringResource(R.string.hosted_create_unavailable))
            }
        }
        when (roomsStatus) {
            HostedRoomsStatus.LOADING -> {
                item(key = "hosted_loading") { SectionLoading(Modifier.testTag("hosted_rooms_loading")) }
            }

            HostedRoomsStatus.UNSUPPORTED -> {
                item(key = "hosted_unsupported") { SectionHint(stringResource(R.string.hosted_unavailable)) }
            }

            HostedRoomsStatus.EMPTY -> {
                item(key = "hosted_empty") { SectionHint(stringResource(R.string.hosted_rooms_empty)) }
            }

            HostedRoomsStatus.ERROR, HostedRoomsStatus.READY -> {
                // A failed refresh keeps the last known rooms and says so above them.
                state.hostedRoomsError?.let { error ->
                    item(key = "hosted_error") { SectionError(error, onRetryRooms) }
                }
                if (disbandUnavailable && rooms.isNotEmpty()) {
                    item(key = "hosted_disband_unavailable") {
                        SectionHint(stringResource(R.string.hosted_disband_unavailable))
                    }
                }
                items(rooms, key = { "hosted_${it.roomId}" }) { room ->
                    HostedRoomCard(
                        room = room,
                        profilesByName = profilesByName,
                        canDisband = state.canDisbandHostedRooms,
                        disbanding = room.roomId in state.disbandingRoomIds,
                        onClick = { onOpenRoom(room) },
                        onDisbandClick = { onDisbandRoom(room) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionLoading(modifier: Modifier = Modifier) {
    LoadingState(modifier = modifier.height(72.dp))
}

@Composable
private fun SectionHint(
    text: String,
    detail: String? = null,
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (detail != null) {
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
internal fun SectionError(
    message: String,
    onRetry: () -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
        )
        ExpressiveTextButton(onClick = onRetry) { Text(stringResource(R.string.action_retry)) }
    }
}
