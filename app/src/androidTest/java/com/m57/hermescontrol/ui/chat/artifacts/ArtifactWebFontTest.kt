package com.m57.hermescontrol.ui.chat.artifacts

import android.view.View
import android.view.ViewGroup
import android.webkit.WebView
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.core.view.children
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.m57.hermescontrol.theme.AppFont
import com.m57.hermescontrol.theme.HermesControlTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

@RunWith(AndroidJUnit4::class)
class ArtifactWebFontTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun htmlPreviewSwitchesFromBundledFontToMonospaceWhileOpen() {
        var font by mutableStateOf(AppFont.MANROPE)
        val html =
            "<!doctype html><html><head><title>Test</title></head>" +
                "<body><code id='sample' style='font-family:serif'>Example</code></body></html>"
        compose.setContent {
            HermesControlTheme(appFont = font) {
                ArtifactWebView(ArtifactModel(html, ArtifactKind.HTML, "test.html"), isDarkTheme = false)
            }
        }
        compose.waitUntil(20_000) {
            evaluate(
                """
                (() => {
                    const sample = document.getElementById('sample');
                    return !!sample && getComputedStyle(sample).fontFamily.includes('HomieAppFont') &&
                        [...document.fonts].some(font => font.family === 'HomieAppFont' && font.status === 'loaded');
                })()
                """.trimIndent(),
            ) == "true"
        }
        compose.runOnIdle { font = AppFont.MONOSPACE }
        compose.waitUntil(20_000) {
            evaluate("getComputedStyle(document.getElementById('sample')).fontFamily") == "\"monospace\""
        }
    }

    private fun evaluate(script: String): String? {
        val result = AtomicReference<String?>()
        val done = CountDownLatch(1)
        compose.runOnUiThread {
            findWebView(compose.activity.window.decorView)?.evaluateJavascript(script) {
                result.set(it)
                done.countDown()
            } ?: done.countDown()
        }
        return if (done.await(2, TimeUnit.SECONDS)) result.get() else null
    }

    private fun findWebView(view: View): WebView? =
        when (view) {
            is WebView -> view
            is ViewGroup -> view.children.firstNotNullOfOrNull(::findWebView)
            else -> null
        }
}
