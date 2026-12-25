package com.m57.hermescontrol.ui.home

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.m57.hermescontrol.data.local.AuthManager
import com.m57.hermescontrol.data.model.ProfileInfo
import com.m57.hermescontrol.data.ws.ConnectionStatus
import com.m57.hermescontrol.data.ws.HermesWsClient
import com.m57.hermescontrol.ui.bots.BotsUiState
import com.m57.hermescontrol.ui.bots.BotsViewModel
import com.m57.hermescontrol.ui.bots.connectionOwner
import io.mockk.every
import io.mockk.just
import io.mockk.mockkObject
import io.mockk.runs
import io.mockk.spyk
import io.mockk.unmockkObject
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Fork (homie): home stays quiet while the app connects, but still reports a connection that stays down. */
@RunWith(AndroidJUnit4::class)
class HomeStartupErrorTest {
    @get:Rule
    val rule = createComposeRule()

    private val owner =
        object : LifecycleOwner {
            override val lifecycle = LifecycleRegistry(this)
        }
    private val connection = MutableStateFlow(ConnectionStatus.CONNECTING)
    private val uiState = MutableStateFlow(BotsUiState())
    private var prevBaseUrl: String? = null

    @Before
    fun setUp() {
        prevBaseUrl = AuthManager.getBaseUrl()
        AuthManager.setBaseUrl("https://e2e.invalid")
        mockkObject(HermesWsClient)
        every { HermesWsClient.connectionStatus } returns connection
    }

    @After
    fun tearDown() {
        unmockkObject(HermesWsClient)
        AuthManager.setBaseUrl(prevBaseUrl.orEmpty())
    }

    private fun showHome(state: BotsUiState) {
        rule.waitUntil(TIMEOUT_MS) {
            AuthManager.currentDataScope().let { it != null && it == AuthManager.dataScopeFlow.value }
        }
        uiState.value = state.copy(connectionOwner = AuthManager.currentDataScope()!!.connectionOwner())
        val bots =
            spyk(BotsViewModel(autoLoad = false)) {
                every { uiState } returns this@HomeStartupErrorTest.uiState
                every { loadBots(any()) } just runs
            }
        rule.runOnUiThread { owner.lifecycle.currentState = Lifecycle.State.RESUMED }
        rule.mainClock.autoAdvance = false
        rule.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides owner) { BotHome(viewModel = bots) }
        }
        frames()
    }

    private fun frames() = repeat(3) { rule.mainClock.advanceTimeByFrame() }

    private fun moveTo(state: Lifecycle.State) = rule.runOnUiThread { owner.lifecycle.currentState = state }

    private fun assertQuiet() {
        rule.onNodeWithText(RAW_ERROR).assertDoesNotExist()
        rule.onNodeWithTag("home_connection_notice").assertDoesNotExist()
        rule.onNodeWithTag("error_retry_button").assertDoesNotExist()
    }

    private val roster =
        BotsUiState(
            profiles = listOf(ProfileInfo(name = "default", is_default = true), ProfileInfo(name = "cody")),
            avatarResolved = setOf("default", "cody"),
            hostedRoomsError = RAW_ERROR,
        )

    @Test
    fun connecting_isQuiet_andALastingOutageShowsThePlainNotice() {
        showHome(roster)
        assertQuiet()
        rule.mainClock.advanceTimeBy(HOME_CONNECTION_GRACE_MS - 1_000)
        assertQuiet()
        rule.mainClock.advanceTimeBy(1_500)
        rule.onNodeWithTag("home_connection_notice").assertIsDisplayed()
        rule.onNodeWithText(RAW_ERROR).assertDoesNotExist()
    }

    @Test
    fun returningFromTheBackground_isQuietFromTheFirstFrame() {
        showHome(roster)
        rule.mainClock.advanceTimeBy(HOME_CONNECTION_GRACE_MS + 500)
        rule.onNodeWithTag("home_connection_notice").assertIsDisplayed()

        moveTo(Lifecycle.State.CREATED)
        rule.mainClock.advanceTimeBy(HOME_CONNECTION_GRACE_MS * 2)
        moveTo(Lifecycle.State.RESUMED)
        rule.mainClock.advanceTimeByFrame()
        assertQuiet()
        rule.mainClock.advanceTimeBy(HOME_CONNECTION_GRACE_MS + 500)
        rule.onNodeWithTag("home_connection_notice").assertIsDisplayed()
    }

    @Test
    fun afterConnecting_theStaleErrorStaysHidden_butALastingOneShows() {
        showHome(roster)
        rule.mainClock.advanceTimeBy(HOME_CONNECTION_GRACE_MS + 500)
        connection.value = ConnectionStatus.CONNECTED
        rule.waitForIdle()
        frames()
        assertQuiet()
        rule.mainClock.advanceTimeBy(HOME_CONNECTION_GRACE_MS + 500)
        rule.onNodeWithText(RAW_ERROR).assertIsDisplayed()
    }

    @Test
    fun withoutCachedBots_aFailedFirstLoadShowsLoadingBeforeTheError() {
        showHome(BotsUiState(errorMessage = RAW_ERROR))
        assertQuiet()
        rule.onNodeWithTag("loading_spinner").assertExists()
        rule.mainClock.advanceTimeBy(HOME_CONNECTION_GRACE_MS + 500)
        rule.onNodeWithTag("error_retry_button").assertExists()
    }

    private companion object {
        const val RAW_ERROR = "WebSocket not connected"
        const val TIMEOUT_MS = 10_000L
    }
}
