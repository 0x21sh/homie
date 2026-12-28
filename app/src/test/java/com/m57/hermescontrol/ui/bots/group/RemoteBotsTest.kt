package com.m57.hermescontrol.ui.bots.group

import com.m57.hermescontrol.data.local.DataScope
import com.m57.hermescontrol.data.model.GatewayConnectionsResponse
import com.m57.hermescontrol.data.model.ProfileInfo
import com.m57.hermescontrol.data.model.ProfilesResponse
import com.m57.hermescontrol.data.model.SavedGatewayConnection
import com.m57.hermescontrol.data.remote.ApiClient
import com.m57.hermescontrol.data.remote.HermesApiService
import com.m57.hermescontrol.data.ws.HermesWsClient
import com.m57.hermescontrol.data.ws.HostedPeerCatalog
import com.m57.hermescontrol.data.ws.HostedPeerMachine
import com.m57.hermescontrol.data.ws.HostedRoomMember
import com.m57.hermescontrol.data.ws.HostedRoomsSource
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.unmockkObject
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import retrofit2.Response

class RemoteBotsTest {
    private val studio = RemoteMachine("studio", "Studio")

    @After
    fun tearDown() {
        unmockkObject(ApiClient)
    }

    private class FakeSource(
        var answer: HostedPeerMachine? = ready("default", "coder"),
        var listed: List<ProfileInfo>? = listOf(ProfileInfo(name = "default"), ProfileInfo(name = "coder")),
        var error: Exception? = null,
    ) : RemoteBotSource {
        override val homeInstallationId = "install-home"
        val asked = mutableListOf<List<String>>()

        override suspend fun machines() = listOf(RemoteMachine("studio", "Studio"))

        override suspend fun profiles(connectionId: String) = listed

        override suspend fun reachable(
            connectionId: String,
            profiles: List<String>,
        ): HostedPeerMachine? {
            asked += profiles
            error?.let { throw it }
            return answer
        }
    }

    @Test
    fun aReadyMachineLendsItsBots() =
        runTest {
            val check = checkMachine(FakeSource(), studio) as MachineCheck.Lends

            assertEquals(listOf("studio/default", "studio/coder"), check.bots.map { it.key })
            assertEquals(listOf("digest-default", "digest-coder"), check.bots.map { it.catalogDigest })
            assertEquals("install-studio", check.bots.first().installationId)
            assertNull(check.reason)
        }

    @Test
    fun anUnreachableMachineKeepsTheGatewaysReason() =
        runTest {
            val source = FakeSource(answer = HostedPeerMachine(ready = false, reason = "unreachable"), listed = null)

            assertEquals(MachineCheck.Refused("unreachable"), checkMachine(source, studio))
        }

    @Test
    fun aMachineThatLendsSomeBotsSaysWhyNotTheOthers() =
        runTest {
            val answer =
                HostedPeerMachine(
                    ready = false,
                    reason = "profile_unknown",
                    installationId = "install-studio",
                    catalogs = mapOf("coder" to HostedPeerCatalog("digest-coder")),
                )
            val check = checkMachine(FakeSource(answer = answer), studio) as MachineCheck.Lends

            assertEquals(listOf("coder"), check.bots.map { it.profile })
            assertEquals("profile_unknown", check.reason)
        }

    @Test
    fun aRefusedCallAndTheHomeItselfAreReasonsToo() =
        runTest {
            val refused =
                FakeSource(
                    error =
                        HermesWsClient.HermesRpcException(
                            "Start the Hermes gateway to add a Bot from another machine.",
                            code = 4128,
                        ),
                )
            assertEquals(
                MachineCheck.Refused("Start the Hermes gateway to add a Bot from another machine."),
                checkMachine(refused, studio),
            )
            val home = FakeSource(answer = ready("default").copy(installationId = "install-home"))
            assertEquals(MachineCheck.Refused(REASON_SAME_GATEWAY), checkMachine(home, studio))
            val silent = FakeSource(answer = null, listed = null)
            assertEquals(MachineCheck.Refused(REASON_UNREADABLE), checkMachine(silent, studio))
        }

