package com.m57.hermescontrol.ui.common

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.m57.hermescontrol.data.local.AuthManager
import com.m57.hermescontrol.theme.HermesControlTheme
import io.mockk.every
import io.mockk.mockkObject
import io.mockk.unmockkObject
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Fork (homie): guards Settings → General „Haptic feedback" as one global switch.
 *
 * On: a tap on a foundation clickable, on an Expressive button and on a Material chip each play
 * exactly one click haptic. Off: no haptic escapes — not from the central gate, not from a direct
 * `LocalHapticFeedback` call in upstream code, not from the haptic wrappers.
 */
@RunWith(AndroidJUnit4::class)
@Config(application = android.app.Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AppHapticsTest {
    @get:Rule
    val rule = createComposeRule()

    private val setting = MutableStateFlow(true)
    private val haptics = mutableListOf<HapticFeedbackType>()
    private var localHaptic: HapticFeedback? = null
    private var clicks = 0

    private val fakeHaptic =
        object : HapticFeedback {
            override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
                haptics += hapticFeedbackType
            }
        }

    @Before
    fun setUp() {
        mockkObject(AuthManager)
        every { AuthManager.hapticFeedbackEnabledFlow } returns setting
    }

    @After
    fun tearDown() {
        unmockkObject(AuthManager)
    }

    private fun render() {
        rule.setContent {
            CompositionLocalProvider(LocalHapticFeedback provides fakeHaptic) {
                HermesControlTheme {
                    val haptic = LocalHapticFeedback.current
                    SideEffect { localHaptic = haptic }
                    Column {
                        androidx.compose.foundation.layout.Box(
                            Modifier.testTag("row").clickable { clicks++ },
                        )
                        ExpressiveButton(onClick = { clicks++ }, modifier = Modifier.testTag("button")) {
                            Text("A")
                        }
                        HapticFilterChip(
                            selected = false,
                            onClick = { clicks++ },
                            label = { Text("Chip") },
                            modifier = Modifier.testTag("chip"),
                        )
                    }
                }
            }
        }
        rule.waitForIdle()
    }

    @Test
    fun settingOnEveryInteractionPlaysOneClick() {
        render()

        rule.onNodeWithTag("row").performClick()
        rule.onNodeWithTag("button").performClick()
        rule.onNodeWithTag("chip").performClick()
        rule.waitForIdle()

        assertEquals(3, clicks)
        assertEquals(
            listOf(
                HapticFeedbackType.ContextClick,
                HapticFeedbackType.ContextClick,
                HapticFeedbackType.ContextClick,
            ),
            haptics,
        )
    }

    @Test
    fun settingOffSilencesEveryHapticPath() {
        render()
        setting.value = false
        rule.waitForIdle()

        rule.onNodeWithTag("row").performClick()
        rule.onNodeWithTag("button").performClick()
        rule.onNodeWithTag("chip").performClick()
        rule.runOnIdle {
            // A raw upstream call site that does not know about the setting.
            localHaptic?.performHapticFeedback(HapticFeedbackType.ContextClick)
            localHaptic?.performHapticFeedback(HapticFeedbackType.LongPress)
        }
        rule.waitForIdle()

        assertEquals(3, clicks)
        assertTrue("no haptic while the setting is off, got $haptics", haptics.isEmpty())
    }

    @Test
    fun togglingBackOnWorksWithoutRecompositionOfCallSites() {
        render()
        setting.value = false
        rule.waitForIdle()
        rule.onNodeWithTag("row").performClick()
        rule.waitForIdle()
        assertTrue(haptics.isEmpty())

        setting.value = true
        rule.waitForIdle()
        rule.onNodeWithTag("row").performClick()
        rule.waitForIdle()
        assertEquals(1, haptics.size)
    }
}
