package com.m57.hermescontrol.ui.settings.components

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.MediumTest
import androidx.test.platform.app.InstrumentationRegistry
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.update.AppUpdateState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@MediumTest
class AboutSectionUpdateTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun manualCheckDisablesRefreshAndRequiresConfirmationForDownload() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val refresh = context.getString(R.string.settings_about_update_refresh)
        val later = context.getString(R.string.update_dialog_action_later)
        val install = context.getString(R.string.settings_about_update_action)
        val offer = AppUpdateState.UpdateAvailable("v99.0.0", "https://example.com/homie.apk", 1024)
        val state = mutableStateOf<AppUpdateState>(AppUpdateState.Idle)
        var completeCheck: ((AppUpdateState) -> Unit)? = null
        var checkCount = 0
        var downloadCount = 0

        composeTestRule.setContent {
            AboutSection(
                updateState = state.value,
                onCheckUpdate = { onResult ->
                    checkCount++
                    state.value = AppUpdateState.Checking
                    completeCheck = onResult
                },
                onStartUpdate = { downloadCount++ },
            )
        }

        repeat(2) { attempt ->
            composeTestRule.onNodeWithText(refresh).performClick()
            composeTestRule.onNodeWithText(refresh).assertIsNotEnabled()
            composeTestRule.runOnIdle {
                assertEquals(attempt + 1, checkCount)
                state.value = offer
                checkNotNull(completeCheck)(offer)
            }

            val title = context.getString(R.string.settings_about_update_confirm, offer.latestTag)
            composeTestRule.onNode(hasText(title) and hasAnyAncestor(isDialog())).assertIsDisplayed()
            composeTestRule.runOnIdle { assertEquals(0, downloadCount) }
            val action = if (attempt == 0) later else install
            composeTestRule.onNode(hasText(action) and hasAnyAncestor(isDialog())).performClick()
            composeTestRule.onNode(isDialog()).assertDoesNotExist()
        }
        composeTestRule.runOnIdle { assertEquals(1, downloadCount) }
    }
}
