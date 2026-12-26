package com.m57.hermescontrol.ui.cron

import android.graphics.Bitmap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.platform.app.InstrumentationRegistry
import com.m57.hermescontrol.R
import com.m57.hermescontrol.theme.HermesControlTheme
import com.m57.hermescontrol.theme.ThemePreference
import org.junit.Rule
import org.junit.Test
import java.io.File

class RoutineEditorDeviceTest {
    @get:Rule val compose = createComposeRule()

    @Test fun light() = render(ThemePreference.LIGHT)

    @Test fun dark() = render(ThemePreference.DARK)

    private fun render(theme: ThemePreference) {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        compose.setContent {
            HermesControlTheme(themePreference = theme) {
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
        val prompt = compose.onNodeWithText(context.getString(R.string.routine_what_hint))
        prompt.performClick()
        prompt.performTextInput("Summarize my calendar")
        instrumentation.waitForIdleSync()
        capture("typing")
    }
}
