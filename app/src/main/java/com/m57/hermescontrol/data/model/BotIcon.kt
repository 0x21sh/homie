package com.m57.hermescontrol.data.model

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

enum class BotIcon(
    val id: String,
    /** Fork (homie): dark figure that needs its own light disc and fills the avatar circle like a photo. */
    val onLightDisc: Boolean = false,
) {
    PAPER_FOLD("paper-fold"),
    ORANGE_SPIRAL("orange-spiral"),
    EMERALD_RIBBON("emerald-ribbon"),
    YELLOW_STAR("yellow-star"),
    BLUE_WAVE("blue-wave"),
    ULTRAVIOLET_GEM("ultraviolet-gem"),
    SCULPTED_PAPER_FOLD("sculpted-paper-fold"),
    SCULPTED_ORANGE_SPIRAL("sculpted-orange-spiral"),
    SCULPTED_EMERALD_RIBBON("sculpted-emerald-ribbon"),
    SCULPTED_YELLOW_STAR("sculpted-yellow-star"),
    SCULPTED_BLUE_WAVE("sculpted-blue-wave"),
    SCULPTED_ULTRAVIOLET_GEM("sculpted-ultraviolet-gem"),
    MATTE_COBALT_SHIELD("matte-cobalt-shield"),
    MATTE_CORAL_CAPSULE("matte-coral-capsule"),
    MATTE_LIME_ARCH("matte-lime-arch"),
    MATTE_AMBER_DIAMOND("matte-amber-diamond"),
    MATTE_VIOLET_CUBE("matte-violet-cube"),
    MATTE_TEAL_WAVE("matte-teal-wave"),

    // Fork (homie): v5 characters. Ids are stored on the server; append only.
    PIP("pip", onLightDisc = true),
    NEKO("neko", onLightDisc = true),
    SPARK("spark", onLightDisc = true),
    PULSE("pulse", onLightDisc = true),
    KUMA("kuma", onLightDisc = true),
    KIKI("kiki", onLightDisc = true),
    MOMO("momo", onLightDisc = true),
    TOBI("tobi", onLightDisc = true),
    FYNN("fynn", onLightDisc = true),
    LUMI("lumi", onLightDisc = true),
}

internal const val BOT_ICON_META_KEY = "hermes-mobile"

internal val ProfileInfo.iconMetadata: JsonObject?
    get() = ui_meta?.get(BOT_ICON_META_KEY) as? JsonObject

/** The icon somebody picked for this bot; one that a client only assigned automatically does not count. */
internal val ProfileInfo.storedIcon: BotIcon?
    get() {
        if (hasAutomaticIcon) return null
        val id = (iconMetadata?.get("icon_id") as? JsonPrimitive)?.contentOrNull
        return BotIcon.entries.firstOrNull { it.id == id }
    }

/**
 * Fork (homie): earlier versions and upstream give every bot without an icon the next free one (`icon_id` +
 * `icon_claim`, without [BOT_ICON_PREFER_KEY]). Since [iconMetadataFor] always writes [BOT_ICON_PREFER_KEY] (even
 * when false), any icon metadata missing that key is treated as automatic regardless of [iconRevision].
 */
private val ProfileInfo.hasAutomaticIcon: Boolean
    get() = iconMetadata?.containsKey(BOT_ICON_PREFER_KEY) != true

internal val ProfileInfo.iconClaim: String?
    get() = (iconMetadata?.get("icon_claim") as? JsonPrimitive)?.contentOrNull

/** Key inside the icon metadata: the user explicitly picked the preset icon, so it beats an uploaded photo. */
internal const val BOT_ICON_PREFER_KEY = "prefer_icon"

internal val ProfileInfo.prefersIcon: Boolean
    get() = storedIcon != null && (iconMetadata?.get(BOT_ICON_PREFER_KEY) as? JsonPrimitive)?.contentOrNull == "true"

internal val ProfileInfo.iconRevision: Int
    get() = ui_meta_revisions?.get(BOT_ICON_META_KEY) ?: 0

internal fun ProfileInfo.iconMetadataFor(
    icon: BotIcon,
    claim: String,
    preferIcon: Boolean = false,
): JsonObject =
    JsonObject(
        iconMetadata.orEmpty() +
            mapOf(
                "icon_id" to JsonPrimitive(icon.id),
                "icon_claim" to JsonPrimitive(claim),
                // Written even when false: the key marks the icon as picked, see [hasAutomaticIcon].
                BOT_ICON_PREFER_KEY to JsonPrimitive(preferIcon || prefersIcon),
            ),
    )

/** Icon metadata with the preference dropped, so a freshly uploaded photo is shown again. */
internal fun ProfileInfo.iconMetadataWithoutPreference(): JsonObject? =
    iconMetadata?.takeIf { prefersIcon }?.let { JsonObject(it - BOT_ICON_PREFER_KEY) }
