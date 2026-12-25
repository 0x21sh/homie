package com.m57.hermescontrol.ui.home

import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.m57.hermescontrol.BotHomeScreen
import com.m57.hermescontrol.NavigationController
import com.m57.hermescontrol.data.local.AuthManager
import com.m57.hermescontrol.data.model.BOT_ICON_META_KEY
import com.m57.hermescontrol.data.model.BOT_ICON_PREFER_KEY
import com.m57.hermescontrol.data.model.BotIcon
import com.m57.hermescontrol.data.model.ProfileInfo
import com.m57.hermescontrol.data.model.SessionInfo
import com.m57.hermescontrol.data.model.SessionListResponse
import com.m57.hermescontrol.data.model.iconMetadataFor
import com.m57.hermescontrol.data.remote.ApiClient
import com.m57.hermescontrol.data.remote.HermesApiService
import com.m57.hermescontrol.ui.bots.BotsUiState
import com.m57.hermescontrol.ui.bots.BotsViewModel
import com.m57.hermescontrol.ui.bots.connectionOwner
import io.mockk.coEvery
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.runs
import io.mockk.spyk
import io.mockk.unmockkObject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.serialization.json.JsonObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import retrofit2.Response

/** Fork (homie): bots without a photo or a picked icon show the hoodie on home; anything picked wins. */
@RunWith(AndroidJUnit4::class)
class HomeDefaultLogoTest {
    @get:Rule
    val rule = createComposeRule()

    private val def = ProfileInfo(name = "default", is_default = true)
    private val cody = ProfileInfo(name = "cody")
    private val api = mockk<HermesApiService>(relaxed = true)
    private val stack = NavBackStack<NavKey>(BotHomeScreen)
    private var prevActive: String? = null
    private var prevBaseUrl: String? = null
    private lateinit var bots: BotsViewModel

    @Before
    fun setUp() {
        prevActive = AuthManager.activeProfileId.value
        prevBaseUrl = AuthManager.getBaseUrl()
        // Not setBaseUrlForTest: the unread poll needs the stored scope and the scope flow to agree.
        AuthManager.setBaseUrl("https://e2e.invalid")
        AuthManager.setActiveProfileId(null)
        mockkObject(ApiClient)
        every { ApiClient.hermesApi } returns api
        serveUnread(emptyMap())
        NavigationController.backStack = stack
    }

    @After
    fun tearDown() {
        NavigationController.backStack = null
        unmockkObject(ApiClient)
        AuthManager.setBaseUrl(prevBaseUrl.orEmpty())
        AuthManager.setActiveProfileId(prevActive)
    }

    private fun serveUnread(chats: Map<String, String>) {
        coEvery { api.getSessions(any(), any(), any(), any(), any(), any(), any(), any()) } answers {
            val now = System.currentTimeMillis() / 1000.0
            val rows =
                listOfNotNull(chats[arg<String?>(7)]).map {
                    SessionInfo(
                        id = it,
                        message_count = 4,
                        started_at = now - 900,
                        last_active = now - 600,
                        last_read_at = now - 5000,
                        unread = true,
                    )
                }
            Response.success(SessionListResponse(rows, total = rows.size))
        }
        coEvery { api.setSessionRead(any(), any(), any()) } returns Response.success(Unit)
    }

    private fun withIcon(
        name: String,
        picked: Boolean,
    ): ProfileInfo {
        val meta = ProfileInfo(name).iconMetadataFor(BotIcon.PIP, name, preferIcon = true)
        return ProfileInfo(
            name = name,
            is_default = name == "default",
            ui_meta = mapOf(BOT_ICON_META_KEY to if (picked) meta else JsonObject(meta - BOT_ICON_PREFER_KEY)),
            ui_meta_revisions = mapOf(BOT_ICON_META_KEY to 1),
        )
    }

    private fun showHome(
        profiles: List<ProfileInfo>,
        photos: Map<String, String> = emptyMap(),
    ) {
        rule.waitUntil(TIMEOUT_MS) {
            AuthManager.currentDataScope().let { it != null && it == AuthManager.dataScopeFlow.value }
        }
        val scope = AuthManager.currentDataScope()!!
        val state =
            BotsUiState(
                profiles = profiles,
                avatarDataUrls = photos,
                avatarResolved = profiles.mapTo(mutableSetOf()) { it.name },
                connectionOwner = scope.connectionOwner(),
            )
        bots =
            spyk(BotsViewModel(autoLoad = false)) {
                every { uiState } returns MutableStateFlow(state)
                every { loadBots(any()) } just runs
            }
        rule.setContent { BotHome(viewModel = bots) }
        rule.waitForIdle()
    }

    private fun logos() = rule.onAllNodesWithTag("hoodie_bot_logo", useUnmergedTree = true)

    @Test
    fun nothingPicked_everyBotShowsTheHoodie() {
        showHome(listOf(def, cody))
        logos().assertCountEquals(2)
    }

    @Test
    fun theHoodieHasTheOrangeZipperAndNoBitcoinSign() {
        showHome(listOf(def))
        val pixels = logos()[0].captureToImage().toPixelMap()

        fun orange(columns: ClosedFloatingPointRange<Float>): Int =
            (0 until pixels.height).sumOf { y ->
                (0 until pixels.width).count { x ->
                    val c = pixels[x, y]
                    x.toFloat() / pixels.width in columns && c.red > 0.6f && c.red - c.blue > 0.35f
                }
            }
        // The zipper runs down the middle; the bitcoin sign of the former logo sat to the right of it.
        assertTrue("no orange zipper", orange(0.44f..0.53f) > 20)
        assertEquals("orange next to the zipper", 0, orange(0.55f..0.75f))
    }

    @Test
    fun automaticallyAssignedIcons_showTheHoodieToo() {
        showHome(listOf(withIcon("default", picked = false), withIcon("cody", picked = false)))
        logos().assertCountEquals(2)
    }

    @Test
    fun pickedIconAndPhoto_replaceTheHoodie() {
        showHome(listOf(withIcon("default", picked = true), cody), mapOf("cody" to PHOTO))
        logos().assertCountEquals(0)
    }

    private companion object {
        const val TIMEOUT_MS = 10_000L
        const val PHOTO =
            "data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJ" +
                "AAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg=="
    }
}
