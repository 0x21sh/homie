package com.m57.hermescontrol.ui.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.m57.hermescontrol.R
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Fork (homie): the Orbit top bar has no brand mark, search sits left, and the row clock is centred. */
@RunWith(AndroidJUnit4::class)
class HomeOrbitTopBarAndClockTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun topBar_hasNoBrandMark_andSearchIsTheLeftmostAction() {
        rule.setContent {
            MaterialTheme {
                Box(Modifier.width(360.dp)) {
                    OrbitTopBar(
                        searchActive = false,
                        onSearchActiveChange = {},
                        hasHiddenBots = true,
                        showHidden = false,
                        onToggleHidden = {},
                        showCompose = false,
                        onNewMessage = {},
                        onCreate = {},
                    )
                }
            }
        }
        rule.onNodeWithText("Homie").assertDoesNotExist()
        rule
            .onNodeWithContentDescription(
                ApplicationProvider
                    .getApplicationContext<android.content.Context>()
                    .getString(R.string.home_search_chats),
            ).assertExists()
        val searchNode = rule.onNodeWithTag("orbit_search_button").assertIsDisplayed()
        val search = searchNode.getUnclippedBoundsInRoot()
        val hidden = rule.onNodeWithTag("home_hidden_button").assertIsDisplayed().getUnclippedBoundsInRoot()
        val create = rule.onNodeWithTag("home_create_button").assertIsDisplayed().getUnclippedBoundsInRoot()
        // Material's 40dp icon button expands its touch target to 48dp; assert the target, not the draw box.
        val touch = searchNode.fetchSemanticsNode().touchBoundsInRoot
        val touchWidth = with(rule.density) { touch.width.toDp() }
        val touchHeight = with(rule.density) { touch.height.toDp() }
        assertTrue("search touch width $touchWidth", touchWidth >= 48.dp)
        assertTrue("search touch height $touchHeight", touchHeight >= 48.dp)
        assertTrue("search ${search.left} must be left of hidden ${hidden.left}", search.left < hidden.left)
        assertTrue("hidden ${hidden.left} must be left of create ${create.left}", hidden.left < create.left)
        assertTrue("create right ${create.right}", create.right <= 360.dp)
    }

    @Test
    fun clock_sitsOnTheRowCentreLine() {
        showRow(fontScale = 1f, width = 390.dp)
        val row = rule.onNodeWithTag("orbit_agent_row").getUnclippedBoundsInRoot()
        val clock = rule.onNodeWithText("12:00", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val rowCentre = (row.top.value + row.bottom.value) / 2f
        val clockCentre = (clock.top.value + clock.bottom.value) / 2f
        assertTrue("clock centre $clockCentre vs row centre $rowCentre", kotlin.math.abs(clockCentre - rowCentre) < 1f)
        assertTrue("clock right ${clock.right} inside row ${row.right}", clock.right <= row.right)
    }

    @Test
    fun longName_at320dpAndLargeFont_clockStaysCentredAndUnclipped() {
        showRow(
            fontScale = 2f,
            width = 320.dp,
            title = "Ein sehr langer Agentenname der unmöglich in die Zeile passt",
        )
        val row = rule.onNodeWithTag("orbit_agent_row").getUnclippedBoundsInRoot()
        val title =
            rule
                .onNodeWithText("Ein sehr langer Agentenname der unmöglich in die Zeile passt", useUnmergedTree = true)
                .getUnclippedBoundsInRoot()
        val clock = rule.onNodeWithText("12:00", useUnmergedTree = true).assertIsDisplayed().getUnclippedBoundsInRoot()
        val rowCentre = (row.top.value + row.bottom.value) / 2f
        val clockCentre = (clock.top.value + clock.bottom.value) / 2f
        assertTrue("clock centre $clockCentre vs row centre $rowCentre", kotlin.math.abs(clockCentre - rowCentre) < 1f)
        assertTrue("clock left ${clock.left} inside row", clock.left >= row.left)
        assertTrue("clock right ${clock.right} inside row ${row.right}", clock.right <= row.right)
        assertTrue("title right ${title.right} must stop before clock ${clock.left}", title.right <= clock.left)
    }

    private fun showRow(
        fontScale: Float,
        width: androidx.compose.ui.unit.Dp,
        title: String = "Cody",
    ) {
        rule.setContent {
            val base = LocalDensity.current
            MaterialTheme {
                Box(Modifier.width(width)) {
                    CompositionLocalProvider(LocalDensity provides Density(base.density, fontScale)) {
                        OrbitAgentRow(
                            state =
                                HomeBotRowState(
                                    title = title,
                                    preview = "Letzte Antwort",
                                    clock = "12:00",
                                    isWorking = false,
                                    waitingChats = 0,
                                    unreadChats = 1,
                                ),
                            menuLabel = "Menü",
                            ringAngle = null,
                            avatar = {},
                            onClick = {},
                        )
                    }
                }
            }
        }
    }
}
