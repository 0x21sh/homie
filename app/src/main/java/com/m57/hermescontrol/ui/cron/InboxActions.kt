package com.m57.hermescontrol.ui.cron

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import com.m57.hermescontrol.NavigationController
import com.m57.hermescontrol.data.local.AuthManager
import com.m57.hermescontrol.data.local.DataScope
import com.m57.hermescontrol.data.remote.NetworkResult
import com.m57.hermescontrol.data.session.ProfileSwitchCoordinator
import com.m57.hermescontrol.data.ws.InboxAttentionItem
import com.m57.hermescontrol.data.ws.contract.InboxItem
import com.m57.hermescontrol.profilelock.ProfileLock
import com.m57.hermescontrol.ui.bots.connectionOwner

/** Hides [item] and offers one undo; the delete is final once the snackbar is gone. */
internal suspend fun SnackbarHostState.deleteInboxItemWithUndo(
    viewModel: CronJobsViewModel,
    item: InboxItem,
    message: String,
    undoLabel: String,
) {
    viewModel.requestInboxDelete(item)
    // One undo at a time: a newer delete settles the previous one now.
    currentSnackbarData?.dismiss()
    val result =
        showSnackbar(
            message = message,
            actionLabel = undoLabel,
            withDismissAction = true,
            duration = SnackbarDuration.Short,
        )
    if (result == SnackbarResult.ActionPerformed) {
        viewModel.undoInboxDelete(item.sessionId)
    } else {
        viewModel.commitInboxDelete(item.sessionId)
    }
}

/** Opens the waiting chat behind [item]. False: the profile switch failed. Null: no longer applicable. */
internal suspend fun openInboxAttention(
    item: InboxAttentionItem,
    connectionOwner: DataScope?,
): Boolean? {
    if (connectionOwner == null ||
        AuthManager.currentDataScope()?.connectionOwner() != connectionOwner ||
        !ProfileLock.allowsActiveProfile(item.profile.name)
    ) {
        return null
    }
    val result = ProfileSwitchCoordinator.switchProfile(item.profile.name, expectedConnection = connectionOwner)
    val target = AuthManager.currentDataScope()
    if (result !is NetworkResult.Success ||
        target?.connectionOwner() != connectionOwner ||
        target.activeProfileId != item.profile.name ||
        ProfileLock.isLocked
    ) {
        return false
    }
    NavigationController.openChatAttention(item.sessionId, target, item.approvalId)
    return true
}
