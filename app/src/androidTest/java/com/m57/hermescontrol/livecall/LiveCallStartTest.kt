package com.m57.hermescontrol.livecall

import android.Manifest
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.os.Build
import android.widget.FrameLayout
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import com.m57.hermescontrol.MainActivity
import com.m57.hermescontrol.data.local.AuthManager
import com.m57.hermescontrol.data.ws.HermesWsClient
import com.m57.hermescontrol.notification.NotificationHelper
import com.m57.hermescontrol.voice.live.VoiceLiveCallController
import com.m57.hermescontrol.widget.LiveCallWidgetConfigureActivity
import com.m57.hermescontrol.widget.LiveCallWidgetProvider
import com.m57.hermescontrol.widget.LiveCallWidgets
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import java.util.concurrent.CopyOnWriteArrayList

/** Opt-in on a disposable emulator with widget binding enabled. No provider or real credentials. */
class LiveCallStartTest {
    @get:Rule
    val compose = createEmptyComposeRule()
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val calls = CopyOnWriteArrayList<String>()
    private val roster = """{"profiles":[{"name":"default"},{"name":"chosen","display_name":"Widget Bot"}]}"""
    private val socket = LocalChatSocket(roster)

    private val dispatcher =
        object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse =
                when (request.requestUrl?.encodedPath) {
                    "/api/profiles" -> {
                        MockResponse().setBody(roster)
                    }

                    "/api/auth/ws-ticket" -> {
                        MockResponse().setBody("""{"ticket":"local-test"}""")
                    }

                    "/api/ws" -> {
                        MockResponse().withWebSocketUpgrade(socket)
                    }

                    "/api/audio/voice-live/status" -> {
                        MockResponse().setBody("""{"ok":true,"mode":"gpt-live","available":true}""")
                    }

                    "/api/audio/voice-live/session" -> {
                        // GPT-Live never prewarms. Only an actual call makes an SDP offer.
                        if (request.body.readUtf8().contains("v=0")) {
                            calls.add(request.requestUrl?.queryParameter("profile") ?: "default")
                        }
                        MockResponse().setResponseCode(403)
                    }

                    else -> {
                        MockResponse().setResponseCode(404)
                    }
                }
        }

    @Test
    fun configuredWidgetThenTileBothStartCallsToChosenProfile() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("disposableLiveCall") == "true")
        assertTrue(Build.HARDWARE.contains("ranchu") || Build.HARDWARE.contains("goldfish"))
        AuthManager.init(context)
        runBlocking { withTimeout(15_000) { AuthManager.awaitInitialization() } }
        assertTrue(AuthManager.getToken().isNullOrBlank())
        instrumentation.uiAutomation.grantRuntimePermission(context.packageName, Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= 33) {
            instrumentation.uiAutomation.grantRuntimePermission(
                context.packageName,
                Manifest.permission.POST_NOTIFICATIONS,
            )
        }
        val manager = AppWidgetManager.getInstance(context)
        val host = AppWidgetHost(context, 721)
        val id = host.allocateAppWidgetId()
        MockWebServer().use { server ->
            server.dispatcher = dispatcher
            server.start()
            try {
                AuthManager.setBaseUrl(server.url("/").toString().trimEnd('/'))
                AuthManager.setToken("local-test-token")
                AuthManager.setActiveProfileId("default")
                val provider = ComponentName(context, LiveCallWidgetProvider::class.java)
                assertTrue(manager.bindAppWidgetIdIfAllowed(id, provider))
                context.startActivity(
                    Intent(context, LiveCallWidgetConfigureActivity::class.java).apply {
                        action = AppWidgetManager.ACTION_APPWIDGET_CONFIGURE
                        putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    },
                )
                val row = hasText("Widget Bot") and hasClickAction()
                compose.waitUntil(20_000) { compose.onAllNodes(row).fetchSemanticsNodes().isNotEmpty() }
                compose.onNode(row).performClick()
                compose.waitUntil(5_000) { LiveCallWidgets.read(context, id)?.name == "chosen" }
                assertEquals("default", AuthManager.currentDataScope()?.activeProfileId)
                context.startActivity(Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                compose.waitUntil(15_000) { HermesWsClient.isConnected }
                instrumentation.runOnMainSync {
                    val bot = requireNotNull(LiveCallWidgets.read(context, id))
                    val view = LiveCallWidgets.views(context, id, bot).apply(context, FrameLayout(context))
                    assertTrue(view.performClick())
                }
                compose.waitUntil(35_000) { calls.size == 1 && VoiceLiveCallController.onHangUp == null }
                assertEquals(listOf("chosen"), calls.toList())
                assertTrue(NotificationHelper.isAppInForeground())
                LiveCallEntryActivity.pendingIntent(context).send()
                compose.waitUntil(35_000) { calls.size == 2 && VoiceLiveCallController.onHangUp == null }
                assertEquals(listOf("chosen", "chosen"), calls.toList())
                assertEquals(0, socket.prompts.get())
            } finally {
                host.deleteAppWidgetId(id)
                HermesWsClient.disconnect(clearPendingMessages = true)
                AuthManager.setToken(null)
            }
        }
    }
}
