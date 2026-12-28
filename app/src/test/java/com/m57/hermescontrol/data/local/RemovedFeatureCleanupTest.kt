package com.m57.hermescontrol.data.local

import android.content.Context
import android.content.pm.ApplicationInfo
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class RemovedFeatureCleanupTest {
    @get:Rule
    val folder = TemporaryFolder()

    private fun context(): Context {
        val dataDir = folder.root
        File(dataDir, "shared_prefs").mkdirs()
        File(dataDir, "cache").mkdirs()
        return mockk {
            every { applicationInfo } returns ApplicationInfo().apply { this.dataDir = dataDir.path }
            every { cacheDir } returns File(dataDir, "cache")
            every { deleteSharedPreferences(any()) } returns true
        }
    }

    @Test
    fun `leftovers of removed features are deleted and nothing else`() {
        val context = context()
        val preferences = File(folder.root, "shared_prefs")
        (RemovedFeatureCleanup.PREFERENCE_FILES + "auth_prefs").forEach {
            File(
                preferences,
                "$it.xml",
            ).writeText("<map/>")
        }
        val cache = File(folder.root, "cache")
        File(cache, "pets/abc").mkdirs()
        File(cache, "pets/abc/sheet.webp").writeText("x")
        File(cache, "pet_ref_123.jpg").writeText("x")
        File(cache, "photo.jpg").writeText("x")

        RemovedFeatureCleanup.run(context)

        RemovedFeatureCleanup.PREFERENCE_FILES.forEach { name ->
            verify(exactly = 1) { context.deleteSharedPreferences(name) }
        }
        verify(exactly = 0) { context.deleteSharedPreferences("auth_prefs") }
        assertEquals(listOf("photo.jpg"), cache.list()?.toList())
    }

    @Test
    fun `a clean install is left alone`() {
        val context = context()

        RemovedFeatureCleanup.run(context)

        verify(exactly = 0) { context.deleteSharedPreferences(any()) }
        assertTrue(File(folder.root, "cache").isDirectory)
    }
}
