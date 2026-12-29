package com.m57.hermescontrol.livecall

import com.m57.hermescontrol.data.local.DataScope
import com.m57.hermescontrol.data.model.ProfileInfo
import com.m57.hermescontrol.shortcuts.shortcutScopeId
import com.m57.hermescontrol.ui.bots.connectionOwner
import com.m57.hermescontrol.ui.chat.ChatUiState
import kotlinx.serialization.Serializable

@Serializable
internal data class WidgetBot(
    val connection: String,
    val name: String,
    val title: String,
)

internal fun resolveCallBot(
    current: DataScope,
    widget: WidgetBot?,
    bots: List<ProfileInfo>,
): ProfileInfo? {
    if (widget != null && widget.connection != shortcutScopeId(current.connectionOwner())) return null
    // The local active profile is the last selection on this device, not the gateway's default.
    val name = widget?.name ?: current.activeProfileId
    return bots.singleOrNull { it.name == name }
}

internal data class CallTarget(
    val owner: DataScope,
    val session: String?,
) {
    fun matches(
        state: ChatUiState,
        current: DataScope?,
    ): Boolean =
        owner == current && state.composerScope == owner && !state.isReadOnlyTranscript &&
            if (session == null) state.isDraftSession else state.isSessionReady && session == state.currentSessionId
}
