package com.m57.hermescontrol.ui.bots

import androidx.lifecycle.viewModelScope
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.local.AuthManager
import com.m57.hermescontrol.data.local.DataScope
import com.m57.hermescontrol.data.model.BOT_ICON_META_KEY
import com.m57.hermescontrol.data.model.BotAvatarMeta
import com.m57.hermescontrol.data.model.BotIcon
import com.m57.hermescontrol.data.model.BotRosterMeta
import com.m57.hermescontrol.data.model.ProfileInfo
import com.m57.hermescontrol.data.model.ProfilesResponse
import com.m57.hermescontrol.data.model.iconMetadataFor
import com.m57.hermescontrol.data.model.iconRevision
import com.m57.hermescontrol.data.remote.ApiClient
import com.m57.hermescontrol.data.remote.HermesApiService
import com.m57.hermescontrol.data.ws.ConnectionStatus
import com.m57.hermescontrol.data.ws.HermesWsClient
import com.m57.hermescontrol.data.ws.HostedCapabilities
import com.m57.hermescontrol.data.ws.HostedContextReceipt
import com.m57.hermescontrol.data.ws.HostedCreateReceipt
import com.m57.hermescontrol.data.ws.HostedDisbandReceipt
import com.m57.hermescontrol.data.ws.HostedLogPage
import com.m57.hermescontrol.data.ws.HostedPeerCatalog
import com.m57.hermescontrol.data.ws.HostedPeerMachine
import com.m57.hermescontrol.data.ws.HostedPeerSeatReceipt
import com.m57.hermescontrol.data.ws.HostedRoom
import com.m57.hermescontrol.data.ws.HostedRoomList
import com.m57.hermescontrol.data.ws.HostedRoomMember
import com.m57.hermescontrol.data.ws.HostedRoomSnapshot
import com.m57.hermescontrol.data.ws.HostedRoomTombstone
import com.m57.hermescontrol.data.ws.HostedRoomsSource
import com.m57.hermescontrol.data.ws.HostedTask
import com.m57.hermescontrol.data.ws.WsEvent
import com.m57.hermescontrol.data.ws.WsMethods
import com.m57.hermescontrol.data.ws.contract.HostedRoomMemberInput
import com.m57.hermescontrol.data.ws.contract.ProfilesConfigureParams
import com.m57.hermescontrol.data.ws.contract.ProfilesListParams
import com.m57.hermescontrol.data.ws.contract.ProfilesSetAssetParams
import com.m57.hermescontrol.data.ws.contract.RpcMethod
import com.m57.hermescontrol.data.ws.contract.RpcMethods
import com.m57.hermescontrol.data.ws.contract.TypedRpcCaller
import com.m57.hermescontrol.ui.bots.group.RemoteBot
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.unmockkAll
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Response

