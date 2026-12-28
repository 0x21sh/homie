package com.m57.hermescontrol.ui.bots.group

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.ws.HostedRoomMember
import com.m57.hermescontrol.data.ws.PeerRouteStatus
import com.m57.hermescontrol.theme.LocalSpacing
import com.m57.hermescontrol.ui.common.TonalDefaults

/** A peer member whose route is not `ready`. */
internal data class HostedPeerStatus(
    val member: HostedRoomMember,
    @StringRes val label: Int,
    @StringRes val hint: Int?,
    val queued: Int,
    val needsPerson: Boolean,
)

/** Fork (homie): the peer members to mark; `ready`, unknown states and older gateways mark nothing. */
internal fun hostedPeerStatuses(
    members: List<HostedRoomMember>,
    routes: List<PeerRouteStatus>?,
): List<HostedPeerStatus> {
    val byMember = routes.orEmpty().associateBy { it.memberId }
    return members.filter { it.isPeer }.mapNotNull { member ->
        val route = byMember[member.canonicalKey()] ?: return@mapNotNull null
        val label =
            when (route.status) {
                "connecting" -> R.string.hosted_peer_connecting
                "offline" -> R.string.hosted_peer_offline
                "needs_attention" -> R.string.hosted_peer_needs_attention
                "unavailable" -> R.string.hosted_peer_unavailable
                "needs_reauthorization" -> R.string.hosted_peer_access_expired
                else -> return@mapNotNull null
            }
        HostedPeerStatus(
            member = member,
            label = label,
            hint = hostedPeerHint(route),
            queued = route.queued?.coerceAtLeast(0) ?: 0,
            needsPerson = route.status == "needs_attention" || route.status == "needs_reauthorization",
        )
    }
}

/** Whom the chat shows as thinking: a turn that only waits for a marked peer is nobody's thinking. */
internal fun HostedRoomsState.thinkingSpeaker(marked: List<HostedPeerStatus>): String? {
    val snapshot = snapshot
    val driver = snapshot?.driverStatus
    if (marked.isEmpty() || driver == null) return activeSpeaker()
    val away = marked.map { it.member.canonicalKey() }
    val present = driver.memberActivity.orEmpty().filter { it.status == "running" || it.memberId !in away }
    if (present.isEmpty()) return null
    return copy(snapshot = snapshot.copy(driverStatus = driver.copy(memberActivity = present))).activeSpeaker()
}

/** The gateway's reason codes in words; a code is never shown raw. */
@StringRes
private fun hostedPeerHint(route: PeerRouteStatus): Int? {
    val reason = route.reason?.takeIf { it.isNotBlank() } ?: return null
    return when (route.status) {
        "offline" -> {
            R.string.hosted_peer_reason_asleep.takeIf { reason == "asleep" }
        }

        "needs_attention" -> {
            when (reason) {
                "sign_in_required", "ssh_auth_failed", "ssh_host_key_changed", "ssh_interactive_auth" -> {
                    R.string.hosted_peer_reason_sign_in
                }

                "machine_removed" -> {
                    R.string.hosted_peer_reason_machine_removed
                }

                "member_update_required", "peer_target_unsupported" -> {
                    R.string.hosted_peer_reason_update
                }

                "access_lapsed", "access_revoked", "access_unverified" -> {
                    R.string.hosted_peer_reason_access
                }

                else -> {
                    R.string.hosted_peer_reason_check
                }
            }
        }

        else -> {
            null
        }
    }
}

/** "offline · 2 waiting turns", with what a person has to do below it. */
@Composable
internal fun HostedPeerStatusText(
    status: HostedPeerStatus,
    name: String? = null,
) {
    val queued =
        status.queued
            .takeIf { it > 0 }
            ?.let { pluralStringResource(R.plurals.hosted_peer_queued, it, it) }
    Column {
        Text(
            text = listOfNotNull(name, stringResource(status.label), queued).joinToString(" · "),
            style = MaterialTheme.typography.labelMedium,
            color =
                if (status.needsPerson) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
        )
        status.hint?.let {
            Text(
                text = stringResource(it),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** The chat has no member list, so each marked peer gets a named line above the composer. */
@Composable
internal fun HostedPeerStatusList(statuses: List<HostedPeerStatus>) {
    if (statuses.isEmpty()) return
    val spacing = LocalSpacing.current
    Column(
        modifier = Modifier.padding(vertical = spacing.xs),
        verticalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        statuses.forEach { status ->
            Surface(
                shape = TonalDefaults.CardShape,
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth().testTag("hosted_peer_status"),
            ) {
                Column(Modifier.padding(horizontal = spacing.md, vertical = spacing.sm)) {
                    HostedPeerStatusText(status, name = status.member.canonicalLabel())
                }
            }
        }
    }
}
