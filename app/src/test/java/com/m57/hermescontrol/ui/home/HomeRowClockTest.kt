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
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.m57.hermescontrol.data.model.ProfileInfo
import com.m57.hermescontrol.data.model.ProfileSessionSummary
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Fork (homie): the row clock sits on the row centre line in the Halo and Classic home rows. */
@RunWith(AndroidJUnit4::class)
@Config(application = android.app.Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HomeRowClockTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun haloClock_withoutIndicator_sitsOnTheRowCentreLine() {
        showHaloRow(unreadChats = 0, waitingChats = 0)
        assertClockCentred(rowTag = "home_bot_row", clock = "12:00")
    }

    @Test
    fun haloClock_withUnreadDot_sitsOnTheRowCentreLine() {
        showHaloRow(unreadChats = 1, waitingChats = 0)
        assertClockCentred(rowTag = "home_bot_row", clock = "12:00")
        rule.onNodeWithTag("home_unread_dot", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun haloClock_withWaitingCount_sitsOnTheRowCentreLine() {
        showHaloRow(unreadChats = 0, waitingChats = 2)
        assertClockCentred(rowTag = "home_bot_row", clock = "12:00")
        rule.onNodeWithTag("home_waiting_count", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun haloClock_longNameAt320dpAndLargeFont_staysCentredAndUnclipped() {
        showHaloRow(
            fontScale = 2f,
            width = 320.dp,
            title = "Ein sehr langer Agentenname der unmöglich in die Zeile passt",
            unreadChats = 2,
            waitingChats = 0,
        )
        val clock = assertClockCentred(rowTag = "home_bot_row", clock = "12:00")
        val title =
            rule
                .onNodeWithText(
                    "Ein sehr langer Agentenname der unmöglich in die Zeile passt",
                    useUnmergedTree = true,
                ).getUnclippedBoundsInRoot()
        assertTrue("title right ${title.right} must stop before clock ${clock.left}", title.right <= clock.left)
    }

    @Test
    fun classicClock_withoutIndicator_sitsOnTheRowCentreLine() {
        val stamp = showClassicRow(unreadChats = 0)
        assertClockCentred(rowTag = "home_classic_bot_row", clock = stamp)
    }

    @Test
    fun classicClock_withUnreadBadge_sitsOnTheRowCentreLine() {
        val stamp = showClassicRow(unreadChats = 2)
        assertClockCentred(rowTag = "home_classic_bot_row", clock = stamp)
        rule.onNodeWithTag("home_unread_count", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun classicClock_longNameAt320dpAndLargeFont_staysCentredAndUnclipped() {
        val title = "Ein sehr langer Agentenname der unmöglich in die Zeile passt"
        val stamp = showClassicRow(fontScale = 2f, width = 320.dp, title = title, unreadChats = 1)
        val clock = assertClockCentred(rowTag = "home_classic_bot_row", clock = stamp)
        val titleBounds = rule.onNodeWithText(title, useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertTrue(
            "title right ${titleBounds.right} must stop before clock ${clock.left}",
            titleBounds.right <= clock.left,
        )
        rule.onNodeWithTag("home_unread_dot", useUnmergedTree = true).assertIsDisplayed()
    }

    private fun assertClockCentred(
        rowTag: String,
        clock: String,
    ): androidx.compose.ui.unit.DpRect {
        val row = rule.onNodeWithTag(rowTag).getUnclippedBoundsInRoot()
        val clockBounds =
            rule
                .onNodeWithText(
                    clock,
                    useUnmergedTree = true,
                ).assertIsDisplayed()
                .getUnclippedBoundsInRoot()
        val rowCentre = (row.top.value + row.bottom.value) / 2f
        val clockCentre = (clockBounds.top.value + clockBounds.bottom.value) / 2f
        assertTrue(
            "clock centre $clockCentre vs row centre $rowCentre",
            kotlin.math.abs(clockCentre - rowCentre) < 1f,
        )
        assertTrue("clock left ${clockBounds.left} inside row", clockBounds.left >= row.left)
        assertTrue("clock right ${clockBounds.right} inside row ${row.right}", clockBounds.right <= row.right)
        return clockBounds
    }

    private fun showHaloRow(
        fontScale: Float = 1f,
        width: androidx.compose.ui.unit.Dp = 390.dp,
        title: String = "Cody",
        unreadChats: Int = 0,
        waitingChats: Int = 0,
    ) {
        rule.setContent {
            val base = LocalDensity.current
            MaterialTheme {
                Box(Modifier.width(width)) {
                    CompositionLocalProvider(LocalDensity provides Density(base.density, fontScale)) {
                        HomeBotRow(
                            state =
                                HomeBotRowState(
                                    title = title,
                                    preview = "Letzte Antwort",
                                    clock = "12:00",
                                    isWorking = false,
                                    waitingChats = waitingChats,
                                    unreadChats = unreadChats,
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

    private fun showClassicRow(
        fontScale: Float = 1f,
        width: androidx.compose.ui.unit.Dp = 390.dp,
        title: String = "Cody",
        unreadChats: Int = 0,
    ): String {
        val stamp = formatBotTime(System.currentTimeMillis() / 1000.0)
        val profile =
            ProfileInfo(
                name = "cody",
                display_name = title,
                last_session =
                    ProfileSessionSummary(
                        id = "s1",
                        preview = "Letzte Antwort",
                        last_active =
                            System.currentTimeMillis() / 1000.0,
                    ),
            )
        rule.setContent {
            val base = LocalDensity.current
            MaterialTheme {
                Box(Modifier.width(width)) {
                    CompositionLocalProvider(LocalDensity provides Density(base.density, fontScale)) {
                        BotRow(
                            profile = profile,
                            avatar = null,
                            mobileIcon = null,
                            photoPending = false,
                            avatarMotion = null,
                            isWorking = false,
                            unreadChats = unreadChats,
                            ringAngle = null,
                            onClick = {},
                        )
                    }
                }
            }
        }
        return stamp
    }
}
