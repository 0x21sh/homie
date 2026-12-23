package com.m57.hermescontrol.data.config

import com.m57.hermescontrol.util.LocaleContextWrapper
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.Locale

/** The language picked in settings must survive a process restart (DataStore round-trip). */
class AppLanguagePersistenceTest {
    private fun roundTrip(state: ServerStoreState): ServerStoreState =
        runBlocking {
            val out = ByteArrayOutputStream()
            ServerStoreSerializer.writeTo(state, out)
            ServerStoreSerializer.readFrom(ByteArrayInputStream(out.toByteArray()))
        }

    @Test
    fun selectedLanguageSurvivesRestart() {
        val base = ServerStoreSerializer.defaultValue
        assertEquals("de", roundTrip(base.copy(appLanguage = "de")).appLanguage)
        assertEquals("en", roundTrip(base.copy(appLanguage = "en")).appLanguage)
    }

    @Test
    fun storeWithoutLanguageFieldFallsBackToSystem() {
        val legacy = ServerStoreSerializer.defaultValue
        val restored =
            runBlocking { ServerStoreSerializer.readFrom(ByteArrayInputStream("{}".toByteArray())) }
        assertEquals(LocaleContextWrapper.SYSTEM_LANGUAGE, legacy.appLanguage)
        assertEquals(LocaleContextWrapper.SYSTEM_LANGUAGE, restored.appLanguage)
    }

    @Test
    fun persistedCodesResolveToMatchingLocale() {
        assertEquals("de", LocaleContextWrapper.localeForCode("de").language)
        assertEquals("en", LocaleContextWrapper.localeForCode("en").language)
        assertEquals(Locale.getDefault(), LocaleContextWrapper.localeForCode(LocaleContextWrapper.SYSTEM_LANGUAGE))
    }
}
