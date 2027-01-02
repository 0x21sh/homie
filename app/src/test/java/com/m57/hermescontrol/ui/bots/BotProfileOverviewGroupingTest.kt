package com.m57.hermescontrol.ui.bots

import android.app.Application
import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.material3.Surface
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.m57.hermescontrol.BotSettingsPage
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.local.AuthManager
import com.m57.hermescontrol.data.local.DataScope
import com.m57.hermescontrol.theme.AppDesign
import com.m57.hermescontrol.theme.HermesControlTheme
import io.mockk.every
import io.mockk.just
import io.mockk.mockkObject
import io.mockk.runs
import io.mockk.unmockkObject
import io.mockk.verify
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Fork (homie): guards the regrouped bot profile overview, its two sub-menus (Provider, Profil)
 * and the unchanged destinations. Labels are read from resources so the test is locale-agnostic.
 * A plain [Application] replaces HermesControlApp: the real onCreate needs the Android keystore.
 */
@RunWith(AndroidJUnit4::class)
@Config(application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BotProfileOverviewGroupingTest {
    @get:Rule
    val rule = createComposeRule()

    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    private fun s(
        @StringRes id: Int,
    ): String = context.getString(id)

    @Before
    fun setUp() {
        mockkObject(AuthManager)
        val owner = DataScope("gw-1", "https://hermes.lan", "default")
        every { AuthManager.currentDataScope() } returns owner
        every { AuthManager.isNotifySessionCompletions() } returns false
        every { AuthManager.setNotifySessionCompletions(any()) } just runs
        every { AuthManager.botNotificationMuteUntil(any(), any()) } returns null
        every { AuthManager.setBotNotificationMuteUntil(any(), any()) } just runs
        every { AuthManager.unmuteBotNotifications(any()) } just runs
    }

    @After
    fun tearDown() = unmockkObject(AuthManager)

    private fun showOverview(
        opened: MutableList<BotSettingsPage>,
        design: AppDesign = AppDesign.CLASSIC,
    ) {
        rule.setContent {
            HermesControlTheme(appDesign = design) {
                Surface {
                    BotProfileOverview(onOpenPage = { opened += it }, header = {})
                }
            }
        }
        rule.waitForIdle()
    }

    private fun topOf(matcher: SemanticsMatcher): Float =
        rule
            .onNode(matcher)
            .assertIsDisplayed()
            .fetchSemanticsNode()
            .boundsInRoot.top

    @Test
    fun overviewShowsGroupsAndSwitchButNoDetailEntries() {
        val opened = mutableListOf<BotSettingsPage>()
        showOverview(opened)
        rule.onNodeWithTag("bot_profile_overview").assertIsDisplayed()

        val order =
            listOf(
                hasText(s(R.string.screen_history)) and hasClickAction(),
                hasText(s(R.string.group_list_title)),
                hasText(s(R.string.grouped_provider)),
                hasText(s(R.string.grouped_profile)),
                hasText(s(R.string.grouped_notifications)),
            )
        val tops = order.map(::topOf)
        assertEquals("main page order", tops.sorted(), tops)
        rule.onNodeWithTag("bot_profile_notifications_switch").assertIsDisplayed()
        // No section heading above the history row: only the clickable row carries the label.
        rule.onNode(hasText(s(R.string.screen_history)) and hasClickAction().not()).assertDoesNotExist()

        val absent =
            listOf(
                R.string.grouped_configure_bot,
                R.string.profile_page_model,
                R.string.homie_speech_providers_title,
                R.string.homie_memory_provider_title,
                R.string.bot_settings_usage,
                R.string.bot_settings_routines,
                R.string.screen_skills,
                R.string.screen_memory,
                R.string.screen_projects,
                R.string.bot_settings_personality,
            )
        for (id in absent) {
            rule.onNode(hasText(s(id))).assertDoesNotExist()
        }
    }

    @Test
    fun overviewTapsOpenSubMenusAndKeepDestinations() {
        val opened = mutableListOf<BotSettingsPage>()
        showOverview(opened)

        val taps =
            listOf(
                (hasText(s(R.string.screen_history)) and hasClickAction()) to BotSettingsPage.HISTORY,
                hasText(s(R.string.group_list_title)) to BotSettingsPage.GROUPS,
                hasText(s(R.string.grouped_provider)) to BotSettingsPage.PROVIDER_MENU,
                hasText(s(R.string.grouped_profile)) to BotSettingsPage.PROFILE_MENU,
            )
        for ((matcher, page) in taps) {
            opened.clear()
            rule.onNode(matcher).performScrollTo().performClick()
            rule.waitForIdle()
            assertEquals("overview tap -> $page", listOf(page), opened)
        }
    }

    @Test
    fun orbitOpensHistoryAboveGroupChats() {
        val opened = mutableListOf<BotSettingsPage>()
        showOverview(opened, AppDesign.ORBIT)
        val history = hasText(s(R.string.screen_history)) and hasClickAction()
        val groups = hasText(s(R.string.group_list_title)) and hasClickAction()

        val tops = listOf(history, groups).map(::topOf)
        assertEquals("history above group chats", tops.sorted(), tops)
        rule.onNode(history).performClick()
        rule.onNode(groups).performClick()
        rule.runOnIdle { assertEquals(listOf(BotSettingsPage.HISTORY, BotSettingsPage.GROUPS), opened) }
    }

    @Test
    fun notificationsSwitchTogglesWithoutNavigating() {
        val opened = mutableListOf<BotSettingsPage>()
        showOverview(opened)

        rule.onNodeWithTag("bot_profile_notifications_switch").performScrollTo().performClick()
        rule.waitForIdle()

        verify(exactly = 1) { AuthManager.setNotifySessionCompletions(true) }
        assertEquals("switch does not navigate", emptyList<BotSettingsPage>(), opened)
    }

    @Test
    fun mutePickerOffersBothDurationsAndCancel() {
        val opened = mutableListOf<BotSettingsPage>()
        showOverview(opened)

        rule.onNodeWithTag("bot_profile_notification_mute").performScrollTo().performClick()
        rule.waitForIdle()

        rule.onNodeWithTag("bot_mute_one_hour").assertIsDisplayed()
        rule.onNodeWithTag("bot_mute_until_tomorrow").assertIsDisplayed()
        rule.onNodeWithTag("bot_mute_cancel").assertIsDisplayed()
        rule.onNodeWithTag("bot_mute_one_hour").performClick()
        rule.waitForIdle()

        verify(exactly = 1) { AuthManager.setBotNotificationMuteUntil(any(), any()) }
        assertEquals("mute does not navigate", emptyList<BotSettingsPage>(), opened)
    }

    @Test
    fun activeMuteShowsExpiryAndOneTapUnmute() {
        every { AuthManager.botNotificationMuteUntil(any(), any()) } returns
            System.currentTimeMillis() + 60 * 60 * 1000L
        val opened = mutableListOf<BotSettingsPage>()
        showOverview(opened)

        rule
            .onNodeWithTag("bot_profile_notification_unmute")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        rule.waitForIdle()

        verify(exactly = 1) { AuthManager.unmuteBotNotifications(any()) }
        assertEquals("unmute does not navigate", emptyList<BotSettingsPage>(), opened)
    }

    @Test
    fun providerMenuListsOnlyProviderEntriesAndRoutes() {
        val opened = mutableListOf<BotSettingsPage>()
        rule.setContent {
            HermesControlTheme {
                Surface {
                    BotProfileProviderMenu(onOpenPage = { opened += it }, onBack = {})
                }
            }
        }
        rule.waitForIdle()

        rule.onNode(hasText(s(R.string.grouped_provider))).assertIsDisplayed()
        val order =
            listOf(
                hasText(s(R.string.profile_page_model)),
                hasText(s(R.string.homie_speech_providers_title)),
                hasText(s(R.string.homie_memory_provider_title)),
                hasText(s(R.string.bot_settings_usage)),
            )
        val tops = order.map(::topOf)
        assertEquals("provider menu order", tops.sorted(), tops)

        for (id in profileOnlyLabels() + singleLabels()) {
            rule.onNode(hasText(s(id))).assertDoesNotExist()
        }

        val taps =
            listOf(
                s(R.string.profile_page_model) to BotSettingsPage.MODEL,
                s(R.string.homie_speech_providers_title) to BotSettingsPage.SPEECH,
                s(R.string.homie_memory_provider_title) to BotSettingsPage.MEMORY_PROVIDER,
                s(R.string.bot_settings_usage) to BotSettingsPage.ANALYTICS,
            )
        for ((label, page) in taps) {
            opened.clear()
            rule.onNode(hasText(label)).performScrollTo().performClick()
            rule.waitForIdle()
            assertEquals("provider tap $label", listOf(page), opened)
        }
    }

    @Test
    fun profileMenuListsOnlyProfileEntriesAndRoutes() {
        val opened = mutableListOf<BotSettingsPage>()
        rule.setContent {
            HermesControlTheme {
                Surface {
                    BotProfileProfileMenu(onOpenPage = { opened += it }, onBack = {})
                }
            }
        }
        rule.waitForIdle()

        rule.onNode(hasText(s(R.string.grouped_profile))).assertIsDisplayed()
        val order =
            listOf(
                hasText(s(R.string.bot_settings_routines)),
                hasText(s(R.string.screen_skills)),
                hasText(s(R.string.screen_memory)),
                hasText(s(R.string.bot_settings_personality)),
            )
        val tops = order.map(::topOf)
        assertEquals("profile menu order", tops.sorted(), tops)

        for (id in providerOnlyLabels() + singleLabels()) {
            rule.onNode(hasText(s(id))).assertDoesNotExist()
        }

        // Persönlichkeit keeps its old destination: BotSettingsPage.PROFILE -> ProfilesScreen.
        val taps =
            listOf(
                s(R.string.bot_settings_routines) to BotSettingsPage.ROUTINES,
                s(R.string.screen_skills) to BotSettingsPage.SKILLS,
                s(R.string.screen_memory) to BotSettingsPage.MEMORY,
                s(R.string.bot_settings_personality) to BotSettingsPage.PROFILE,
            )
        for ((label, page) in taps) {
            opened.clear()
            rule.onNode(hasText(label)).performScrollTo().performClick()
            rule.waitForIdle()
            assertEquals("profile tap $label", listOf(page), opened)
        }
    }

    @Test
    fun existingBotSettingsPagesKeepTheirNames() {
        assertEquals(
            listOf(
                "OVERVIEW",
                "PROFILE",
                "HISTORY",
                "GROUPS",
                "ROUTINES",
                "SKILLS",
                "MODEL",
                "SPEECH",
                "MEMORY_PROVIDER",
                "MEMORY",
                "PROJECTS",
                "ANALYTICS",
                "PROVIDER_MENU",
                "PROFILE_MENU",
            ),
            BotSettingsPage.entries.map { it.name },
        )
    }

    private fun providerOnlyLabels(): List<Int> =
        listOf(
            R.string.profile_page_model,
            R.string.homie_speech_providers_title,
            R.string.homie_memory_provider_title,
            R.string.bot_settings_usage,
        )

    private fun profileOnlyLabels(): List<Int> =
        listOf(
            R.string.bot_settings_routines,
            R.string.screen_skills,
            R.string.screen_memory,
            R.string.bot_settings_personality,
        )

    private fun singleLabels(): List<Int> =
        listOf(
            R.string.grouped_configure_bot,
            R.string.screen_history,
            R.string.group_list_title,
            R.string.screen_projects,
            R.string.grouped_notifications,
        )
}
