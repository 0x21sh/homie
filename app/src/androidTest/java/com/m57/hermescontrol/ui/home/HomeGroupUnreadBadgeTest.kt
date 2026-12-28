package com.m57.hermescontrol.ui.home

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.m57.hermescontrol.data.local.AuthManager
import com.m57.hermescontrol.data.model.ProfileInfo
import com.m57.hermescontrol.data.ws.ConnectionStatus
import com.m57.hermescontrol.data.ws.HermesHostedRoomsSource
import com.m57.hermescontrol.data.ws.HermesWsClient
import com.m57.hermescontrol.data.ws.HostedCapabilities
import com.m57.hermescontrol.data.ws.HostedEvent
import com.m57.hermescontrol.data.ws.HostedLogPage
import com.m57.hermescontrol.data.ws.HostedRoom
import com.m57.hermescontrol.data.ws.HostedRoomList
import com.m57.hermescontrol.data.ws.HostedRoomSnapshot
import com.m57.hermescontrol.ui.bots.BotsUiState
import com.m57.hermescontrol.ui.bots.BotsViewModel
import com.m57.hermescontrol.ui.bots.connectionOwner
import com.m57.hermescontrol.ui.bots.group.HostedRoomsScreen
import io.mockk.coEvery
import io.mockk.every
import io.mockk.just
import io.mockk.mockkConstructor
import io.mockk.runs
import io.mockk.spyk
import io.mockk.unmockkConstructor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

/** Fork (homie): a group row shows unread messages like a bot row and drops them once the group is read. */
@RunWith(AndroidJUnit4::class)
class HomeGroupUnreadBadgeTest {
    @get:Rule
    val rule = createComposeRule()

    // Read positions outlive a test, so every test has rooms of its own.
    private val run = UUID.randomUUID().toString()
    private val one = room("one", messages = 1)
    private val many = room("many", messages = 3)
    private val quiet = room("quiet", messages = 0)
    private var opened by mutableStateOf<String?>(null)
    private var prevActive: String? = null
    private var prevBaseUrl: String? = null

    private fun room(
        name: String,
        messages: Int,
    ) = HostedRoom(roomId = "$name-$run", name = name, latestSeq = messages + 1L, updatedAt = 1.0)

    private fun log(roomId: String): List<HostedEvent> {
        val room = listOf(one, many, quiet).first { it.roomId == roomId }
        return (1..room.latestSeq!!).map { seq ->
            HostedEvent(
                roomId = roomId,
                seq = seq,
                eventId = "$roomId-$seq",
                kind = if (seq == 1L) "message.user" else "message.member",
                payload = JsonObject(mapOf("text" to JsonPrimitive("Hi"))),
                actor = JsonObject(mapOf("id" to JsonPrimitive("cody"))),
                createdAt = System.currentTimeMillis() / 1_000.0 + 60,
            )
        }
    }

    @Before
    fun setUp() {
        prevActive = AuthManager.activeProfileId.value
        prevBaseUrl = AuthManager.getBaseUrl()
        AuthManager.setBaseUrl("https://e2e.invalid")
        AuthManager.setActiveProfileId(null)
        mockkConstructor(HermesHostedRoomsSource::class)
        coEvery { anyConstructed<HermesHostedRoomsSource>().capabilities(any()) } returns
            HostedCapabilities(supported = true, driver = true, maxLogLimit = 100)
        coEvery { anyConstructed<HermesHostedRoomsSource>().list(any(), any()) } returns
            HostedRoomList(listOf(one, many, quiet))
        coEvery { anyConstructed<HermesHostedRoomsSource>().listProfiles() } returns emptyList()
        coEvery { anyConstructed<HermesHostedRoomsSource>().state(any(), any()) } answers
            { HostedRoomSnapshot(listOf(one, many, quiet).first { it.roomId == secondArg() }) }
        coEvery { anyConstructed<HermesHostedRoomsSource>().log(any(), any(), any(), any()) } answers
            {
                val events = log(secondArg()).filter { it.seq > thirdArg<Long>() }
                val latest = log(secondArg()).last().seq
                HostedLogPage(events, latest, latest, hasMore = false)
            }
    }