@OptIn(ExperimentalCoroutinesApi::class)
class BotsViewModelTest {
    private val testDispatcher = StandardTestDispatcher()
    private lateinit var api: HermesApiService

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        clearBotAvatarMemoryCache()
        mockkObject(AuthManager)
        mockkObject(ApiClient)
        mockkObject(HermesWsClient)
        every { AuthManager.getHiddenProfiles() } returns emptyList()
        every { AuthManager.getPinnedProfiles() } returns emptyList()
        every { AuthManager.currentDataScope() } returns null
        api = mockk(relaxed = true)
        every { ApiClient.hermesApi } returns api
        coEvery { api.getProfiles() } returns Response.success(ProfilesResponse(profiles = emptyList()))
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        unmockkAll()
    }

    private class FakeRpcCaller(
        private val handler: suspend (String, Any?) -> Any?,
    ) : TypedRpcCaller {
        val calls = mutableListOf<Pair<String, Any?>>()

        @Suppress("UNCHECKED_CAST")
        override suspend fun <P, R> call(
            method: RpcMethod<P, R>,
            params: P,
        ): R {
            calls += method.name to params
            return handler(method.name, params) as R
        }
    }

    @Test
    fun pickedPhotoWritesDesktopAvatarShapeAndSyncsProfileAsset() =
        runTest(testDispatcher) {
            val dataUri =
                "data:image/png;base64," +
                    "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg=="
            val rpc =
                FakeRpcCaller { method, _ ->
                    when (method) {
                        WsMethods.PROFILES_CONFIGURE -> buildJsonObject { put("ok", JsonPrimitive(true)) }
                        WsMethods.PROFILES_SET_ASSET -> buildJsonObject { put("ok", JsonPrimitive(true)) }
                        else -> error("unexpected method: $method")
                    }
                }
            val vm = BotsViewModel(ioDispatcher = testDispatcher, autoLoad = false, rpcCaller = rpc)

            var saved = false
            vm.updateBotMeta(
                name = "scout",
                title = "Scout",
                description = "Helper",
                imageUrl = dataUri,
            ) { saved = true }
            advanceUntilIdle()

            assertTrue(saved)
            val configureCall =
                rpc.calls
                    .first { it.first == WsMethods.PROFILES_CONFIGURE }
                    .second as ProfilesConfigureParams
            val hermesBots = configureCall.uiMeta!!["hermes-bots"]!!.jsonObject
            assertEquals("photo", hermesBots["imageKind"]!!.jsonPrimitive.content)
            val avatar = hermesBots["avatar"]!!.jsonObject
            assertNull(avatar["image_url"])

            val assetCall =
                rpc.calls
                    .first { it.first == WsMethods.PROFILES_SET_ASSET }
                    .second as ProfilesSetAssetParams
            assertEquals("scout", assetCall.name)
            assertEquals("avatar", assetCall.asset)
            assertEquals(dataUri, assetCall.data)
            assertNull(assetCall.clear)
        }

    @Test
    fun clearingAvatarBackToShapeClearsServerAsset() =
        runTest(testDispatcher) {
            val existingBot =
                ProfileInfo(
                    name = "scout",
                    ui_meta =
                        mapOf(
                            "hermes-bots" to
                                buildJsonObject {
                                    put(
                                        "avatar",
                                        buildJsonObject {
                                            put("shape", JsonPrimitive("circle"))
                                            put("color", JsonPrimitive("#4F46E5"))
                                            put("image_url", JsonPrimitive("data:image/png;base64,AA=="))
                                        },
                                    )
                                },
                        ),
                )
            coEvery { api.getProfiles() } returns Response.success(ProfilesResponse(profiles = listOf(existingBot)))

            val rpc =
                FakeRpcCaller { method, _ ->
                    when (method) {
                        WsMethods.PROFILES_CONFIGURE -> buildJsonObject { put("ok", JsonPrimitive(true)) }
                        WsMethods.PROFILES_SET_ASSET -> buildJsonObject { put("ok", JsonPrimitive(true)) }
                        else -> error("unexpected method: $method")
                    }
                }
            val vm = BotsViewModel(ioDispatcher = testDispatcher, autoLoad = false, rpcCaller = rpc)
            vm.loadBots()
            advanceUntilIdle()

            vm.updateBotMeta(
                name = "scout",
                title = "Scout",
                description = "",
                imageUrl = null,
                removeAvatar = true,
            ) {}
            advanceUntilIdle()

            val configureCall =
                rpc.calls
                    .first { it.first == WsMethods.PROFILES_CONFIGURE }
                    .second as ProfilesConfigureParams
            val hermesBots = configureCall.uiMeta!!["hermes-bots"]!!.jsonObject
            assertEquals("shape", hermesBots["imageKind"]!!.jsonPrimitive.content)
            assertNull(hermesBots["avatar"]!!.jsonObject["image_url"])

            val assetCall =
                rpc.calls
                    .first { it.first == WsMethods.PROFILES_SET_ASSET }
                    .second as ProfilesSetAssetParams
            assertEquals("scout", assetCall.name)
            assertEquals("avatar", assetCall.asset)
            assertEquals(true, assetCall.clear)
            assertNull(assetCall.data)
        }

    @Test
    fun savingWithoutReuploadKeepsExistingAvatar() =
        runTest(testDispatcher) {
            val existingBot =
                ProfileInfo(
                    name = "scout",
                    ui_meta =
                        mapOf(
                            "hermes-bots" to
                                buildJsonObject {
                                    put(
                                        "avatar",
                                        buildJsonObject {
                                            put("shape", JsonPrimitive("hexagon"))
                                            put("color", JsonPrimitive("#4F46E5"))
                                            put("image_url", JsonPrimitive("data:image/png;base64,AA=="))
                                        },
                                    )
                                },
                        ),
                )
            coEvery { api.getProfiles() } returns Response.success(ProfilesResponse(profiles = listOf(existingBot)))

            val rpc =
                FakeRpcCaller { method, _ ->
                    when (method) {
                        WsMethods.PROFILES_CONFIGURE -> buildJsonObject { put("ok", JsonPrimitive(true)) }
                        WsMethods.PROFILES_SET_ASSET -> error("asset must not be touched when the photo is kept")
                        else -> error("unexpected method: $method")
                    }
                }
            val vm = BotsViewModel(ioDispatcher = testDispatcher, autoLoad = false, rpcCaller = rpc)
            vm.loadBots()
            advanceUntilIdle()

            var saved = false
            vm.updateBotMeta(
                name = "scout",
                title = "Scout",
                description = "Helper",
                imageUrl = null,
            ) { saved = true }
            advanceUntilIdle()

            assertTrue(saved)
            assertTrue(rpc.calls.none { it.first == WsMethods.PROFILES_SET_ASSET })
            val configureCall =
                rpc.calls
                    .first { it.first == WsMethods.PROFILES_CONFIGURE }
                    .second as ProfilesConfigureParams
            val hermesBots = configureCall.uiMeta!!["hermes-bots"]!!.jsonObject
            assertEquals("photo", hermesBots["imageKind"]!!.jsonPrimitive.content)
            assertEquals(
                "data:image/png;base64,AA==",
                hermesBots["avatar"]!!.jsonObject["image_url"]!!.jsonPrimitive.content,
            )
            // A shape stored by an older version is normalised on the next save.
            assertEquals("circle", hermesBots["avatar"]!!.jsonObject["shape"]!!.jsonPrimitive.content)
            assertEquals("#4F46E5", hermesBots["avatar"]!!.jsonObject["color"]!!.jsonPrimitive.content)
        }

    private val owner = DataScope("local", "http://example.test", "default")

    private fun mockIconGateway(roster: () -> List<ProfileInfo>) {
        every { AuthManager.currentDataScope() } returns owner
        every { HermesWsClient.connectionGeneration } returns 1
        coEvery {
            HermesWsClient.callOnSocket(RpcMethods.PROFILES_LIST, ProfilesListParams, owner, 1, any(), true)
        } answers {
            Json.encodeToJsonElement(
                ProfilesResponse.serializer(),
                ProfilesResponse(roster(), install_id = "test-install"),
            )
        }
        coEvery {
            HermesWsClient.callOnSocket(RpcMethods.PROFILES_SET_ASSET, any(), owner, 1, any(), true)
        } returns buildJsonObject {}
    }

    private fun fakeBot(
        name: String,
        icon: BotIcon,
    ): ProfileInfo {
        val profile = ProfileInfo(name)
        return profile.copy(
            ui_meta = mapOf(BOT_ICON_META_KEY to profile.iconMetadataFor(icon, name, preferIcon = true)),
            ui_meta_revisions = mapOf(BOT_ICON_META_KEY to 1),
        )
    }

    private fun applied(success: Boolean): JsonObject =
        buildJsonObject {
            put("applied", buildJsonObject { put("ui_meta", JsonPrimitive(success)) })
        }

    @Test
    fun gatewayReadyRestoresSavedIconAfterInitialRestFallback() =
        runTest(testDispatcher) {
            val events = MutableSharedFlow<WsEvent>()
            val fallback = ProfileInfo("scout")
            var ready = false
            mockIconGateway {
                check(ready) { "Gateway is still starting" }
                listOf(fakeBot("scout", BotIcon.MATTE_COBALT_SHIELD))
            }
            every { AuthManager.dataScopeFlow } returns MutableStateFlow<DataScope?>(owner)
            every { HermesWsClient.connectionStatus } returns MutableStateFlow(ConnectionStatus.CONNECTED)
            every { HermesWsClient.events } returns events
            coEvery { api.getProfiles(owner) } returns Response.success(ProfilesResponse(listOf(fallback)))

            val vm = BotsViewModel(ioDispatcher = testDispatcher)
            try {
                advanceUntilIdle()
                assertEquals(listOf(fallback), vm.uiState.value.profiles)
                assertNull(vm.uiState.value.iconFor("scout"))

                ready = true
                events.emit(WsEvent.GatewayReady(null))
                advanceUntilIdle()

                assertEquals(BotIcon.MATTE_COBALT_SHIELD, vm.uiState.value.iconFor("scout"))
                coVerify(exactly = 0) {
                    HermesWsClient.callOnSocket(RpcMethods.PROFILES_CONFIGURE, any(), owner, 1, any(), true)
                }
            } finally {
                vm.viewModelScope.cancel()
            }
        }

    @Test
    fun retryAfterRejectedIconWriteDoesNotRecreateBot() =
        runTest(testDispatcher) {
            var roster = listOf(fakeBot("default", BotIcon.PAPER_FOLD))
            mockIconGateway { roster }
            coEvery { api.createProfile(any(), owner) } answers {
                roster = roster + ProfileInfo("new-bot")
                Response.success(Unit)
            }
            var failIconWrite = true
            coEvery {
                HermesWsClient.callOnSocket(RpcMethods.PROFILES_CONFIGURE, any(), owner, 1, any(), true)
            } answers {
                val params = secondArg<ProfilesConfigureParams>()
                val iconMeta = params.uiMeta?.get(BOT_ICON_META_KEY)
                when {
                    iconMeta == null -> {
                        applied(true)
                    }

                    failIconWrite -> {
                        applied(false)
                    }

                    else -> {
                        assertEquals(mapOf(BOT_ICON_META_KEY to 0), params.uiMetaExpectedRevisions)
                        roster =
                            roster.map {
                                if (it.name == "new-bot") fakeBot(it.name, BotIcon.BLUE_WAVE) else it
                            }
                        applied(true)
                    }
                }
            }

            val vm = BotsViewModel(ioDispatcher = testDispatcher, autoLoad = false)
            vm.loadBots()
            advanceUntilIdle()
            var completed = 0

            vm.createBot("New-Bot", "", "", null, BotIcon.BLUE_WAVE) { completed++ }
            advanceUntilIdle()
            assertEquals(0, completed)
            assertEquals("new-bot", vm.uiState.value.createdBotName)
            assertEquals(R.string.bots_icon_create_retry, vm.uiState.value.createIconError)
            assertNull(vm.uiState.value.iconFor("new-bot"))

            failIconWrite = false
            vm.createBot("New-Bot", "", "", null, BotIcon.BLUE_WAVE) { completed++ }
            advanceUntilIdle()
            coVerify(exactly = 1) { api.createProfile(any(), owner) }
            assertEquals(1, completed)
            assertEquals(BotIcon.BLUE_WAVE, vm.uiState.value.iconFor("new-bot"))
        }

    @Test
    fun botsWithoutAPickedIconKeepTheDefaultLogo() =
        runTest(testDispatcher) {
            var roster = listOf(ProfileInfo("default", is_default = true), ProfileInfo("scout"))
            val iconWrites = mutableListOf<ProfilesConfigureParams>()
            mockIconGateway { roster }
            coEvery { api.createProfile(any(), owner) } answers {
                roster = roster + ProfileInfo("new-bot")
                Response.success(Unit)
            }
            coEvery {
                HermesWsClient.callOnSocket(RpcMethods.PROFILES_CONFIGURE, any(), owner, 1, any(), true)
            } answers {
                val params = secondArg<ProfilesConfigureParams>()
                if (params.uiMeta?.containsKey(BOT_ICON_META_KEY) == true) iconWrites += params
                applied(true)
            }

            val vm = BotsViewModel(ioDispatcher = testDispatcher, autoLoad = false)
            vm.loadBots()
            advanceUntilIdle()
            var completed = 0
            vm.createBot("New-Bot", "", "", null, null) { completed++ }
            advanceUntilIdle()

            assertEquals(1, completed)
            assertEquals(emptyList<ProfilesConfigureParams>(), iconWrites)
            for (name in listOf("default", "scout", "new-bot")) assertTrue(name, vm.uiState.value.usesDefaultLogo(name))
        }

    @Test
    fun profileColourIsNeitherWrittenOnCreateNorOverwrittenByAnEdit() =
        runTest(testDispatcher) {
            var roster = listOf(ProfileInfo("default", is_default = true))
            mockIconGateway { roster }
            coEvery { api.getProfiles() } answers { Response.success(ProfilesResponse(profiles = roster)) }
            coEvery { api.createProfile(any(), owner) } answers {
                roster = roster + ProfileInfo("new-bot")
                Response.success(Unit)
            }
            coEvery {
                HermesWsClient.callOnSocket(RpcMethods.PROFILES_CONFIGURE, any(), owner, 1, any(), true)
            } answers {
                val params = secondArg<ProfilesConfigureParams>()
                roster = roster.map { if (it.name == params.name) it.copy(ui_meta = params.uiMeta) else it }
                applied(true)
            }

            val vm = BotsViewModel(ioDispatcher = testDispatcher, autoLoad = false)
            vm.loadBots()
            advanceUntilIdle()

            fun storedColour() =
                vm.uiState.value.profiles
                    .first { it.name == "new-bot" }
                    .botMeta()
                    ?.avatar
                    ?.color

            vm.createBot("New-Bot", "", "", null, null) {}
            advanceUntilIdle()
            assertNull(storedColour())

            // A colour another client stored stays untouched.
            roster =
                roster.map {
                    if (it.name != "new-bot") {
                        it
                    } else {
                        it.copy(
                            ui_meta =
                                mapOf(
                                    "hermes-bots" to
                                        buildJsonObject {
                                            put("avatar", buildJsonObject { put("color", JsonPrimitive("#3366CC")) })
                                        },
                                ),
                        )
                    }
                }
            vm.loadBots()
            advanceUntilIdle()
            vm.updateBotMeta(name = "new-bot", title = "Renamed", description = "", imageUrl = null) {}
            advanceUntilIdle()
            assertEquals("#3366CC", storedColour())
        }

    @Test
    fun twoScreensCannotAssignTheSameFreeIcon() =
        runTest(testDispatcher) {
            val one = fakeBot("one", BotIcon.PAPER_FOLD)
            val two = fakeBot("two", BotIcon.ORANGE_SPIRAL)
            var roster = listOf(one, two)
            mockIconGateway { roster }
            coEvery {
                HermesWsClient.callOnSocket(RpcMethods.PROFILES_CONFIGURE, any(), owner, 1, any(), true)
            } answers {
                val params = secondArg<ProfilesConfigureParams>()
                roster =
                    roster.map {
                        if (it.name == params.name) {
                            it.copy(
                                ui_meta = params.uiMeta,
                                ui_meta_revisions = mapOf(BOT_ICON_META_KEY to it.iconRevision + 1),
                            )
                        } else {
                            it
                        }
                    }
                applied(true)
            }

            val first = BotsViewModel(ioDispatcher = testDispatcher, autoLoad = false)
            val second = BotsViewModel(ioDispatcher = testDispatcher, autoLoad = false)
            first.loadBots()
            second.loadBots()
            advanceUntilIdle()

            var successes = 0
            first.changeBotIcon(one, BotIcon.BLUE_WAVE) { successes++ }
            second.changeBotIcon(two, BotIcon.BLUE_WAVE) { successes++ }
            advanceUntilIdle()

            assertEquals(1, successes)
            assertEquals("one", iconOwners(roster)[BotIcon.BLUE_WAVE]?.name)
            assertEquals(R.string.bots_icon_taken, second.uiState.value.editIconError)
            assertEquals(BotIcon.ORANGE_SPIRAL, second.uiState.value.iconFor("two"))
        }

    private class FakeHostedRoomsSource(
        var caps: HostedCapabilities =
            HostedCapabilities(
                supported = true,
                driver = true,
                maxLogLimit = 100,
                createSupported = true,
                disbandSupported = true,
            ),
        val rooms: MutableList<HostedRoom> = mutableListOf(),
        var createError: Throwable? = null,
        var listError: Throwable? = null,
    ) : HostedRoomsSource {
        val createdCalls = mutableListOf<Triple<String, String, List<HostedRoomMemberInput>>>()
        val disbandedRoomIds = mutableListOf<String>()

        override suspend fun capabilities(profile: String): HostedCapabilities = caps

        override suspend fun list(
            profile: String,
            offset: Int,
        ): HostedRoomList {
            listError?.let { throw it }
            return HostedRoomList(rooms = rooms.toList(), nextOffset = null)
        }

        override suspend fun state(
            profile: String,
            roomId: String,
        ): HostedRoomSnapshot = error("unused")

        override suspend fun context(
            profile: String,
            roomId: String,
            eventId: String,
            purpose: String,
            notes: String,
            routing: String?,
            leadMemberId: String?,
        ): HostedContextReceipt = error("unused")

        override suspend fun log(
            profile: String,
            roomId: String,
            sinceSeq: Long,
            limit: Int,
        ): HostedLogPage = error("unused")

        override suspend fun send(
            profile: String,
            roomId: String,
            eventId: String,
            text: String,
        ) = error("unused")

        override suspend fun stop(
            profile: String,
            roomId: String,
            cancelId: String,
        ) = error("unused")

        override suspend fun retry(
            profile: String,
            roomId: String,
            task: HostedTask,
        ) = error("unused")

        override suspend fun approve(
            profile: String,
            roomId: String,
            task: HostedTask,
            requestId: String,
            choice: String,
        ) = error("unused")

        var peerReason: String? = null
        var seatError: Exception? = null
        val seated = mutableListOf<Triple<String, String, String>>()

        override suspend fun peerReachable(
            profile: String,
            connectionIds: List<String>,
            profiles: Map<String, List<String>>?,
        ): Map<String, HostedPeerMachine> =
            connectionIds.associateWith { id ->
                HostedPeerMachine(
                    ready = peerReason == null,
                    reason = peerReason,
                    installationId = "install-$id",
                    catalogs = profiles?.get(id).orEmpty().associateWith { HostedPeerCatalog("fresh-$it") },
                )
            }

        override suspend fun peerSeat(
            profile: String,
            roomId: String,
            memberId: String,
            connectionId: String,
        ): HostedPeerSeatReceipt {
            seatError?.let { throw it }
            seated += Triple(roomId, memberId, connectionId)
            return HostedPeerSeatReceipt(registered = true)
        }

        override suspend fun create(
            profile: String,
            roomId: String,
            name: String,
            members: List<HostedRoomMemberInput>,
        ): HostedCreateReceipt {
            createError?.let { throw it }
            createdCalls += Triple(roomId, name, members)
            val room =
                HostedRoom(
                    roomId = roomId,
                    name = name,
                    members = members.map { HostedRoomMember(profile = it.profile, displayName = it.displayName) },
                )
            rooms.add(0, room)
            return HostedCreateReceipt(room = room)
        }

        override suspend fun disband(
            profile: String,
            roomId: String,
            cancelId: String?,
        ): HostedDisbandReceipt {
            disbandedRoomIds += roomId
            rooms.removeAll { it.roomId == roomId }
            return HostedDisbandReceipt(
                tombstone =
                    HostedRoomTombstone(
                        roomId = roomId,
                        disbandedAt = 100.0,
                        idempotent = false,
                    ),
            )
        }
    }

    @Test
    fun createHostedRoomUsesGroupsCreateWhenGatewaySupportsIt() =
        runTest(testDispatcher) {
            val hosted = FakeHostedRoomsSource()
            val rpc = FakeRpcCaller { method, _ -> error("legacy RPC should not be called: $method") }
            val vm =
                BotsViewModel(
                    ioDispatcher = testDispatcher,
                    autoLoad = false,
                    rpcCaller = rpc,
                    hostedRoomsSource = hosted,
                    hostedRoomIdFactory = { "room-2027" },
                )

            var createdRoomId: String? = null
            vm.createHostedRoom("Packaging Team", listOf("default", "lead")) { createdRoomId = it }
            advanceUntilIdle()

            assertEquals("room-2027", createdRoomId)
            assertEquals(1, hosted.createdCalls.size)
            assertEquals("room-2027", hosted.createdCalls.single().first)
            assertEquals("Packaging Team", hosted.createdCalls.single().second)
            val sentMembers = hosted.createdCalls.single().third
            assertEquals(listOf("default", "lead"), sentMembers.map { it.profile })
            // Regression #2070: groups.create requires member_id, profile, handle, and local target.
            assertEquals(listOf("default", "lead"), sentMembers.map { it.memberId })
            assertEquals(listOf("hermes", "lead"), sentMembers.map { it.handle })
            assertEquals(
                listOf("local" to "default", "local" to "lead"),
                sentMembers.map { member ->
                    val kind = (member.target?.get("kind") as? JsonPrimitive)?.contentOrNull
                    val profile = (member.target?.get("profile") as? JsonPrimitive)?.contentOrNull
                    kind to profile
                },
            )
            // The gateway roster check rejects rows without member_id and handle ("Invalid params").
            assertEquals(
                listOf("default" to "hermes", "lead" to "lead"),
                hosted.createdCalls
                    .single()
                    .third
                    .map { it.memberId to it.handle },
            )
            assertEquals(
                listOf("room-2027"),
                vm.uiState.value.displayHostedRooms
                    .map { it.roomId },
            )
            assertTrue(rpc.calls.isEmpty())
        }

    private val studioBot =
        RemoteBot(
            connectionId = "studio",
            machineLabel = "Studio",
            profile = "coder",
            title = "Coder",
            installationId = "install-studio",
            catalogDigest = "stale",
        )

    private fun peerViewModel(hosted: FakeHostedRoomsSource) =
        BotsViewModel(
            ioDispatcher = testDispatcher,
            autoLoad = false,
            rpcCaller = FakeRpcCaller { method, _ -> error("legacy RPC should not be called: $method") },
            hostedRoomsSource = hosted,
            hostedRoomIdFactory = { "room-peer" },
        )

    @Test
    fun createHostedRoomPinsAndSeatsABotOfAnotherMachine() =
        runTest(testDispatcher) {
            val hosted = FakeHostedRoomsSource()
            val vm = peerViewModel(hosted)

            var createdRoomId: String? = null
            vm.createHostedRoom("Peers", listOf("default"), listOf(studioBot)) { createdRoomId = it }
            advanceUntilIdle()

            assertEquals("room-peer", createdRoomId)
            val members = hosted.createdCalls.single().third
            assertEquals(listOf("hermes", "coder"), members.map { it.handle })
            assertEquals(
                listOf("local", "peer"),
                members.map { (it.target?.get("kind") as? JsonPrimitive)?.contentOrNull },
            )
            // The digest is the one the machine names now, not the one from the earlier check.
            val digest = members.last().target?.get("capability_digest") as? JsonPrimitive
            assertEquals("fresh-coder", digest?.contentOrNull)
            assertEquals(listOf(Triple("room-peer", "coder", "studio")), hosted.seated)
            assertNull(vm.uiState.value.peerJoinFailure)
        }

    @Test
    fun createHostedRoomCreatesNothingWhenTheMachineIsGone() =
        runTest(testDispatcher) {
            val hosted = FakeHostedRoomsSource()
            hosted.peerReason = "unreachable"
            val vm = peerViewModel(hosted)

            var failed = false
            vm.createHostedRoom("Peers", listOf("default"), listOf(studioBot), onFailure = { failed = true }) {
                error("no room was created")
            }
            advanceUntilIdle()

            assertTrue(failed)
            assertTrue(hosted.createdCalls.isEmpty())
            val notice = vm.uiState.value.peerJoinFailure
            assertNull(notice?.roomId)
            assertEquals(listOf("Coder · Studio" to "unreachable"), notice?.failures?.map { it.label to it.reason })
        }

    @Test
    fun createHostedRoomSaysWhoDidNotJoin() =
        runTest(testDispatcher) {
            val hosted = FakeHostedRoomsSource()
            hosted.seatError =
                HermesWsClient.HermesRpcException(
                    "the member could not be seated: asleep",
                    data = buildJsonObject { put("reason", "asleep") },
                )
            val vm = peerViewModel(hosted)

            var createdRoomId: String? = null
            vm.createHostedRoom("Peers", listOf("default"), listOf(studioBot)) { createdRoomId = it }
            advanceUntilIdle()

            assertEquals("room-peer", createdRoomId)
            val notice = vm.uiState.value.peerJoinFailure
            assertEquals("room-peer", notice?.roomId)
            assertEquals(listOf("asleep"), notice?.failures?.map { it.reason })
            vm.dismissPeerJoinFailure()
            assertNull(vm.uiState.value.peerJoinFailure)
        }

    @Test
    fun createHostedRoomDoesNotCreateAnythingWhenGroupsCreateFails() =
        runTest(testDispatcher) {
            val hosted = FakeHostedRoomsSource(createError = RuntimeException("driver unavailable"))
            val rpc = FakeRpcCaller { method, _ -> error("legacy RPC should not be called: $method") }
            val vm =
                BotsViewModel(
                    ioDispatcher = testDispatcher,
                    autoLoad = false,
                    rpcCaller = rpc,
                    hostedRoomsSource = hosted,
                    hostedRoomIdFactory = { "room-err" },
                )

            var callbackCalled = false
            var failed = false
            vm.createHostedRoom("Packaging Team", listOf("default", "lead"), onFailure = { failed = true }) {
                callbackCalled = true
            }
            advanceUntilIdle()

            assertFalse(callbackCalled)
            assertTrue(failed)
            assertEquals("driver unavailable", vm.uiState.value.toastMessage)
            assertTrue(rpc.calls.isEmpty())
        }

    @Test
    fun disbandHostedRoomRemovesRoomAndCallsDisbandRpc() =
        runTest(testDispatcher) {
            val hosted =
                FakeHostedRoomsSource(
                    rooms =
                        mutableListOf(
                            HostedRoom(roomId = "room-1", name = "Packaging Team"),
                            HostedRoom(roomId = "room-2", name = "Ops"),
                        ),
                )
            val vm =
                BotsViewModel(
                    ioDispatcher = testDispatcher,
                    autoLoad = false,
                    hostedRoomsSource = hosted,
                )
            vm.refreshHostedRooms()
            advanceUntilIdle()
            assertEquals(
                listOf("room-1", "room-2"),
                vm.uiState.value.displayHostedRooms
                    .map { it.roomId },
            )

            var disbanded = false
            vm.disbandHostedRoom("room-1", onSuccess = { disbanded = true })
            advanceUntilIdle()

            assertTrue(disbanded)
            assertEquals(listOf("room-1"), hosted.disbandedRoomIds)
            assertEquals(
                listOf("room-2"),
                vm.uiState.value.displayHostedRooms
                    .map { it.roomId },
            )
        }

    @Test
    fun refreshHostedRoomsFiltersDisbandedRooms() =
        runTest(testDispatcher) {
            val hosted =
                FakeHostedRoomsSource(
                    rooms =
                        mutableListOf(
                            HostedRoom(roomId = "live-1", name = "Live Room"),
                            HostedRoom(roomId = "dead-1", name = "Disbanded Room", disbandedAt = 1234.0),
                        ),
                )
            val vm =
                BotsViewModel(
                    ioDispatcher = testDispatcher,
                    autoLoad = false,
                    hostedRoomsSource = hosted,
                )
            vm.refreshHostedRooms()
            advanceUntilIdle()

            assertEquals(
                listOf("live-1"),
                vm.uiState.value.displayHostedRooms
                    .map { it.roomId },
            )
            assertEquals(1, vm.uiState.value.totalGroupsCount)
        }

    private fun hostedStatus(vm: BotsViewModel) = vm.uiState.value.let { it.hostedRoomsStatus(it.hostedRoomsFor(null)) }

    @Test
    fun hostedRoomsAreListedWhenThereAreNoBotsOrGroupChats() =
        runTest(testDispatcher) {
            val hosted = FakeHostedRoomsSource(rooms = mutableListOf(HostedRoom(roomId = "room-1", name = "Ops")))
            val vm = BotsViewModel(ioDispatcher = testDispatcher, autoLoad = false, hostedRoomsSource = hosted)
            assertEquals(HostedRoomsStatus.LOADING, hostedStatus(vm))

            vm.loadBots()
            assertEquals(HostedRoomsStatus.LOADING, hostedStatus(vm))
            advanceUntilIdle()

            assertEquals(HostedRoomsStatus.READY, hostedStatus(vm))
            assertEquals(
                listOf("Ops"),
                vm.uiState.value
                    .hostedRoomsFor(null)
                    .map { it.name },
            )
        }

    @Test
    fun failedHostedReadIsAnErrorAndOnlyAConfirmedReadIsEmpty() =
        runTest(testDispatcher) {
            // An exception without a message must still count as a failure.
            val hosted = FakeHostedRoomsSource(listError = RuntimeException())
            val vm = BotsViewModel(ioDispatcher = testDispatcher, autoLoad = false, hostedRoomsSource = hosted)
            vm.loadBots()
            advanceUntilIdle()
            assertEquals(HostedRoomsStatus.ERROR, hostedStatus(vm))

            hosted.listError = null
            vm.refreshHostedRooms()
            assertEquals(HostedRoomsStatus.LOADING, hostedStatus(vm))
            advanceUntilIdle()
            assertEquals(HostedRoomsStatus.EMPTY, hostedStatus(vm))

            hosted.caps = hosted.caps.copy(supported = false)
            vm.refreshHostedRooms()
            advanceUntilIdle()
            assertEquals(HostedRoomsStatus.UNSUPPORTED, hostedStatus(vm))
        }

    @Test
    fun hostedResultFromAnEarlierScopeIsDropped() =
        runTest(testDispatcher) {
            val hosted = FakeHostedRoomsSource(rooms = mutableListOf(HostedRoom(roomId = "room-1", name = "Ops")))
            val vm = BotsViewModel(ioDispatcher = testDispatcher, autoLoad = false, hostedRoomsSource = hosted)
            vm.refreshHostedRooms()
            every { AuthManager.currentDataScope() } returns mockk(relaxed = true)
            advanceUntilIdle()

            assertTrue(
                vm.uiState.value.hostedRooms
                    .isEmpty(),
            )
            assertEquals(HostedRoomsStatus.LOADING, hostedStatus(vm))
        }

    @Test
    fun createHostedRoomIsRefusedWithoutCreateSupport() =
        runTest(testDispatcher) {
            val hosted =
                FakeHostedRoomsSource(
                    caps =
                        HostedCapabilities(
                            supported = true,
                            driver = true,
                            maxLogLimit = 100,
                            createSupported = false,
                            disbandSupported = false,
                        ),
                )
            val vm = BotsViewModel(ioDispatcher = testDispatcher, autoLoad = false, hostedRoomsSource = hosted)
            vm.loadBots()
            advanceUntilIdle()

            var failedMessage: String? = null
            vm.createHostedRoom("Packaging Team", listOf("default", "lead"), onFailure = { failedMessage = it }) {
                error("no room may be created")
            }
            advanceUntilIdle()

            assertTrue(hosted.createdCalls.isEmpty())
            assertTrue(!failedMessage.isNullOrBlank())
            assertEquals(failedMessage, vm.uiState.value.toastMessage)
        }

    @Test
    fun createHostedRoomReusesTheRoomIdAfterAnUncertainFailure() =
        runTest(testDispatcher) {
            val hosted = FakeHostedRoomsSource(createError = RuntimeException("connection lost"))
            var nextId = 0
            val vm =
                BotsViewModel(
                    ioDispatcher = testDispatcher,
                    autoLoad = false,
                    hostedRoomsSource = hosted,
                    hostedRoomIdFactory = { "room-${++nextId}" },
                )
            vm.loadBots()
            advanceUntilIdle()

            var failed = false
            vm.createHostedRoom("Packaging Team", listOf("default", "lead"), onFailure = { failed = true }) {
                error("first attempt failed")
            }
            advanceUntilIdle()
            assertTrue(failed)
            assertTrue(hosted.createdCalls.isEmpty())

            hosted.createError = null
            var createdRoomId: String? = null
            vm.createHostedRoom("Packaging Team", listOf("default", "lead")) { createdRoomId = it }
            advanceUntilIdle()

            assertEquals("room-1", createdRoomId)
            assertEquals(listOf("room-1"), hosted.createdCalls.map { it.first })
        }

    @Test
    fun disbandHostedRoomIsRefusedWithoutDisbandSupport() =
        runTest(testDispatcher) {
            val hosted =
                FakeHostedRoomsSource(
                    caps =
                        HostedCapabilities(
                            supported = true,
                            driver = true,
                            maxLogLimit = 100,
                            createSupported = true,
                            disbandSupported = false,
                        ),
                    rooms = mutableListOf(HostedRoom(roomId = "room-1", name = "Ops")),
                )
            val vm = BotsViewModel(ioDispatcher = testDispatcher, autoLoad = false, hostedRoomsSource = hosted)
            vm.refreshHostedRooms()
            advanceUntilIdle()

            var failedMessage: String? = null
            vm.disbandHostedRoom(
                "room-1",
                onFailure = { failedMessage = it },
                onSuccess = { error("must not disband") },
            )
            advanceUntilIdle()

            assertTrue(hosted.disbandedRoomIds.isEmpty())
            assertTrue(!failedMessage.isNullOrBlank())
            assertEquals(
                listOf("room-1"),
                vm.uiState.value.displayHostedRooms
                    .map { it.roomId },
            )
        }

    @Test
    fun botGroupListShowsOnlyHostedRoomsOfThatBot() {
        val state =
            BotsUiState(
                hostedRooms =
                    listOf(
                        HostedRoom("a", "A", members = listOf(HostedRoomMember(profile = "lead"))),
                        HostedRoom("b", "B", members = listOf(HostedRoomMember(profile = "ops"))),
                    ),
            )
        assertEquals(listOf("a"), state.hostedRoomsFor("lead").map { it.roomId })
    }

    @Test
    fun initCollectWithImmediateMainSeesInitializedDisbandMap() =
        runTest(testDispatcher) {
            // Dispatchers.Main is Main.immediate on device: viewModelScope.launch in init runs
            // inline, so the collect body can execute before fields declared below init are set.
            mockIconGateway { emptyList() }
            every { AuthManager.dataScopeFlow } returns MutableStateFlow<DataScope?>(owner)
            every { HermesWsClient.connectionStatus } returns MutableStateFlow(ConnectionStatus.CONNECTED)
            every { HermesWsClient.events } returns MutableSharedFlow<WsEvent>()
            val immediate = UnconfinedTestDispatcher(testScheduler)
            Dispatchers.setMain(immediate)
            val vm =
                try {
                    BotsViewModel(ioDispatcher = immediate)
                } finally {
                    Dispatchers.setMain(testDispatcher)
                }
            try {
                assertEquals(owner.connectionOwner(), vm.uiState.value.connectionOwner)
            } finally {
                vm.viewModelScope.cancel()
            }
        }
}
