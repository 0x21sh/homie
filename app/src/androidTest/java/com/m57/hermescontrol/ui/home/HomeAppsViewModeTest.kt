package com.m57.hermescontrol.ui.home

import android.content.Context
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.local.AppViewMode
import com.m57.hermescontrol.data.local.AppViewModePersistence
import com.m57.hermescontrol.data.local.AppViewModeStore
import com.m57.hermescontrol.theme.HermesControlTheme
import com.m57.hermescontrol.ui.viewmode.ProvideAppViewMode
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Fork (homie): the apps sheet looks and behaves the same in the simple and in the advanced view. */
@RunWith(AndroidJUnit4::class)
class HomeAppsViewModeTest {
    @get:Rule
    val rule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val settings = context.getString(R.string.screen_settings)
    private val kanban = context.getString(R.string.screen_kanban)
    private val history = context.getString(R.string.screen_history)

    private val apps =
        object : HomeAppsVisibilityPersistence {
            var saved: Set<String>? = setOf("screen_settings", "screen_kanban")

            override fun load(): Set<String>? = saved

            override fun save(ids: Set<String>) {
                saved = ids
            }
        }

    private fun open(mode: AppViewMode) {
        AppViewModeStore.attach(
            object : AppViewModePersistence {
                override fun load(): AppViewMode = mode

                override fun save(mode: AppViewMode) = Unit
            },
        )
        HomeAppsVisibilityStore.attach(apps)
        rule.setContent {
            HermesControlTheme { ProvideAppViewMode { HomeAppsSheet(onDismiss = {}) } }
        }
        rule.waitUntil(10_000) { settings in labels() }
        rule.waitForIdle()
    }

    /** The process-wide stores go back to what the app has saved. */
    @After
    fun restoreStores() {
        AppViewModeStore.init(context)
        HomeAppsVisibilityStore.init(context)
    }

    private fun tiles() =
        rule.onAllNodes(
            // The profile tile has a tag of its own and only exists while a server is set up.
            hasTestTag("home_app_tile").or(hasTestTag("home_apps_edit_tile")),
        )

    private fun labels(): List<String> =
        tiles().fetchSemanticsNodes().map { node ->
            node.config
                .getOrNull(SemanticsProperties.Text)
                ?.joinToString { it.text }
                .orEmpty()
        }

    private fun click(tag: String) {
        rule.onNodeWithTag("home_apps_sheet").performScrollToNode(hasTestTag(tag))
        rule.onNodeWithTag(tag).performClick()
        rule.waitForIdle()
    }

    private fun toggle(label: String) {
        val tile = hasTestTag("home_apps_edit_tile").and(hasText(label))
        rule.onNodeWithTag("home_apps_sheet").performScrollToNode(tile)
        rule.onNode(tile).performClick()
        rule.waitForIdle()
    }

    private fun sheetPixels(): IntArray {
        val bitmap = rule.onNodeWithTag("home_apps_sheet").captureToImage().asAndroidBitmap()
        return IntArray(bitmap.width * bitmap.height).also {
            bitmap.getPixels(it, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        }
    }

    /** An outline would colour the outermost pixels of a tile differently from its fill. */
    private fun assertNoOutline() {
        val inside = with(rule.density) { 4.dp.roundToPx() }
        val count = tiles().fetchSemanticsNodes().size
        assertTrue(count > 0)
        for (index in 0 until count) {
            val pixels =
                tiles()[index]
                    .captureToImage()
                    .asAndroidBitmap()
            val y = pixels.height / 2
            val fill = pixels.getPixel(inside, y)
            for (x in 0 until inside) {
                assertEquals("outline on tile $index at x=$x", fill, pixels.getPixel(x, y))
            }
        }
    }

    @Test
    fun advancedViewKeepsTheChosenAppsAndThePencil() {
        open(AppViewMode.ADVANCED)
        assertEquals(listOf(settings, kanban), labels())
        assertNoOutline()

        click("home_apps_more")
        assertTrue(history in labels())
        assertNoOutline()
        click("home_apps_more")

        click("home_apps_edit")
        toggle(history)
        click("home_apps_edit_done")
        assertEquals(listOf(settings, kanban, history), labels())
    }

    @Test
    fun switchingTheViewChangesNothingInTheSheet() {
        open(AppViewMode.SIMPLE)
        val simple = sheetPixels()

        AppViewModeStore.setAdvanced(true)
        rule.waitForIdle()
        assertEquals(listOf(settings, kanban), labels())
        assertTrue("sheet differs between the views", simple.contentEquals(sheetPixels()))

        click("home_apps_edit")
        toggle(history)
        click("home_apps_edit_done")

        // Back to the simple view and a restart of the store: the choice made above is still there.
        AppViewModeStore.setAdvanced(false)
        HomeAppsVisibilityStore.attach(apps)
        rule.waitForIdle()
        assertEquals(listOf(settings, kanban, history), labels())
    }
}
