package com.m57.hermescontrol.ui.bots

import com.m57.hermescontrol.data.model.BOT_ICON_META_KEY
import com.m57.hermescontrol.data.model.BOT_ICON_PREFER_KEY
import com.m57.hermescontrol.data.model.BotIcon
import com.m57.hermescontrol.data.model.ProfileInfo
import com.m57.hermescontrol.data.model.iconMetadata
import com.m57.hermescontrol.data.model.iconMetadataFor
import com.m57.hermescontrol.data.model.prefersIcon
import com.m57.hermescontrol.data.model.storedIcon
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BotIconRosterTest {
    @Test
    fun hiddenClaimReservesSlotUntilOwnerDisappearsFromRoster() {
        val claimed = bot("hidden", BotIcon.PAPER_FOLD)
        val hidden =
            claimed.copy(
                ui_meta =
                    claimed.ui_meta.orEmpty() +
                        ("hermes-bots" to buildJsonObject { put("hidden", JsonPrimitive(true)) }),
            )
        val new = ProfileInfo("new")

        assertEquals(hidden, iconOwners(listOf(new, hidden))[BotIcon.PAPER_FOLD])
        assertNull(iconOwners(listOf(new))[BotIcon.PAPER_FOLD])
    }

    @Test
    fun collisionWinnerIsStableAcrossOrderAndRename() {
        val winner = bot("z", BotIcon.BLUE_WAVE, "a-claim")
        val loser = bot("a", BotIcon.BLUE_WAVE, "z-claim")
        val renamed = winner.copy(name = "renamed", previous_names = listOf("z"), display_name = "New title")

        assertEquals(mapOf(BotIcon.BLUE_WAVE to winner), iconOwners(listOf(loser, winner)))
        assertEquals(mapOf(BotIcon.BLUE_WAVE to renamed), iconOwners(listOf(renamed, loser)))
    }

    @Test
    fun renamedTargetKeepsItsClaimEvenWhenOldNameIsReused() {
        val original = bot("scout", BotIcon.BLUE_WAVE)
        val renamed = original.copy(name = "scout-new", previous_names = listOf("scout"))
        val replacement = bot("scout", BotIcon.EMERALD_RIBBON, "different-claim")

        assertEquals(renamed, findIconEditTarget(original, listOf(replacement, renamed)))
        assertNull(findIconEditTarget(original, listOf(replacement)))
        assertNull(
            findIconEditTarget(
                original,
                listOf(renamed.copy(ui_meta_revisions = mapOf(BOT_ICON_META_KEY to 3))),
            ),
        )
    }

    @Test
    fun automaticallyAssignedIconIsNeitherShownNorReserved() {
        // What earlier versions wrote without being asked: first revision, no preference key.
        val seeded = JsonObject(bot("automatic", BotIcon.PIP).iconMetadata.orEmpty() - BOT_ICON_PREFER_KEY)
        val automatic =
            ProfileInfo(
                name = "automatic",
                ui_meta = mapOf(BOT_ICON_META_KEY to seeded),
                ui_meta_revisions = mapOf(BOT_ICON_META_KEY to 1),
            )
        val picked = bot("picked", BotIcon.PIP, "z-claim")
        val state = BotsUiState(profiles = listOf(automatic, picked), avatarResolved = setOf("automatic", "picked"))

        assertNull(state.iconFor("automatic"))
        assertTrue(state.usesDefaultLogo("automatic"))
        assertEquals(BotIcon.PIP, state.iconFor("picked"))
        assertFalse(state.usesDefaultLogo("picked"))
    }

    @Test
    fun automaticallyAssignedIconAtHigherRevisionIsIgnoredUnlessPreferred() {
        val automatic =
            ProfileInfo(
                name = "default",
                ui_meta =
                    mapOf(
                        BOT_ICON_META_KEY to
                            buildJsonObject {
                                put("icon_id", JsonPrimitive(BotIcon.PAPER_FOLD.id))
                                put("icon_claim", JsonPrimitive("8db8ecc4-test-claim"))
                            },
                    ),
                ui_meta_revisions = mapOf(BOT_ICON_META_KEY to 10),
            )
        val preferred =
            automatic.copy(
                name = "picked",
                ui_meta =
                    mapOf(
                        BOT_ICON_META_KEY to
                            buildJsonObject {
                                put("icon_id", JsonPrimitive(BotIcon.PAPER_FOLD.id))
                                put("icon_claim", JsonPrimitive("8db8ecc4-test-claim"))
                                put(BOT_ICON_PREFER_KEY, JsonPrimitive(true))
                            },
                    ),
            )
        val state = BotsUiState(profiles = listOf(automatic, preferred), avatarResolved = setOf("default", "picked"))

        assertNull(automatic.storedIcon)
        assertNull(state.iconFor("default"))
        assertTrue(state.usesDefaultLogo("default"))

        assertEquals(BotIcon.PAPER_FOLD, preferred.storedIcon)
        assertTrue(preferred.prefersIcon)
        assertEquals(BotIcon.PAPER_FOLD, state.iconFor("picked"))
        assertFalse(state.usesDefaultLogo("picked"))
    }

    @Test
    fun iconPickedTogetherWithAPhotoStaysPicked() {
        val bot = ProfileInfo("new")
        val saved =
            bot.copy(
                ui_meta = mapOf(BOT_ICON_META_KEY to bot.iconMetadataFor(BotIcon.PIP, "claim", preferIcon = false)),
                ui_meta_revisions = mapOf(BOT_ICON_META_KEY to 1),
            )

        assertEquals(BotIcon.PIP, saved.storedIcon)
        assertFalse(saved.prefersIcon)
    }

    private fun bot(
        name: String,
        icon: BotIcon,
        claim: String = "claim",
    ): ProfileInfo {
        val bot = ProfileInfo(name)
        return bot.copy(
            ui_meta = mapOf(BOT_ICON_META_KEY to bot.iconMetadataFor(icon, claim)),
            ui_meta_revisions = mapOf(BOT_ICON_META_KEY to 2),
        )
    }
}
