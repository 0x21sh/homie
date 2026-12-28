package com.m57.hermescontrol.ui.cron

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.test.platform.app.InstrumentationRegistry
import com.m57.hermescontrol.R
import com.m57.hermescontrol.theme.HermesControlTheme
import com.m57.hermescontrol.theme.ThemePreference
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

class RoutineEditorDeviceTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun light() = render(ThemePreference.LIGHT)

    @Test fun dark() = render(ThemePreference.DARK)

    private fun render(theme: ThemePreference) {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val imeShown = AtomicBoolean(false)
        // #81: match MainActivity so the decor does not consume IME insets on API 34.
        compose.runOnUiThread { compose.activity.enableEdgeToEdge() }
        compose.setContent {
            HermesControlTheme(themePreference = theme) {
                val imeBottom = WindowInsets.ime.getBottom(LocalDensity.current)
                SideEffect { imeShown.set(imeBottom > 0) }
                var draft by remember { mutableStateOf(CronJobEditorState(isOpen = true)) }
                RoutineEditor(
                    state = draft,
                    inboxSupported = true,
                    serverZone = "Asia/Kolkata",
                    zoneSample = null,
                    botName = "Test",
                    onPromptChange = { draft = draft.copy(prompt = it, name = suggestRoutineName(it)) },
                    onNameChange = { draft = draft.copy(name = it) },
                    onScheduleChange = { draft = draft.copy(schedule = it) },
                    onDeliverChange = { draft = draft.copy(deliver = it) },
                    onSave = {},
                    onDismiss = {},
                )
            }
        }

        fun capture(suffix: String) {
            val image = checkNotNull(instrumentation.uiAutomation.takeScreenshot())
            File(context.filesDir, "routine-${theme.name.lowercase()}-$suffix.png").outputStream().use {
                check(image.compress(Bitmap.CompressFormat.PNG, 100, it))
            }
        }
        compose.onNodeWithText(context.getString(R.string.routine_question_what)).assertIsDisplayed()
        capture("editor")
        val prompt = compose.onAllNodes(hasSetTextAction()).onFirst()
        prompt.performTouchInput { click() }
        compose.waitUntil(10_000) { imeShown.get() }
        prompt.performTextInput("Summarize my calendar")
        prompt.assertTextContains("Summarize my calendar")
        compose.onNodeWithText(context.getString(R.string.cron_edit_action_save)).assertIsDisplayed()
        capture("typing")
    }
}
