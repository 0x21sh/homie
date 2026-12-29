package com.m57.hermescontrol.ui.chat.components

import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.m57.hermescontrol.theme.HermesControlTheme
import com.m57.hermescontrol.ui.chat.SideChatTab
import com.m57.hermescontrol.ui.chat.SideChatsUi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@Config(application = android.app.Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SideChatTabStripTest {
    @get:Rule
    val rule = createComposeRule()

    private val tabs =
        SideChatsUi(
            rootSessionId = "main",
            sideChats =
                listOf(
                    SideChatTab(id = "side-1", title = "Steuer 2025"),
                    SideChatTab(id = "side-2", title = "Reise März"),
                ),
        )

    private fun render(
        currentSessionId: String = "main",
        canCreate: Boolean = true,
        onSelect: (String) -> Unit = {},
        onNew: () -> Unit = {},
        onRemove: (SideChatTab) -> Unit = {},
    ) {
        rule.setContent {
            HermesControlTheme {
                SideChatTabStrip(
                    tabs = tabs,
                    currentSessionId = currentSessionId,
                    canCreate = canCreate,
                    onSelect = onSelect,
                    onNew = onNew,
                    onRemove = onRemove,
                )
            }
        }
    }

    @Test
    fun `main chip is selected and tapping a side chat switches session`() {
        val selected = mutableListOf<String>()
        render(onSelect = { selected += it })

        rule.onNodeWithTag("side_chat_tab_main").assertIsSelected()
        rule.onNodeWithTag("side_chat_tab_side-2").performClick()

        assertEquals(listOf("side-2"), selected)
    }

    @Test
    fun `active side chat is the selected chip`() {
        render(currentSessionId = "side-1")

        rule.onNodeWithTag("side_chat_tab_side-1").assertIsSelected()
        rule.onNodeWithTag("side_chat_tab_main").assertIsNotSelected()
    }

    @Test
    fun `new chip creates a side chat`() {
        var created = 0
        render(onNew = { created += 1 })

        rule.onNodeWithTag("side_chat_tab_new").performClick()
        assertEquals(1, created)
    }

    @Test
    fun `new chip hides when three side chats exist`() {
        rule.setContent {
            HermesControlTheme {
                SideChatTabStrip(
                    tabs =
                        tabs.copy(
                            sideChats = tabs.sideChats + SideChatTab(id = "side-3", title = "Haus"),
                        ),
                    currentSessionId = "main",
                    canCreate = true,
                    onSelect = {},
                    onNew = {},
                    onRemove = {},
                )
            }
        }
        rule.onNodeWithTag("side_chat_tab_new").assertDoesNotExist()
    }

    @Test
    fun `long-pressing a side chat asks to remove it`() {
        val removed = mutableListOf<SideChatTab>()
        render(onRemove = { removed += it })

        rule.onNodeWithTag("side_chat_tab_side-1").performTouchInput { longClick() }

        assertEquals(1, removed.size)
        assertTrue(removed.single().id == "side-1")
    }
}
