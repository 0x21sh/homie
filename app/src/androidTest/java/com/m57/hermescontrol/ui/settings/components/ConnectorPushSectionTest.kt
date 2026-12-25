package com.m57.hermescontrol.ui.settings.components

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.MediumTest
import androidx.test.platform.app.InstrumentationRegistry
import com.m57.hermescontrol.R
import com.m57.hermescontrol.notification.push.ConnectorAvailability
import com.m57.hermescontrol.notification.push.ConnectorPushUiStatus
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@MediumTest
class ConnectorPushSectionTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    private var relayUrl by mutableStateOf("")
    private var pairCalls = 0

    private fun string(id: Int) = InstrumentationRegistry.getInstrumentation().targetContext.getString(id)

    private fun show(paired: Boolean) {
        composeTestRule.setContent {
            ConnectorPushSection(
                profileName = "default",
                status =
                    ConnectorPushUiStatus(
                        availability = ConnectorAvailability.AVAILABLE,
                        localPaired = paired,
                    ),
                relayUrlInput = relayUrl,
                onRelayUrlInputChange = { relayUrl = it },
                onPair = { pairCalls++ },
                onUnpair = {},
                onRefresh = {},
                onPairAll = { pairCalls++ },
            )
        }
    }

    private fun fieldText(): String? =
        composeTestRule
            .onNode(hasSetTextAction())
            .fetchSemanticsNode()
            .config
            .getOrNull(SemanticsProperties.EditableText)
            ?.text

    @Test
    fun emptyFieldShowsExampleWithoutFocusAndBlocksPairing() {
        show(paired = false)

        composeTestRule
            .onNodeWithText(string(R.string.settings_connector_push_relay_placeholder), useUnmergedTree = true)
            .assertIsDisplayed()
        assertEquals("", fieldText())
        for (label in listOf(R.string.settings_connector_push_pair, R.string.homie_push_pair_all)) {
            composeTestRule.onNodeWithText(string(label)).assertIsNotEnabled().performClick()
        }
        assertEquals("", relayUrl)
        assertEquals(0, pairCalls)
    }

    @Test
    fun typedAddressReachesTheCallerAndEnablesPairing() {
        show(paired = false)

        composeTestRule.onNode(hasSetTextAction()).performTextInput("https://relay.typed.test")
        composeTestRule.waitForIdle()

        assertEquals("https://relay.typed.test", relayUrl)
        composeTestRule.onNodeWithText(string(R.string.settings_connector_push_pair)).assertIsEnabled()
    }

    @Test
    fun storedRelayArrivingLaterIsShownAndCanBePaired() {
        show(paired = true)

        relayUrl = "https://relay.stored.test"
        composeTestRule.waitForIdle()

        assertEquals("https://relay.stored.test", fieldText())
        composeTestRule.onNodeWithText(string(R.string.settings_connector_push_repair)).assertIsEnabled()
    }
}