    @After
    fun tearDown() {
        unmockkConstructor(HermesHostedRoomsSource::class)
        HermesWsClient.connectionStatusForTest.value = ConnectionStatus.DISCONNECTED
        AuthManager.setBaseUrl(prevBaseUrl.orEmpty())
        AuthManager.setActiveProfileId(prevActive)
    }

    private fun showHome() {
        rule.waitUntil(TIMEOUT_MS) {
            AuthManager.currentDataScope().let { it != null && it == AuthManager.dataScopeFlow.value }
        }
        val state =
            BotsUiState(
                profiles = listOf(ProfileInfo(name = "default", is_default = true)),
                avatarResolved = setOf("default"),
                connectionOwner = AuthManager.currentDataScope()!!.connectionOwner(),
                hostedRooms = listOf(one, many, quiet),
            )
        val bots =
            spyk(BotsViewModel(autoLoad = false)) {
                every { uiState } returns MutableStateFlow(state)
                every { loadBots(any()) } just runs
            }
        rule.setContent {
            when (val roomId = opened) {
                null -> BotHome(viewModel = bots)
                else -> HostedRoomsScreen(onBack = {}, initialRoomId = roomId, asChat = true)
            }
        }
        waitForBadge(many, "home_unread_count")
    }

    private fun badge(
        room: HostedRoom,
        tag: String,
    ) = rule.onNode(hasTestTag(tag) and hasAnyAncestor(hasTestTag("home_room_${room.roomId}")), useUnmergedTree = true)

    private fun isShown(
        room: HostedRoom,
        tag: String,
    ) = runCatching { badge(room, tag).assertExists() }.isSuccess

    private fun waitForBadge(
        room: HostedRoom,
        tag: String,
    ) = rule.waitUntil(TIMEOUT_MS) { isShown(room, tag) }

    @Test
    fun oneMessageIsADot_moreAreANumber_noneIsNothing() {
        showHome()
        badge(one, "home_unread_dot").assertExists()
        badge(quiet, "home_unread_dot").assertDoesNotExist()
        badge(quiet, "home_unread_count").assertDoesNotExist()

        rule.onNodeWithTag("home_groups_toggle").performScrollTo().performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("home_unread_dot", useUnmergedTree = true).assertDoesNotExist()
        rule.onNodeWithTag("home_unread_count", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun markRead_inTheLongPressMenu_dropsTheBadgeAtOnce() {
        showHome()
        rule.onNodeWithTag("home_room_${many.roomId}").performScrollTo().performTouchInput { longClick() }
        rule.onNodeWithTag("home_group_menu_mark_read").assertIsDisplayed().performClick()
        rule.waitUntil(TIMEOUT_MS) { !isShown(many, "home_unread_count") }
        badge(one, "home_unread_dot").assertExists()

        rule.onNodeWithTag("home_room_${many.roomId}").performScrollTo().performTouchInput { longClick() }
        rule.onNodeWithTag("home_group_menu_mark_read").assertIsNotEnabled()
    }

    @Test
    fun openingTheGroup_dropsTheBadge() {
        HermesWsClient.connectionStatusForTest.value = ConnectionStatus.CONNECTED
        showHome()
        opened = many.roomId
        rule.waitUntil(TIMEOUT_MS) {
            runCatching { rule.onNodeWithTag("home_groups").assertDoesNotExist() }.isSuccess
        }
        rule.mainClock.advanceTimeBy(1_000)
        rule.waitForIdle()
        opened = null
        waitForBadge(one, "home_unread_dot")
        badge(many, "home_unread_count").assertDoesNotExist()
    }

    private companion object {
        const val TIMEOUT_MS = 10_000L
    }
}
