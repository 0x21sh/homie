package com.m57.hermescontrol.ui.home

import androidx.lifecycle.viewModelScope
import com.m57.hermescontrol.data.local.AuthManager
import com.m57.hermescontrol.data.local.DataScope
import com.m57.hermescontrol.data.model.SessionInfo
import com.m57.hermescontrol.data.remote.ApiClient
import com.m57.hermescontrol.data.remote.HermesApiService
import com.m57.hermescontrol.data.remote.NetworkResult
import com.m57.hermescontrol.data.remote.safeApiRead
import com.m57.hermescontrol.data.session.SessionReadMarker
import com.m57.hermescontrol.profilelock.ProfileLock
import com.m57.hermescontrol.ui.bots.BotsViewModel
import com.m57.hermescontrol.ui.bots.connectionOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Largest page the backend serves. */
private const val MARK_ALL_PAGE_SIZE = 100

/**
 * Fork (homie): "Mark all as read" of the long-press menu. Runs in the view model, so opening a chat right
 * after the tap does not cut it short; [failedMessage] is shown once if anything stayed unread.
 */
internal fun markBotChatsRead(
    viewModel: BotsViewModel,
    profile: String,
    untrackedSince: Double,
    failedMessage: String,
) {
    val owner = viewModel.uiState.value.connectionOwner ?: return
    if (!ProfileLock.allowsActiveProfile(profile)) return
    viewModel.viewModelScope.launch(Dispatchers.IO) {
        val complete =
            markAllUnreadChatsRead(
                api = ApiClient.hermesApi,
                marker = SessionReadMarker.shared,
                profile = profile,
                untrackedSince = untrackedSince,
                requestScope = { AuthManager.currentDataScope()?.takeIf { it.connectionOwner() == owner } },
            )
        if (!complete) viewModel.showToast(failedMessage)
    }
}

/**
 * Marks every chat of [profile] read that Home counts as unread ([hasSharedUnread]), including those older
 * than the few newest the status poll looks at. False when a page could not be read or a chat not be marked.
 */
internal suspend fun markAllUnreadChatsRead(
    api: HermesApiService,
    marker: SessionReadMarker,
    profile: String,
    untrackedSince: Double?,
    requestScope: () -> DataScope?,
): Boolean {
    val sessions = mutableListOf<SessionInfo>()
    var listed = true
    var offset = 0
    while (true) {
        val scope = requestScope() ?: return false
        val result =
            safeApiRead {
                api.getSessions(limit = MARK_ALL_PAGE_SIZE, offset = offset, scope = scope, profile = profile)
            }
        val page = (result as? NetworkResult.Success)?.data
        if (page == null) {
            listed = false
            break
        }
        sessions += page.sessions
        offset += MARK_ALL_PAGE_SIZE
        if (page.sessions.isEmpty() || offset >= page.total) break
    }
    val localReads = marker.localReads.value
    val unread =
        sessions
            .filter { hasSharedUnread(listOf(it), localReads, untrackedSince = untrackedSince) }
            .mapTo(linkedSetOf()) { it.id }
    return marker.markAllRead(unread, profile, requestScope) == 0 && listed
}
