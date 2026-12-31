package com.m57.hermescontrol.ui.bots

import com.m57.hermescontrol.NavigationController
import com.m57.hermescontrol.data.local.DataScope
import com.m57.hermescontrol.data.model.ProfileInfo
import com.m57.hermescontrol.ui.common.resolvedOpenSessionId

/**
 * Opens [profile]'s newest chat in [owner]'s scope, or a fresh chat when it has none. Shared by the
 * home screen and the share picker, so both land in a real session that can take staged content.
 *
 * Navigation happens immediately from the session id already present on the profile. The former
 * `sessions` fetch gated the screen switch behind a network round-trip (up to 1.5 s) after the
 * haptic tap; the bot list's own refresh keeps that id current.
 */
internal fun openBotChat(
    owner: DataScope,
    profile: ProfileInfo,
) {
    val sessionId = profile.resolvedOpenSessionId()
    if (!sessionId.isNullOrBlank()) {
        NavigationController.openChatSession(sessionId, scope = owner)
    } else {
        NavigationController.openNewChat(returnToList = true, scope = owner)
    }
}
