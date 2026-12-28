package com.m57.hermescontrol.shortcuts

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build

internal class LauncherIconStore(
    private val context: Context,
) {
    private val pm = context.packageManager
    private val aliases: Map<ComponentName, LauncherIcon> =
        LauncherIcon.entries
            .flatMap { icon -> (listOf(icon.component(context)) + icon.retiredComponents(context)).map { it to icon } }
            .toMap()

    // Aliases are registered in the main manifest for every build. Check all of them to
    // avoid attempting a partial switch on a build that cannot preserve a launcher entry.
    val available: Boolean by lazy {
        aliases.keys.all {
            try {
                pm.getActivityInfo(it, PackageManager.MATCH_DISABLED_COMPONENTS)
                true
            } catch (_: PackageManager.NameNotFoundException) {
                false
            }
        }
    }

    val selection = LauncherIconSelection({ enabled().map(aliases::getValue) }, ::switch)

    /** The alias that owns the launcher entry; for a retired choice this is not the icon's own component. */
    val activeComponent: ComponentName? get() = enabled().singleOrNull()

    /**
     * Versions before 1.1.0 did not know the zipper alias, so a choice made there never switched it off. Now that
     * the manifest enables it, it would show up as a second app entry next to that choice: the choice wins.
     */
    fun removeDefaultNextToChoice() {
        val (chosen, byManifest) =
            enabled().partition {
                pm.getComponentEnabledSetting(it) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            }
        if (chosen.isEmpty()) return
        byManifest.forEach { pm.setComponentEnabledSetting(it, enabledState(false), SWITCH_FLAGS) }
    }

    private fun enabled(): List<ComponentName> {
        if (!available) return emptyList()
        val launchers =
            pm
                .queryIntentActivities(
                    Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setPackage(context.packageName),
                    0,
                ).map { it.activityInfo.name }
                .toSet()
        return aliases.keys.filter { it.className in launchers }
    }

    private fun switch(icon: LauncherIcon) {
        check(available)
        val before = enabled()
        val target = icon.component(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.setComponentEnabledSettings(
                aliases.keys.map { component ->
                    PackageManager.ComponentEnabledSetting(component, enabledState(component == target), SWITCH_FLAGS)
                },
            )
        } else {
            // Enable first so the app is never left without a launcher if the operation fails.
            // If an OEM rejects a later write, try to restore the previous sole launcher.
            try {
                switchSequentially(target)
            } catch (failure: RuntimeException) {
                before.singleOrNull()?.let { runCatching { switchSequentially(it) } }
                throw failure
            }
        }
        ShortcutRefreshEvents.refresh()
    }

    private fun switchSequentially(target: ComponentName) {
        pm.setComponentEnabledSetting(target, enabledState(true), SWITCH_FLAGS)
        aliases.keys.filter { it != target }.forEach {
            pm.setComponentEnabledSetting(it, enabledState(false), SWITCH_FLAGS)
        }
    }

    private fun enabledState(enabled: Boolean): Int =
        if (enabled) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED

    private companion object {
        // Flush the component settings before returning so process death or reboot is not
        // allowed to lose a selection that the UI already reported as applied. SYNCHRONOUS
        // is available from API 30; older Android persists component settings asynchronously.
        val SWITCH_FLAGS =
            PackageManager.DONT_KILL_APP or
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) PackageManager.SYNCHRONOUS else 0
    }
}
