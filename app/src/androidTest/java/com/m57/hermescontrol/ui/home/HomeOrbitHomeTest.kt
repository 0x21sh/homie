package com.m57.hermescontrol.ui.home

import android.content.Context
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.m57.hermescontrol.R
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Fork (homie): the Orbit home surfaces carry the working state as a ring, not as visible text. */
@RunWith(AndroidJUnit4::class)
class HomeOrbitHomeTest {
    @get:Rule
    val rule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun workingRow_showsThePreviewInsteadOfAWorkingLabel() {
        rule.setContent {
            OrbitAgentRow(
                state =
                    HomeBotRowState(
                        title = "Cody",
                        preview = "Letzte Antwort",
                        clock = "12:00",
                        isWorking = true,
                        waitingChats = 0,
                        unreadChats = 0,
                    ),
                menuLabel = "Menü",
                ringAngle = null,
                avatar = {},
                onClick = {},
            )
        }
        rule.onNode(hasText("…", substring = true)).assertDoesNotExist()
        rule.onNodeWithText("Letzte Antwort").assertIsDisplayed()
        rule
            .onNode(
                SemanticsMatcher.expectValue(
                    SemanticsProperties.StateDescription,
                    context.getString(R.string.bots_status_working),
                ),
            ).assertExists()
    }

    @Test
    fun workingHero_keepsTheDescriptionAndAnnouncesTheState() {
        rule.setContent {
            OrbitHeroSection(
                state =
                    HomeHeroState(
                        title = "Zero",
                        isWorking = true,
                        waitingChats = 0,
                        unreadChats = 0,
                        statusText = "Main bot",
                    ),
                ringAngle = null,
                menuLabel = "Menü",
                onClick = {},
                menu = { _, _ -> },
                avatar = {},
            )
        }
        rule.onNodeWithTag("home_hero_status", useUnmergedTree = true).assertIsDisplayed()
        rule.onNodeWithText("Main bot").assertIsDisplayed()
        rule.onNode(hasText("…", substring = true)).assertDoesNotExist()
        rule
            .onNode(
                SemanticsMatcher.expectValue(
                    SemanticsProperties.StateDescription,
                    context.getString(R.string.bots_status_working),
                ),
            ).assertExists()
    }
}
