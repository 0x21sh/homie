package com.m57.hermescontrol.ui.bots.group

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.m57.hermescontrol.data.local.DataScope
import com.m57.hermescontrol.data.model.ProfileInfo
import com.m57.hermescontrol.data.model.ProfilesResponse
import com.m57.hermescontrol.data.remote.ApiClient
import com.m57.hermescontrol.data.remote.NetworkResult
import com.m57.hermescontrol.data.remote.safeApiCall
import com.m57.hermescontrol.data.ws.HermesWsClient
import com.m57.hermescontrol.data.ws.HostedPeerMachine
import com.m57.hermescontrol.data.ws.HostedRoomMember
import com.m57.hermescontrol.data.ws.HostedRoomsSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/*
 * Fork (homie): Bots of another saved machine in a new hosted group. The gateway only takes such a
 * member in `groups.create`; `groups.peer.seat` then joins it over the machine the gateway saved.
 */

/** `MAX_REACHABLE` of the gateway: more profiles in one question are refused. */
private const val MAX_REACHABLE = 32

data class RemoteMachine(
    val connectionId: String,
    val label: String,
)

/** A Bot the machine can lend right now; installation and digest are what the roster row pins. */
data class RemoteBot(
    val connectionId: String,
    val machineLabel: String,
    val profile: String,
    val title: String,
    val installationId: String,
    val catalogDigest: String,
) {
    val key: String get() = "$connectionId/$profile"

    /** Two machines' default Bots must not read alike. */
    val label: String get() = if (title.equals(machineLabel, ignoreCase = true)) title else "$title · $machineLabel"
}

interface RemoteBotSource {
    /** The home's own installation: a saved entry pointing back at it is not another machine. */
    val homeInstallationId: String?

    /** Empty when there is nothing to offer, including a gateway or sign-in without the list. */
    suspend fun machines(): List<RemoteMachine>

    /** Null when the machine's Bot list cannot be read. */
    suspend fun profiles(connectionId: String): List<ProfileInfo>?

    suspend fun reachable(
        connectionId: String,
        profiles: List<String>,
    ): HostedPeerMachine?
}

class HermesRemoteBotSource(
    private val scope: DataScope,
    private val profile: String,
    private val hostedRooms: HostedRoomsSource,
    override val homeInstallationId: String?,
) : RemoteBotSource {
    override suspend fun machines(): List<RemoteMachine> {
        val result = safeApiCall { ApiClient.hermesApiForScope(scope).getGatewayConnections() }
        val registry = (result as? NetworkResult.Success)?.data ?: return emptyList()
        return registry.connections
            .filter { it.id.isNotBlank() && it.id != "local" && it.kind != "local" }
            .map { entry ->
                val label = listOf(entry.label, entry.name).firstOrNull { !it.isNullOrBlank() }
                RemoteMachine(entry.id, label?.trim() ?: entry.id)
            }
    }

    override suspend fun profiles(connectionId: String): List<ProfileInfo>? {
        val result: NetworkResult<ProfilesResponse> =
            safeApiCall { ApiClient.hermesApiForScope(scope).getRelayProfiles(connectionId) }
        return (result as? NetworkResult.Success)?.data?.profiles
    }

    override suspend fun reachable(
        connectionId: String,
        profiles: List<String>,
    ): HostedPeerMachine? =
        hostedRooms.peerReachable(
            profile = profile,
            connectionIds = listOf(connectionId),
            profiles = profiles.takeIf { it.isNotEmpty() }?.let { mapOf(connectionId to it) },
        )[connectionId]
}

/** What a saved machine answered. */
sealed interface MachineCheck {
    data object Checking : MachineCheck

    /** [reason] is the gateway's code. */
    data class Refused(
        val reason: String,
    ) : MachineCheck

    /** [reason] is set when the machine lends only some of its Bots. */
    data class Lends(
        val bots: List<RemoteBot>,
        val reason: String? = null,
    ) : MachineCheck
}

