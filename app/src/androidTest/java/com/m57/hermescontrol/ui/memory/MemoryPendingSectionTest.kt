package com.m57.hermescontrol.ui.memory

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import com.m57.hermescontrol.data.model.PendingMemoryItem
import com.m57.hermescontrol.theme.HermesControlTheme
import org.junit.Rule
import org.junit.Test

/** A review answered far down a long list must not leave its message off screen. */
class MemoryPendingSectionTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private var error by mutableStateOf<String?>(null)
    private var gone by mutableIntStateOf(0)
    private var reviews by mutableIntStateOf(0)

    @Test
    fun eachAnsweredReviewScrollsToItsMessage() {
        val items = (1..8).map { PendingMemoryItem(id = "id$it", target = "memory", summary = "add $it") }
        compose.setContent {
            HermesControlTheme {
                Column(Modifier.height(400.dp).verticalScroll(rememberScrollState())) {
                    MemoryPendingSection(
                        items = items,
                        error = error,
                        goneCount = gone,
                        reviewCount = reviews,
                        enabled = true,
                        onReview = { _, _ -> },
                        onReviewAll = { _, _ -> },
                    )
                }
            }
        }
        val lowest = compose.onNodeWithTag("memory_pending_approve_id8")

        lowest.performScrollTo()
        compose.runOnIdle {
            error = "id8: entry changed"
            reviews++
        }
        compose.onNodeWithTag("memory_pending_error").assertIsDisplayed()

        // The same refusal again, while the message never left the composition.
        lowest.performScrollTo()
        compose.onNodeWithTag("memory_pending_error").assertIsNotDisplayed()
        compose.runOnIdle { reviews++ }
        compose.onNodeWithTag("memory_pending_error").assertIsDisplayed()

        lowest.performScrollTo()
        compose.runOnIdle {
            error = null
            gone = 1
            reviews++
        }
        compose.onNodeWithTag("memory_pending_error").assertIsDisplayed()
    }
}
