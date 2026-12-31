package com.m57.hermescontrol.share

import android.Manifest
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.m57.hermescontrol.ChatScreen
import com.m57.hermescontrol.MainActivity
import com.m57.hermescontrol.NavigationController
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.local.AuthManager
import com.m57.hermescontrol.data.ws.HermesWsClient
import com.m57.hermescontrol.livecall.LocalChatSocket
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ShareDeliveryTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Before
    fun grantNotificationPermission() {
        // ChatScreen asks for POST_NOTIFICATIONS on Android 13+. On a fresh API 34 install the
        // system dialog pauses MainActivity and hides the compose hierarchy mid-test.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            InstrumentationRegistry.getInstrumentation().uiAutomation.grantRuntimePermission(
                context.packageName,
                Manifest.permission.POST_NOTIFICATIONS,
            )
        }
    }

    @After
    fun clearInbox() {
        ShareInbox.clear()
    }

    @Test
    fun warmShareWithClipboardTextShowsTheBotPickerOnHome() {
        MockWebServer().use { server ->
            val roster = """{"profiles":[{"name":"default","display_name":"Share Test Bot"}]}"""
            val socket = LocalChatSocket(roster)
            server.dispatcher =
                object : Dispatcher() {
                    override fun dispatch(request: RecordedRequest): MockResponse =
                        when (request.requestUrl?.encodedPath) {
                            "/api/profiles" -> {
                                MockResponse().setBody(roster)
                            }

                            "/api/auth/ws-ticket" -> {
                                MockResponse().setBody("""{"ticket":"share-fixture"}""")
                            }

                            "/api/ws" -> {
                                MockResponse().withWebSocketUpgrade(socket)
                            }

                            "/api/sessions" -> {
                                val nowSeconds = System.currentTimeMillis() / 1000
                                val rows =
                                    if (request.requestUrl?.queryParameter("profile") == "default") {
                                        """[{"id":"working","last_activity_at":$nowSeconds,"last_activity_description":"Working"}]"""
                                    } else {
                                        "[]"
                                    }
                                MockResponse().setBody("""{"sessions":$rows}""")
                            }

                            else -> {
                                MockResponse().setResponseCode(404)
                            }
                        }
                }
            server.start()
            runBlocking {
                AuthManager.init(context)
                withTimeout(10_000) {
                    AuthManager.initializationState.first {
                        it ==
                            AuthManager.InitializationState.Ready
                    }
                }
            }
            AuthManager.setBaseUrl(server.url("/").toString().trimEnd('/'))
            AuthManager.setToken("local-test-token")
            try {
                context.startActivity(Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                val chooseBot = context.getString(R.string.share_choose_bot)
                compose.waitUntil(
                    20_000,
                ) { compose.onAllNodes(hasText("Share Test Bot")).fetchSemanticsNodes().isNotEmpty() }
                val working =
                    SemanticsMatcher("hero announces the working state") { node ->
                        node.config
                            .getOrNull(SemanticsProperties.StateDescription)
                            ?.contains(context.getString(R.string.bots_status_working)) == true
                    }
                compose.waitUntil(12_000) {
                    compose.onAllNodes(working, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
                }
                compose.onNode(working, useUnmergedTree = true).assertIsDisplayed()
                context.startActivity(
                    Intent(context, ShareTargetActivity::class.java).apply {
                        action = Intent.ACTION_SEND
                        type = "text/plain"
                        clipData = ClipData.newPlainText("link", "https://example.test/clip-share")
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    },
                )
                compose.waitUntil(12_000) { ShareInbox.pending != null }
                assertEquals("https://example.test/clip-share", ShareInbox.pending?.text)
                compose.waitUntil(12_000) { compose.onAllNodes(hasText(chooseBot)).fetchSemanticsNodes().isNotEmpty() }
                compose.onNodeWithText(chooseBot).assertIsDisplayed()
                // Sharing shows all destinations as tappable rows, even in the hero layout.
                compose.onNode(hasText("Share Test Bot") and hasClickAction()).performClick()
                val draft = hasText("https://example.test/clip-share") and hasTestTag("chat_input")
                compose.waitUntil(15_000) {
                    compose.onAllNodes(draft).fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty()
                }
                compose.onNode(draft).assertIsDisplayed()
                assertEquals(0, socket.prompts.get())
                assertEquals(ChatScreen, NavigationController.backStack?.lastOrNull())
            } finally {
                HermesWsClient.disconnect(clearPendingMessages = true)
                AuthManager.setToken(null)
            }
        }
    }
}
