package com.m57.hermescontrol.ui.home

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.m57.hermescontrol.data.ws.contract.InboxItem
import com.m57.hermescontrol.theme.AppDesign
import com.m57.hermescontrol.theme.HermesControlTheme
import com.m57.hermescontrol.theme.ThemePreference
import com.m57.hermescontrol.ui.inbox.InboxMessageMenu
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Fork (homie): long-press menus keep the same entries, order, test tags and enabled states in the
 * Classic design as in Halo. Only the sheet look follows the design.
 */
@RunWith(AndroidJUnit4::class)
@Config(application = android.app.Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ClassicLongPressMenuParityTest {
    @get:Rule
    val rule = createComposeRule()

    private val message =
        InboxItem(
            sessionId = "s1",
            jobId = "job-1",
            jobName = "Morning brief",
            deliveredAt = 1_700_000_000.0,
            preview = "All good",
            unread = true,
            running = false,
        )

    private fun showBotMenu(
        design: AppDesign,
        hasUnread: Boolean = true,
        showNewGroup: Boolean = true,
        onAction: (HomeBotMenuAction) -> Unit = {},
    ) {
        rule.setContent {
            HermesControlTheme(themePreference = ThemePreference.DARK, appDesign = design) {
                HomeBotContextMenu(
                    expanded = true,
                    onDismiss = {},
                    title = "Zero",
                    isPinned = false,
                    isHidden = false,
                    hasUnread = hasUnread,
                    showNewGroup = showNewGroup,
                    onAction = onAction,
                )
            }
        }
        rule.waitForIdle()
    }

    private fun botMenuTags(): List<String> =
        rule
            .onAllNodes(
                SemanticsMatcher("home_bot_menu row") { node ->
                    val tag =
                        if (node.config.contains(SemanticsProperties.TestTag)) {
                            node.config[SemanticsProperties.TestTag]
                        } else {
                            null
                        }
                    tag?.startsWith("home_bot_menu_") == true
                },
            ).fetchSemanticsNodes()
            .map { it.config[SemanticsProperties.TestTag] }

    @Test
    fun botMenu_classicHasTheSameEntriesAndOrderAsHalo() {
        var design by mutableStateOf(AppDesign.GROK_GEMINI)
        rule.setContent {
            HermesControlTheme(themePreference = ThemePreference.DARK, appDesign = design) {
                HomeBotContextMenu(
                    expanded = true,
                    onDismiss = {},
                    title = "Zero",
                    isPinned = false,
                    isHidden = false,
                    hasUnread = true,
                    showNewGroup = true,
                    onAction = {},
                )
            }
        }
        rule.waitForIdle()
        val halo = botMenuTags()
        assertTrue("Halo must offer the live call entry", "home_bot_menu_live_call" in halo)

        design = AppDesign.CLASSIC
        rule.waitForIdle()
        val classic = botMenuTags()
        assertEquals(halo, classic)
        assertEquals(
            listOf(
                "home_bot_menu_live_call",
                "home_bot_menu_new_session",
                "home_bot_menu_new_group",
                "home_bot_menu_sessions",
                "home_bot_menu_mark_all_read",
                "home_bot_menu_profile",
                "home_bot_menu_pin",
                "home_bot_menu_hide",
            ),
            classic,
        )
    }

    @Test
    fun botMenu_liveCallRunsTheSameActionInClassic() {
        val fired = mutableListOf<HomeBotMenuAction>()
        showBotMenu(AppDesign.CLASSIC) { fired += it }
        rule.onNodeWithTag("home_bot_menu_live_call").performClick()
        assertEquals(listOf(HomeBotMenuAction.LIVE_CALL), fired)
    }

    @Test
    fun botMenu_markAllReadKeepsItsEnabledStateInClassic() {
        showBotMenu(AppDesign.CLASSIC, hasUnread = true)
        rule.onNodeWithTag("home_bot_menu_mark_all_read").assertIsEnabled()
    }

    @Test
    fun botMenu_markAllReadIsDisabledWithoutUnreadInClassic() {
        showBotMenu(AppDesign.CLASSIC, hasUnread = false)
        rule.onNodeWithTag("home_bot_menu_mark_all_read").assertIsNotEnabled()
    }

    @Test
    fun inboxMenu_classicShowsTheSameEntriesWithTheSameTags() {
        rule.setContent {
            HermesControlTheme(themePreference = ThemePreference.DARK, appDesign = AppDesign.CLASSIC) {
                InboxMessageMenu(
                    item = message,
                    readPending = false,
                    onDismiss = {},
                    onToggleRead = {},
                    onDelete = {},
                )
            }
        }
        rule.waitForIdle()
        rule.onNodeWithTag("inbox_message_menu").assertExists()
        rule.onNodeWithTag("inbox_message_toggle_read").assertIsEnabled()
        rule.onNodeWithTag("inbox_message_delete").assertIsEnabled()
        rule.onNodeWithText("Morning brief").assertExists()
    }
}