/** Asks one machine for its Bots and whether the home can seat them. */
internal suspend fun checkMachine(
    source: RemoteBotSource,
    machine: RemoteMachine,
): MachineCheck =
    try {
        val listed = source.profiles(machine.connectionId)
        val visible =
            listed
                .orEmpty()
                .filterNot { it.botMeta()?.hidden == true }
                .take(MAX_REACHABLE)
        val answer = source.reachable(machine.connectionId, visible.map { it.name })
        val installation = answer?.installationId
        val bots =
            if (installation == null) {
                emptyList()
            } else {
                visible.mapNotNull { profile ->
                    val digest = answer.catalogs[profile.name]?.catalogDigest ?: return@mapNotNull null
                    RemoteBot(
                        connectionId = machine.connectionId,
                        machineLabel = machine.label,
                        profile = profile.name,
                        title = profile.effectiveTitle,
                        installationId = installation,
                        catalogDigest = digest,
                    )
                }
            }
        when {
            installation != null && installation == source.homeInstallationId -> {
                MachineCheck.Refused(REASON_SAME_GATEWAY)
            }

            bots.isNotEmpty() -> {
                MachineCheck.Lends(bots, answer?.reason?.takeUnless { answer.ready })
            }

            else -> {
                MachineCheck.Refused(
                    answer?.reason ?: if (listed == null) REASON_UNREADABLE else REASON_NO_BOTS,
                )
            }
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        MachineCheck.Refused(peerRefusalReason(e) ?: REASON_UNREACHABLE)
    }

internal const val REASON_UNREACHABLE = "unreachable"
internal const val REASON_SAME_GATEWAY = "same_gateway"
internal const val REASON_NO_BOTS = "no_bots"
internal const val REASON_UNREADABLE = "profiles_unreadable"
internal const val REASON_UNCONFIRMED = "registration_unconfirmed"

/** The gateway's reason code, or its own sentence when it sent no code. */
internal fun peerRefusalReason(error: Throwable): String? {
    val refusal = error as? HermesWsClient.HermesRpcException ?: return null
    val code = ((refusal.data as? JsonObject)?.get("reason") as? JsonPrimitive)?.content
    return code?.takeIf { it.isNotBlank() } ?: refusal.message
}

/** State of the "Bot from another machine" picker in a group form. */
internal class RemoteBotPicker(
    private val scope: CoroutineScope,
    private val source: RemoteBotSource,
) {
    var machines by mutableStateOf(emptyList<RemoteMachine>())
        private set
    var selected by mutableStateOf(emptyList<RemoteBot>())
        private set
    var expanded by mutableStateOf(false)
    val checks = mutableStateMapOf<String, MachineCheck>()

    suspend fun load() {
        machines =
            try {
                source.machines()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                emptyList()
            }
    }

    /** Also the retry: every tap asks the machine again. */
    fun check(machine: RemoteMachine) {
        if (checks[machine.connectionId] == MachineCheck.Checking) return
        checks[machine.connectionId] = MachineCheck.Checking
        selected = selected.filterNot { it.connectionId == machine.connectionId }
        scope.launch { checks[machine.connectionId] = checkMachine(source, machine) }
    }

    fun toggle(bot: RemoteBot) {
        selected = if (selected.any { it.key == bot.key }) selected.filterNot { it.key == bot.key } else selected + bot
    }
}

/** The check right before `groups.create`: the picks with the machines' current pins, or why not. */
internal sealed interface RemoteBotsCheck {
    data class Ready(
        val bots: List<RemoteBot>,
    ) : RemoteBotsCheck

    data class Refused(
        val bot: RemoteBot,
        val reason: String,
    ) : RemoteBotsCheck
}

internal suspend fun HostedRoomsSource.checkRemoteBots(
    profile: String,
    bots: List<RemoteBot>,
): RemoteBotsCheck {
    if (bots.isEmpty()) return RemoteBotsCheck.Ready(bots)
    val wanted = bots.groupBy({ it.connectionId }, { it.profile })
    val answers =
        try {
            peerReachable(profile = profile, connectionIds = wanted.keys.toList(), profiles = wanted)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return RemoteBotsCheck.Refused(bots.first(), peerRefusalReason(e) ?: REASON_UNREACHABLE)
        }
    // A machine answers one reason for all its Bots; name the one it actually withholds.
    val refused =
        bots.firstOrNull { answers[it.connectionId]?.catalogs?.get(it.profile)?.catalogDigest == null }
            ?: bots.firstOrNull { answers[it.connectionId]?.run { ready && installationId != null } != true }
    if (refused != null) {
        return RemoteBotsCheck.Refused(refused, answers[refused.connectionId]?.reason ?: REASON_UNREACHABLE)
    }
    return RemoteBotsCheck.Ready(
        bots.map { bot ->
            val machine = answers.getValue(bot.connectionId)
            bot.copy(
                installationId = machine.installationId.orEmpty(),
                catalogDigest =
                    machine.catalogs
                        .getValue(bot.profile)
                        .catalogDigest
                        .orEmpty(),
            )
        },
    )
}

private val RESERVED_HANDLES = setOf("all", "everyone")

private fun slug(value: String): String =
    value
        .lowercase()
        .replace(Regex("[^a-z0-9]+"), "-")
        .trim('-')

/**
 * The `peer` roster rows next to the [local] ones, keyed by bot. A handle already in use gets the
 * machine's name behind it, like the desktop client does.
 */
internal fun peerRosterMembers(
    local: List<HostedRoomMember>,
    remote: List<RemoteBot>,
): List<Pair<RemoteBot, HostedRoomMember>> {
    val taken =
        (local.flatMap { listOfNotNull(it.handle, it.memberId) } + RESERVED_HANDLES)
            .mapTo(mutableSetOf()) { it.lowercase() }

    fun baseHandle(bot: RemoteBot) = if (bot.profile == "default") "hermes" else bot.profile

    val rivals = remote.groupingBy { baseHandle(it).lowercase() }.eachCount()

    return remote.map { bot ->
        val base = baseHandle(bot)
        val candidates =
            sequence {
                if (rivals[base.lowercase()] == 1) yield(base)
                slug(bot.machineLabel).takeIf { it.isNotEmpty() }?.let { yield("$base-$it") }
                slug(bot.connectionId).takeIf { it.isNotEmpty() }?.let { yield("$base-$it") }
                var number = 2
                while (true) yield("$base-${number++}")
            }
        val handle = candidates.first { it.lowercase() !in taken }
        taken += handle.lowercase()
        bot to
            HostedRoomMember(
                memberId = handle,
                profile = bot.profile,
                handle = handle,
                displayName = bot.label,
                target =
                    buildJsonObject {
                        put("kind", "peer")
                        put("peer_id", bot.installationId)
                        put("installation_id", bot.installationId)
                        put("profile", bot.profile)
                        put("capability_digest", bot.catalogDigest)
                    },
            )
    }
}

/** A member the room was created with but that could not join. */
data class PeerJoinFailure(
    val label: String,
    val reason: String,
)

/** What the user has to be told; [roomId] is null when no group was created. */
data class PeerJoinNotice(
    val roomId: String?,
    val failures: List<PeerJoinFailure>,
)

/** Seats every member over its machine at once; answers those that did not join. */
internal suspend fun HostedRoomsSource.seatRemoteBots(
    profile: String,
    roomId: String,
    members: List<Pair<RemoteBot, HostedRoomMember>>,
): List<PeerJoinFailure> =
    coroutineScope {
        members
            .map { (bot, member) ->
                async {
                    val reason =
                        try {
                            val receipt =
                                peerSeat(
                                    profile = profile,
                                    roomId = roomId,
                                    memberId = member.memberId.orEmpty(),
                                    connectionId = bot.connectionId,
                                )
                            REASON_UNCONFIRMED.takeUnless { receipt.registered }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            peerRefusalReason(e) ?: REASON_UNCONFIRMED
                        }
                    reason?.let { PeerJoinFailure(bot.label, it) }
                }
            }.awaitAll()
            .filterNotNull()
    }
