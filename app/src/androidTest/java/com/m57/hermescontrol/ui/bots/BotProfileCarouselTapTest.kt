package com.m57.hermescontrol.ui.bots

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import com.m57.hermescontrol.theme.HermesControlTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** Taps go to the drawn avatar, which stands far from the page it belongs to. */
class BotProfileCarouselTapTest {
    @get:Rule
    val compose = createComposeRule()

    private val items = listOf("one", "two", "three", "four", "five").map { BotCarouselItem(it, it, null, null) }
    private var active by mutableStateOf("one")
    private var switching by mutableStateOf(false)
    private var finished by mutableIntStateOf(0)
    private val selected = mutableListOf<String>()

    private fun show() {
        compose.setContent {
            HermesControlTheme {
                BotProfileCarousel(
                    items = items,
                    activeName = active,
                    switching = switching,
                    finishedSwitches = finished,
                    onSelect = {
                        selected += it
                        active = it
                    },
                    onEdit = null,
                )
            }
        }
    }

    /** A real touch [offsetDp] right of the carousel centre, hit-tested like a finger. */
    private fun tapAt(offsetDp: Float) {
        compose.onNodeWithTag("bot_profile_carousel").performTouchInput {
            down(center.copy(x = center.x + offsetDp * density))
            up()
        }
        compose.waitForIdle()
    }

    private fun assertShown(name: String) {
        compose.onNodeWithTag("bot_profile_name").assertTextEquals(name)
    }

    @Test
    fun tapOnNeighbourSelectsIt() {
        show()

        tapAt(carouselOffset(1f))

        assertEquals(listOf("two"), selected)
        assertShown("two")

        tapAt(carouselOffset(-1f))

        assertEquals(listOf("two", "one"), selected)
        assertShown("one")
    }

    @Test
    fun tapOnSecondNeighbourSelectsOnlyThatBot() {
        show()

        tapAt(carouselOffset(2f))

        assertEquals(listOf("three"), selected)
        assertShown("three")
    }

    @Test
    fun swipeStillSelectsTheNextBot() {
        show()

        // Starts on the active avatar and covers less than one page, like a thumb.
        compose.onNodeWithTag("bot_profile_carousel").performTouchInput {
            swipe(center, center.copy(x = center.x - 140 * density), durationMillis = 300)
        }
        compose.waitForIdle()

        assertEquals(listOf("two"), selected)
        assertShown("two")
    }

    @Test
    fun swipeStartingOnANeighbourIsNotATap() {
        show()

        compose.onNodeWithTag("bot_profile_carousel").performTouchInput {
            val start = center.copy(x = center.x + carouselOffset(2f) * density)
            swipe(start, start.copy(x = start.x - 180 * density), durationMillis = 300)
        }
        compose.waitForIdle()

        assertEquals(listOf("two"), selected)
    }

    @Test
    fun tapOnTheActiveBotOrWhileSwitchingDoesNothing() {
        show()

        tapAt(0f)
        compose.runOnIdle { switching = true }
        compose.waitForIdle()
        tapAt(carouselOffset(1f))

        assertEquals(emptyList<String>(), selected)
        assertShown("one")
    }
}