    @Test
    fun hiddenBotsAreNotAskedFor() =
        runTest {
            val hidden =
                ProfileInfo(
                    name = "secret",
                    ui_meta = mapOf("hermes-bots" to buildJsonObject { put("hidden", true) }),
                )
            val source = FakeSource(listed = listOf(ProfileInfo(name = "coder"), hidden))

            checkMachine(source, studio)

            assertEquals(listOf(listOf("coder")), source.asked)
        }

    @Test
    fun peerRowsArePinnedAndKeepLocalHandles() {
        val local = listOf(canonicalLocalHostedMember("default"), canonicalLocalHostedMember("coder"))

        val rows =
            peerRosterMembers(local, listOf(bot("studio", "default"), bot("studio", "coder"))).map { it.second }

        assertEquals(listOf("hermes-studio", "coder-studio"), rows.map { it.handle })
        assertEquals(rows.map { it.handle }, rows.map { it.memberId })
        val target = rows.first().target!!
        assertEquals("peer", target.getValue("kind").jsonPrimitive.content)
        assertEquals("install-studio", target.getValue("peer_id").jsonPrimitive.content)
        assertEquals("install-studio", target.getValue("installation_id").jsonPrimitive.content)
        assertEquals("default", target.getValue("profile").jsonPrimitive.content)
        assertEquals("digest-default", target.getValue("capability_digest").jsonPrimitive.content)
        // The same-machine rows are what they were.
        assertEquals(listOf("hermes", "coder"), local.map { it.handle })
    }

    @Test
    fun twoMachinesWithTheSameBotGetDifferentHandles() {
        val rows = peerRosterMembers(emptyList(), listOf(bot("a", "coder"), bot("b", "coder"))).map { it.second }

        assertEquals(listOf("coder-a", "coder-b"), rows.map { it.handle })
    }

    @Test
    fun aMachineThatLeftStopsTheCreateWithItsReason() =
        runTest {
            val rooms = mockk<HostedRoomsSource>()
            coEvery { rooms.peerReachable("default", listOf("studio"), mapOf("studio" to listOf("coder"))) } returns
                mapOf("studio" to HostedPeerMachine(ready = false, reason = "asleep"))

            val check = rooms.checkRemoteBots("default", listOf(bot("studio", "coder")))

            assertEquals(RemoteBotsCheck.Refused(bot("studio", "coder"), "asleep"), check)
        }

    @Test
    fun savedMachinesLeaveOutTheGatewayItself() =
        runTest {
            val api = stubApi()
            coEvery { api.getGatewayConnections() } returns
                Response.success(
                    GatewayConnectionsResponse(
                        listOf(
                            SavedGatewayConnection("local", kind = "local"),
                            SavedGatewayConnection("studio", kind = "ssh", label = "Studio"),
                            SavedGatewayConnection("nas", kind = "ssh"),
                        ),
                    ),
                )
            coEvery { api.getRelayProfiles("studio") } returns
                Response.success(ProfilesResponse(listOf(ProfileInfo(name = "coder"))))

            val source = restSource()

            assertEquals(listOf(studio, RemoteMachine("nas", "nas")), source.machines())
            assertEquals(listOf("coder"), source.profiles("studio")?.map { it.name })
        }

    @Test
    fun aGatewayOrSignInWithoutTheListOffersNothing() =
        runTest {
            val api = stubApi()
            val source = restSource()
            for (code in listOf(401, 404)) {
                coEvery { api.getGatewayConnections() } returns Response.error(code, "".toResponseBody(null))

                assertEquals(emptyList<RemoteMachine>(), source.machines())
            }
        }

    private fun stubApi(): HermesApiService {
        val api = mockk<HermesApiService>()
        mockkObject(ApiClient)
        every { ApiClient.hermesApiForScope(any()) } returns api
        return api
    }

    private fun restSource() =
        HermesRemoteBotSource(
            scope = DataScope("conn", "https://host.example/", "default"),
            profile = "default",
            hostedRooms = mockk(),
            homeInstallationId = null,
        )

    private fun bot(
        connection: String,
        profile: String,
    ) = RemoteBot(
        connectionId = connection,
        machineLabel = connection.replaceFirstChar { it.uppercase() },
        profile = profile,
        title = profile,
        installationId = "install-$connection",
        catalogDigest = "digest-$profile",
    )
}

private fun ready(vararg profiles: String) =
    HostedPeerMachine(
        ready = true,
        installationId = "install-studio",
        catalogs = profiles.associateWith { HostedPeerCatalog("digest-$it") },
    )
