package com.m57.hermescontrol

import android.app.Application
import android.os.Build
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.gif.AnimatedImageDecoder
import coil3.gif.GifDecoder
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.crossfade
import com.m57.hermescontrol.data.local.AgentBubbleStyle
import com.m57.hermescontrol.data.local.AgentDisplayName
import com.m57.hermescontrol.data.local.AuthManager
import com.m57.hermescontrol.data.local.BotAvatarDiskCache
import com.m57.hermescontrol.data.local.ComposerDraftStore
import com.m57.hermescontrol.data.local.ComposerKeyboardBehavior
import com.m57.hermescontrol.data.local.RemovedFeatureCleanup
import com.m57.hermescontrol.data.local.SessionListCacheStore
import com.m57.hermescontrol.data.local.SharedTicketsProjectSelection
import com.m57.hermescontrol.data.remote.CertificateImageInterceptor
import com.m57.hermescontrol.data.remote.ClientCertificates
import com.m57.hermescontrol.data.remote.MediaDataSourceProvider
import com.m57.hermescontrol.data.remote.NetworkMonitor
import com.m57.hermescontrol.data.remote.ServerCaRestrictions
import com.m57.hermescontrol.data.remote.ServerTrust
import com.m57.hermescontrol.data.session.ChatReadCursorStore
import com.m57.hermescontrol.data.session.PinnedMessageStore
import com.m57.hermescontrol.data.session.SessionAttentionStore
import com.m57.hermescontrol.data.session.SessionAttentionTracker
import com.m57.hermescontrol.notification.NotificationEnrollmentCleanup
import com.m57.hermescontrol.notification.TurnCorrelationTracker
import com.m57.hermescontrol.notification.startCronBackgroundAlerts
import com.m57.hermescontrol.notification.startDetachedReplyAlerts
import com.m57.hermescontrol.share.SHARE_INBOX_DIRECTORY
import com.m57.hermescontrol.shortcuts.LauncherShortcuts
import com.m57.hermescontrol.ui.chat.ChatSendStore
import com.m57.hermescontrol.ui.chat.cleanStalePastedImages
import com.m57.hermescontrol.widget.StatusWidgets
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class HermesControlApp :
    Application(),
    SingletonImageLoader.Factory {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        val startupTimeMs = System.currentTimeMillis()
        appScope.launch(Dispatchers.IO) {
            cleanStalePastedImages(cacheDir, startupTimeMs)
            cleanStalePastedImages(cacheDir, startupTimeMs, SHARE_INBOX_DIRECTORY)
            RemovedFeatureCleanup.run(this@HermesControlApp)
        }
        ServerTrust.initialize(this)
        ServerCaRestrictions.initialize(this)
        ClientCertificates.initialize(this)
        AuthManager.init(this)
        appScope.launch(Dispatchers.IO) {
            AuthManager.initializationState.first { it == AuthManager.InitializationState.Ready }
            try {
                ChatSendStore.get(this@HermesControlApp, AuthManager.outboxPreferences())
            } catch (e: Exception) {
                android.util.Log.w("HermesControlApp", "Could not load chat outbox: ${e.javaClass.simpleName}")
            }
        }
        AgentDisplayName.init(this)
        AgentBubbleStyle.init(this)
        ComposerKeyboardBehavior.init(this)
        com.m57.hermescontrol.data.local.ContextRowDisplay
            .init(this)
        com.m57.hermescontrol.data.local.HomeChatPreviewDisplay
            .init(this)
        com.m57.hermescontrol.data.local.HomeLayoutStore
            .init(this)
        com.m57.hermescontrol.ui.home.HomeAppsVisibilityStore
            .init(this)
        com.m57.hermescontrol.ui.home.OrbitNavStore
            .init(this)
        com.m57.hermescontrol.data.local.AppViewModeStore
            .init(this)
        com.m57.hermescontrol.data.local.AppDesignStore
            .init(this)
        ComposerDraftStore.get(this)
        StatusWidgets.start(this, appScope)
        LauncherShortcuts.initialize(this, appScope)
        NetworkMonitor.init(this)
        SessionListCacheStore.init(this)
        BotAvatarDiskCache.init(this)
        // Issue #1642: "finished, not opened yet" marks for History.
        SessionAttentionStore.init(this)
        ChatReadCursorStore.init(this)
        PinnedMessageStore.init(this)
        com.m57.hermescontrol.ui.chat.LibraryIndex
            .init(this)
        SharedTicketsProjectSelection.init(this)
        SessionAttentionTracker.start(appScope)
        // Reply-notification turn boundaries survive process death (armed before
        // each mobile prompt, consumed by the matching completion).
        TurnCorrelationTracker.attach(this)
        NotificationEnrollmentCleanup.start(this, appScope)
        startDetachedReplyAlerts(this, appScope)
        startCronBackgroundAlerts(this, appScope)
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader
            .Builder(context)
            .components {
                add(CertificateImageInterceptor())
                add(
                    OkHttpNetworkFetcherFactory(
                        callFactory = { MediaDataSourceProvider.mediaOkHttpClient },
                    ),
                )
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    add(AnimatedImageDecoder.Factory())
                } else {
                    add(GifDecoder.Factory())
                }
            }.crossfade(true)
            .build()
}
