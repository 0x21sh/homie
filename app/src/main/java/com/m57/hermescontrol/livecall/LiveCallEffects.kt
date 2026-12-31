package com.m57.hermescontrol.livecall

import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.m57.hermescontrol.ChatScreen
import com.m57.hermescontrol.NavigationController
import com.m57.hermescontrol.R
import com.m57.hermescontrol.applock.LocalAppLockController
import com.m57.hermescontrol.data.local.AuthManager
import com.m57.hermescontrol.data.remote.ApiClient
import com.m57.hermescontrol.data.remote.NetworkResult
import com.m57.hermescontrol.data.remote.safeApiRead
import com.m57.hermescontrol.data.session.ProfileSwitchCoordinator
import com.m57.hermescontrol.data.ws.ConnectionStatus
import com.m57.hermescontrol.data.ws.HermesWsClient
import com.m57.hermescontrol.ui.bots.BotIconGateway
import com.m57.hermescontrol.ui.bots.connectionOwner
import com.m57.hermescontrol.ui.bots.openBotChat
import com.m57.hermescontrol.ui.chat.ChatViewModel
import com.m57.hermescontrol.ui.chat.components.shouldShowLiveCallButton
import com.m57.hermescontrol.ui.common.resolvedOpenSessionId
import com.m57.hermescontrol.voice.live.VoiceLiveCallController
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first

@Composable
private fun admitted(): Boolean {
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    return lifecycle == Lifecycle.State.RESUMED && LocalAppLockController.current
        ?.session
        ?.policy
        ?.blocked == false
}

@Composable
internal fun LiveCallNavigationEffect(
    hasToken: Boolean,
    inChat: Boolean,
) {
    val request = CallRequest.pending ?: return
    val context = LocalContext.current
    val foreground = admitted()
    val target = request.target
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { request.consume() }

    fun unavailable() {
        if (request.consume()) Toast.makeText(context, R.string.live_call_unavailable, Toast.LENGTH_SHORT).show()
    }
    LaunchedEffect(request) {
        delay(request.remainingMs)
        unavailable()
    }
    LaunchedEffect(request, hasToken, foreground, target, inChat) {
        if (!hasToken || (target != null && !inChat)) {
            request.consume()
            return@LaunchedEffect
        }
        if (!foreground || target != null) return@LaunchedEffect
        if (VoiceLiveCallController.onHangUp != null || request.remainingMs <= 0) return@LaunchedEffect unavailable()
        val owner = AuthManager.currentDataScope() ?: return@LaunchedEffect unavailable()
        HermesWsClient.connectionStatus.first { it == ConnectionStatus.CONNECTED }
        if (AuthManager.currentDataScope() != owner) return@LaunchedEffect unavailable()
        val profiles =
            BotIconGateway(owner).roster()?.profiles ?: run {
                val result = safeApiRead { ApiClient.hermesApi.getProfiles(owner) }
                (result as? NetworkResult.Success)?.data?.profiles.orEmpty()
            }
        val bot = resolveCallBot(owner, request.widget, profiles) ?: return@LaunchedEffect unavailable()
        if (CallRequest.pending !== request || request.remainingMs <= 0 || AuthManager.currentDataScope() != owner ||
            VoiceLiveCallController.onHangUp != null
        ) {
            return@LaunchedEffect unavailable()
        }
        if (bot.name != owner.activeProfileId &&
            ProfileSwitchCoordinator.switchProfile(bot.name, owner.connectionOwner()) !is NetworkResult.Success
        ) {
            return@LaunchedEffect unavailable()
        }
        val active = owner.copy(activeProfileId = bot.name)
        if (CallRequest.pending !== request ||
            AuthManager.currentDataScope() != active
        ) {
            return@LaunchedEffect unavailable()
        }
        request.target = CallTarget(active, bot.resolvedOpenSessionId()?.takeIf(String::isNotBlank))
        openBotChat(active, bot)
    }
}

/** Wait for the same scope, transcript and live engine as a manual tap. Never send the draft. */
@Composable
internal fun StartRequestedCall(
    viewModel: ChatViewModel,
    navigating: Boolean,
    recording: Boolean,
    onStart: () -> Unit,
) {
    val request = CallRequest.pending ?: return
    val target = request.target ?: return
    val context = LocalContext.current
    val foreground = admitted()
    val lock = LocalAppLockController.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(request, target, foreground, navigating, recording) {
        if (!foreground || navigating) return@LaunchedEffect
        viewModel.uiState.first { it.isConnected && target.matches(it, AuthManager.currentDataScope()) }
        viewModel.voiceLiveStatusOwner.first { it == target.owner }
        val state = viewModel.uiState.value
        if (!request.consume()) return@LaunchedEffect
        if (request.remainingMs <= 0 || lifecycle.currentState != Lifecycle.State.RESUMED ||
            lock?.session?.policy?.blocked != false ||
            NavigationController.backStack?.lastOrNull() != ChatScreen ||
            !target.matches(state, AuthManager.currentDataScope()) ||
            viewModel.timelineState.value.isHistorical || viewModel.voiceLiveState.value.isActive
        ) {
            return@LaunchedEffect
        }
        if (shouldShowLiveCallButton(
                state.isConnected,
                viewModel.voiceLiveStatus.value,
                recording,
                state.isTranscribingVoiceNote,
            )
        ) {
            onStart()
        } else {
            Toast.makeText(context, R.string.voice_live_unavailable, Toast.LENGTH_SHORT).show()
        }
    }
}
