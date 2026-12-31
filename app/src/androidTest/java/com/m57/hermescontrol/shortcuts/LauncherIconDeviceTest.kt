package com.m57.hermescontrol.shortcuts

import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ShortcutManager
import android.os.Build
import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.m57.hermescontrol.BuildConfig
import com.m57.hermescontrol.MainActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LauncherIconDeviceTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    /** Alters the system launcher registration on a disposable emulator only. */
    @Test
    fun switchReopenAndRestoreKeepOneIconAndFreeActions() {
        assumeTrue(!BuildConfig.PLAY_DISTRIBUTION)
        assumeTrue(Build.HARDWARE.let { it.contains("ranchu") || it.contains("goldfish") })
        val store = LauncherIconStore(context)
        assertTrue(store.available)
        try {
            LauncherIcon.entries.forEach { icon ->
                assertTrue(store.selection.apply(icon))
                assertEquals(icon, LauncherIconStore(context).selection.active)
                val info = context.packageManager.getActivityInfo(icon.component(context), 0)
                assertEquals(icon.image, info.iconResource)
                assertEquals(MainActivity::class.java.name, info.targetActivity)
                assertStaticShortcuts(icon)
            }
        } finally {
            assertTrue(store.selection.apply(LauncherIcon.Default))
        }
        assertEquals(LauncherIcon.Default, LauncherIconStore(context).selection.active)
        assertStaticShortcuts(LauncherIcon.Default)
    }

    /** An update keeps the enabled state of a retired alias; it must read as the default icon and be switchable. */
    @Test
    fun retiredChoiceFallsBackToDefaultAndCanBeSwitched() {
        assumeTrue(Build.HARDWARE.let { it.contains("ranchu") || it.contains("goldfish") })
        val pm = context.packageManager
        val store = LauncherIconStore(context)
        try {
            LauncherIcon.Default.retiredComponents(context).forEach { retired ->
                assertTrue(store.selection.apply(LauncherIcon.Default))
                pm.setComponentEnabledSetting(
                    retired,
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                    PackageManager.DONT_KILL_APP,
                )
                pm.setComponentEnabledSetting(
                    LauncherIcon.Default.component(context),
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP,
                )
                assertEquals(LauncherIcon.Default, store.selection.active)
                assertEquals(retired, store.activeComponent)
                assertEquals(LauncherIcon.Default.image, pm.getActivityInfo(retired, 0).iconResource)
                assertTrue(store.selection.apply(LauncherIcon.BitcoinLight))
                assertEquals(LauncherIcon.BitcoinLight.component(context), store.activeComponent)
            }
        } finally {
            assertTrue(store.selection.apply(LauncherIcon.Default))
        }
    }

    /** A choice made before the zipper alias existed: updating must not leave two app entries. */
    @Test
    fun choiceFromBeforeTheZipperKeepsItsSingleEntry() {
        assumeTrue(Build.HARDWARE.let { it.contains("ranchu") || it.contains("goldfish") })
        val pm = context.packageManager
        val store = LauncherIconStore(context)
        val zipper = LauncherIcon.Zipper.component(context)
        val choices = LauncherIcon.Zipper.retiredComponents(context) + LauncherIcon.BitcoinLight.component(context)
        try {
            choices.forEach { choice ->
                assertTrue(store.selection.apply(LauncherIcon.BitcoinGrey))
                pm.setComponentEnabledSetting(
                    choice,
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                    PackageManager.DONT_KILL_APP,
                )
                pm.setComponentEnabledSetting(
                    LauncherIcon.BitcoinGrey.component(context),
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP,
                )
                pm.setComponentEnabledSetting(
                    zipper,
                    PackageManager.COMPONENT_ENABLED_STATE_DEFAULT,
                    PackageManager.DONT_KILL_APP,
                )
                assertEquals(null, store.activeComponent)
                store.removeDefaultNextToChoice()
                assertEquals(choice, store.activeComponent)
            }
        } finally {
            assertTrue(store.selection.apply(LauncherIcon.Default))
        }
    }

    private fun assertStaticShortcuts(icon: LauncherIcon) {
        val manager = requireNotNull(context.getSystemService(ShortcutManager::class.java))
        // The shortcut service handles package changes asynchronously.
        val deadline = SystemClock.uptimeMillis() + 10_000
        val expected = setOf("new_chat", "history", "live_call")
        val component = icon.component(context)
        while (SystemClock.uptimeMillis() < deadline) {
            val shortcuts = manager.manifestShortcuts.filter { it.activity == component && it.isEnabled }
            if (shortcuts.map { it.id }.toSet() == expected) {
                shortcuts.forEach {
                    val intent = requireNotNull(it.intent)
                    val target =
                        if (it.id == "live_call") {
                            com.m57.hermescontrol.livecall.LiveCallEntryActivity::class.java
                        } else {
                            MainActivity::class.java
                        }
                    assertEquals(Intent(context, target).component, intent.component)
                    assertNotNull(context.packageManager.resolveActivity(intent, 0))
                }
                return
            }
            SystemClock.sleep(100)
        }
        throw AssertionError("Expected all three enabled actions on $component")
    }
}
