package com.m57.hermescontrol.data.local

import android.content.Context
import java.io.File

/**
 * Deletes what removed features left on the device. Runs on every start: without leftovers it
 * only checks a few file names, so it needs no "already done" marker.
 */
internal object RemovedFeatureCleanup {
    /** Preference files nothing reads any more. Never reuse one of these names. */
    internal val PREFERENCE_FILES =
        listOf(
            // Pet companion
            "hermes_pet_prefs",
            // Home-screen widgets
            "widget_ranges",
            "session_activity_widgets",
            "new_chat_widgets",
            // Profile lock (target profile and PIN hash)
            "profile_lock_policy",
        )

    fun run(context: Context) {
        val preferenceDir = File(context.applicationInfo.dataDir, "shared_prefs")
        PREFERENCE_FILES
            .filter { File(preferenceDir, "$it.xml").exists() || File(preferenceDir, "$it.xml.bak").exists() }
            .forEach { context.deleteSharedPreferences(it) }
        cleanCache(context.cacheDir)
    }

    /** Pet spritesheets and the photos taken as a template for a new pet. */
    internal fun cleanCache(cacheDir: File) {
        File(cacheDir, "pets").deleteRecursively()
        cacheDir
            .listFiles { file -> file.isFile && file.name.startsWith("pet_ref_") && file.name.endsWith(".jpg") }
            ?.forEach { it.delete() }
    }
}
