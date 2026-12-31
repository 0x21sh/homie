package com.m57.hermescontrol.data.local

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.m57.hermescontrol.theme.AppDesign
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Fork (homie): the SharedPreferences seam keeps its own file and falls back for bad values. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class AppDesignPersistenceTest {
    @Test
    fun freshInstallStartsInClassicWithoutWritingAPreference() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("homie_app_design", Context.MODE_PRIVATE)

        AppDesignStore.init(context)

        assertEquals(AppDesign.CLASSIC, AppDesignStore.design.value)
        assertFalse(prefs.contains("app_design"))
    }

    @Test
    fun retiredDesignPreferenceFallsBackToClassicOnStartup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("homie_app_design", Context.MODE_PRIVATE)
        val retiredDesignId = listOf("grok", "gemini").joinToString("_")
        prefs.edit().putString("app_design", retiredDesignId).commit()

        AppDesignStore.init(context)

        assertEquals(AppDesign.CLASSIC, AppDesignStore.design.value)
        assertEquals(retiredDesignId, prefs.getString("app_design", null))
    }

    @Test
    fun missingUnknownAndSavedDesignsAreHandledInTheOwnPrefsFile() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("homie_app_design", Context.MODE_PRIVATE)
        val persistence = SharedPreferencesAppDesignPersistence(context)

        assertEquals(AppDesign.CLASSIC, persistence.load())

        prefs.edit().putString("app_design", "orbit").commit()
        assertEquals(AppDesign.ORBIT, persistence.load())

        prefs.edit().putString("app_design", "no-such-design").commit()
        assertEquals(AppDesign.CLASSIC, persistence.load())

        prefs.edit().putString("app_design", "classic").commit()
        assertEquals(AppDesign.CLASSIC, persistence.load())

        persistence.save(AppDesign.ORBIT)
        assertEquals(AppDesign.ORBIT, SharedPreferencesAppDesignPersistence(context).load())
        assertEquals("orbit", prefs.getString("app_design", null))

        persistence.save(AppDesign.CLASSIC)
        assertEquals(AppDesign.CLASSIC, SharedPreferencesAppDesignPersistence(context).load())
        assertEquals("classic", prefs.getString("app_design", null))
    }
}
