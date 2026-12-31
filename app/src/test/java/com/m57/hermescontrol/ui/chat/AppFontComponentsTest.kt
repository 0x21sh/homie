package com.m57.hermescontrol.ui.chat

import android.app.Application
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.m57.hermescontrol.theme.AppDesign
import com.m57.hermescontrol.theme.AppFont
import com.m57.hermescontrol.theme.ChatReadingTypography
import com.m57.hermescontrol.theme.HermesControlTheme
import com.m57.hermescontrol.theme.ThemePreference
import com.m57.hermescontrol.ui.bots.BotsViewModel
import com.m57.hermescontrol.ui.chat.components.CodeBlockCard
import com.m57.hermescontrol.ui.common.ActionProgressController
import com.m57.hermescontrol.ui.common.ActionProgressDialog
import com.m57.hermescontrol.ui.common.ActionProgressPhase
import com.m57.hermescontrol.ui.common.ActionProgressState
import com.m57.hermescontrol.ui.home.HomeGroup
import com.m57.hermescontrol.ui.home.HomeGroupsSection
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@Config(application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AppFontComponentsTest {
    @get:Rule
    val rule = createComposeRule()

    private fun layoutOf(text: String): TextLayoutResult {
        val layouts = mutableListOf<TextLayoutResult>()
        rule
            .onNodeWithText(text, substring = true, useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        return layouts.single()
    }

    private fun verifyLiveFont(
        vararg texts: String,
        content: @Composable () -> Unit,
    ) {
        var font by mutableStateOf(AppFont.STANDARD)
        var design by mutableStateOf(AppDesign.CLASSIC)
        var mode by mutableStateOf(ThemePreference.LIGHT)
        rule.setContent {
            HermesControlTheme(appDesign = design, appFont = font, themePreference = mode, content = content)
        }
        for (appDesign in listOf(AppDesign.CLASSIC, AppDesign.ORBIT)) {
            for (theme in listOf(ThemePreference.LIGHT, ThemePreference.DARK)) {
                for (selection in listOf(AppFont.STANDARD, AppFont.MANROPE, AppFont.MONOSPACE)) {
                    rule.runOnIdle {
                        design = appDesign
                        mode = theme
                        font = selection
                    }
                    texts.forEach { text ->
                        val layout = layoutOf(text).layoutInput
                        val label = "$text / $appDesign / $theme / ${selection.displayName}"
                        assertEquals(label, selection.family, layout.style.fontFamily)
                        layout.text.spanStyles.mapNotNull { it.item.fontFamily }.forEach { family ->
                            assertEquals(label, selection.family, family)
                        }
                    }
                }
            }
        }
    }

    @Test
    fun toolBubbleHeaderAndSummaryFollowLiveFont() {
        val payload = """{"args":{"path":"/repo/src/Main.kt","offset":1,"limit":2},"result":{"content":"code"}}"""
        verifyLiveFont("Read Main.kt L1-2", "/repo/src/Main.kt") {
            ToolBubble(
                ChatMessage(
                    role = MessageRole.TOOL,
                    content = payload,
                    toolName = "read_file",
                    toolStatus = ToolStatus.COMPLETED,
                ),
            )
        }
    }

    @Test
    fun fencedCodeBlockFollowsLiveFont() =
        verifyLiveFont("val answer = 42") {
            CodeBlockCard(code = "val answer = 42", language = "kotlin", onCopy = {})
        }

    @Test
    fun chatMarkdownProseAndInlineCodeFollowLiveFont() =
        verifyLiveFont("Run task now") {
            ChatReadingTypography {
                MarkdownText("Run `task` now", textColor = MaterialTheme.colorScheme.onSurface)
            }
        }

    @Test
    fun actionDialogTitleAndLogFollowLiveFont() {
        val controller = mockk<ActionProgressController>(relaxed = true)
        every { controller.state } returns
            MutableStateFlow(
                ActionProgressState(
                    visible = true,
                    phase = ActionProgressPhase.SUCCEEDED,
                    lines = listOf("Log output"),
                ),
            )
        verifyLiveFont("Action status", "Log output") {
            ActionProgressDialog(controller = controller, title = "Action status")
        }
    }

    @Test
    fun homeRoomRowFollowsLiveFont() {
        val bots = mockk<BotsViewModel>(relaxed = true)
        val room = HomeGroup(name = "Project room", memberCount = 2, lastActivity = 0.0, roomId = "room")
        verifyLiveFont("Project room") {
            HomeGroupsSection(
                groups = listOf(room),
                unread = emptyMap(),
                error = null,
                expanded = true,
                onToggle = {},
                canDeleteHosted = false,
                disbandingRoomIds = emptySet(),
                viewModel = bots,
            )
        }
    }
}
