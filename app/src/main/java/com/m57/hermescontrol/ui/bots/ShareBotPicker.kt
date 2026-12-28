package com.m57.hermescontrol.ui.bots

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.m57.hermescontrol.BotHomeScreen
import com.m57.hermescontrol.NavigationController
import com.m57.hermescontrol.data.local.AuthManager
import com.m57.hermescontrol.share.ShareInbox

@Composable
internal fun ShareBotPickerEffect(
    hasToken: Boolean,
    homeShowsBots: Boolean = false,
) {
    val scope by AuthManager.dataScopeFlow.collectAsStateWithLifecycle()
    val destination = ShareInbox.destination
    LaunchedEffect(scope, destination) {
        ShareInbox.releaseIfScopeChanged(AuthManager.currentDataScope())
    }

    if (scope == null) return
    val choosing = hasToken && ShareInbox.pending != null && destination == null
    LaunchedEffect(choosing, homeShowsBots) {
        if (choosing && !homeShowsBots) {
            NavigationController.navigateTo(BotHomeScreen)
        }
    }
}
