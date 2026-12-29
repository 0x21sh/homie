package com.m57.hermescontrol.ui.home

import androidx.lifecycle.viewModelScope
import com.m57.hermescontrol.data.local.AuthManager
import com.m57.hermescontrol.data.local.DataScope
import com.m57.hermescontrol.data.ws.CronInboxBadgeStore
import com.m57.hermescontrol.data.ws.CronInboxProfile
import com.m57.hermescontrol.data.ws.CronInboxSource
import com.m57.hermescontrol.data.ws.HomeCronInboxStore
import com.m57.hermescontrol.data.ws.INBOX_LIST_LIMIT
import com.m57.hermescontrol.data.ws.WsCronInboxSource
import com.m57.hermescontrol.ui.bots.BotsViewModel
import com.m57.hermescontrol.ui.bots.connectionOwner
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Fork (homie): "Alle als gelesen markieren" of the long-press menu on the home inbox icon. Marks every
 * unread inbox message of every profile read, the same scope the dot on the icon counts. Runs in the view
 * model, so opening the inbox right after the tap does not cut it short; [failedMessage] is shown once if
 * anything stayed unread.
 */
internal fun markHomeInboxRead(
    viewModel: BotsViewModel,
    profiles: List<CronInboxProfile>,
    failedMessage: String,
) {
    val owner = viewModel.uiState.value.connectionOwner ?: return
    viewModel.viewModelScope.launch(Dispatchers.IO) {
        val requestScope = { AuthManager.currentDataScope()?.takeIf { it.connectionOwner() == owner } }
        val complete = markAllInboxRead(WsCronInboxSource, profiles.map { it.name }, requestScope)
        val scope = requestScope() ?: return@launch
        if (complete) {
            // Clear the dot at once instead of waiting for the next inbox poll.
            HomeCronInboxStore.publish(owner, profiles.map { it.copy(unreadCount = 0) })
            CronInboxBadgeStore.publish(scope, supported = true, unreadCount = 0)
        } else {
            viewModel.showToast(failedMessage)
        }
    }
}

/**
 * Marks every unread inbox message of [profiles] read. One failing profile or item does not stop the
 * rest; false when anything stayed unread or the connection changed mid-run.
 */
internal suspend fun markAllInboxRead(
    source: CronInboxSource,
    profiles: List<String>,
    requestScope: () -> DataScope?,
): Boolean {
    var complete = true
    for (name in profiles) {
        if (requestScope() == null) return false
        val items =
            try {
                source.list(profile = name, limit = INBOX_LIST_LIMIT).items
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                complete = false
                continue
            }
        for (item in items) {
            if (!item.unread) continue
            if (requestScope() == null) return false
            try {
                val receipt = source.markRead(profile = name, sessionId = item.sessionId, read = true)
                if (receipt.unread) complete = false
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                complete = false
            }
        }
    }
    return complete
}
