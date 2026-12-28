package com.m57.hermescontrol.ui.bots

import com.m57.hermescontrol.data.model.BOT_ICON_META_KEY
import com.m57.hermescontrol.data.model.BotIcon
import com.m57.hermescontrol.data.model.ProfileInfo
import com.m57.hermescontrol.data.model.iconMetadataFor
import com.m57.hermescontrol.data.model.iconMetadataWithoutPreference
import com.m57.hermescontrol.data.model.prefersIcon
import com.m57.hermescontrol.ui.common.resolvedBotAvatar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Regression: a preset picked in the icon dialog was saved but stayed hidden behind the uploaded photo. */
class BotIconPreferenceTest {
    private val photo = mapOf("bot" to "data:image/png;base64,AAAA")

    @Test
    fun seededIconStaysBehindPhoto() {
        val bot = bot(preferIcon = false)
        val state = BotsUiState(profiles = listOf(bot), avatarDataUrls = photo)

        assertNull(state.iconFor("bot"))
        assertEquals(photo["bot"], bot.resolvedBotAvatar(photo)?.image_url)
    }

    @Test
    fun pickedPresetBeatsPhotoEverywhere() {
        val bot = bot(preferIcon = true)
        val state = BotsUiState(profiles = listOf(bot), avatarDataUrls = photo)

        assertTrue(bot.prefersIcon)
        assertEquals(BotIcon.BLUE_WAVE, state.iconFor("bot"))
        assertNull(bot.resolvedBotAvatar(photo)?.image_url)
    }

    @Test
    fun reseedKeepsPreferenceAndPhotoUploadDropsIt() {
        val preferred = bot(preferIcon = true)
        val reseeded = preferred.iconMetadataFor(BotIcon.ORANGE_SPIRAL, "claim")
        val dropped = preferred.iconMetadataWithoutPreference()

        assertTrue(preferred.copy(ui_meta = mapOf(BOT_ICON_META_KEY to reseeded)).prefersIcon)
        assertFalse(preferred.copy(ui_meta = mapOf(BOT_ICON_META_KEY to dropped!!)).prefersIcon)
        assertEquals("blue-wave", dropped["icon_id"]?.toString()?.trim('"'))
        assertNull(bot(preferIcon = false).iconMetadataWithoutPreference())
    }

    private fun bot(preferIcon: Boolean): ProfileInfo {
        val bot = ProfileInfo("bot")
        return bot.copy(
            ui_meta = mapOf(BOT_ICON_META_KEY to bot.iconMetadataFor(BotIcon.BLUE_WAVE, "claim", preferIcon)),
            ui_meta_revisions = mapOf(BOT_ICON_META_KEY to 1),
        )
    }
}
