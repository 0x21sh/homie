package com.m57.hermescontrol.ui.chat.artifacts

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.webkit.ConsoleMessage
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.viewinterop.AndroidView
import com.m57.hermescontrol.R
import com.m57.hermescontrol.theme.AppFont
import com.m57.hermescontrol.theme.LocalAppFont
import java.io.ByteArrayInputStream

private val htmlPreamble = Regex("""^\s*(?:<!doctype\b[^>]*>\s*)?(?:<html\b[^>]*>\s*)?""", RegexOption.IGNORE_CASE)
private val openingHead = Regex("""<head\b[^>]*>""", RegexOption.IGNORE_CASE)

/**
 * Builds the standalone HTML document rendered in the preview WebView.
 *
 * - HTML documents get only the app-font stylesheet; fragments also get a theme-aware shell.
 * - SVG artifacts render centered on a theme-aware canvas (using a subtle light card
 *   in dark mode so dark-stroke SVGs stay legible without a full-screen white flash).
 * - Mermaid diagrams render via the pinned mermaid.js CDN bundle using the matching
 *   dark/default Mermaid theme, reporting offline or syntax errors to the console.
 */
internal fun buildPreviewDocument(
    artifact: ArtifactModel,
    isDarkTheme: Boolean = false,
    fontFamilyCss: String,
    fontFaceCss: String = "",
): String {
    val fontCss = "$fontFaceCss html,body,body *{font-family:$fontFamilyCss !important}"
    return when (artifact.kind) {
        ArtifactKind.HTML -> {
            val trimmed = artifact.source.trim()
            if (trimmed.startsWith("<!doctype", ignoreCase = true) ||
                trimmed.startsWith("<html", ignoreCase = true)
            ) {
                val preambleEnd = htmlPreamble.find(artifact.source)?.value?.length ?: 0
                val headEnd =
                    openingHead
                        .matchAt(artifact.source, preambleEnd)
                        ?.range
                        ?.last
                        ?.plus(1)
                val insertAt = headEnd ?: preambleEnd
                artifact.source.replaceRange(insertAt, insertAt, "<style>$fontCss</style>")
            } else {
                val bg = if (isDarkTheme) "#16161a" else "#ffffff"
                val fg = if (isDarkTheme) "#e6e6eb" else "#1c1b1f"
                val scheme = if (isDarkTheme) "dark" else "light"
                """
                <!DOCTYPE html>
                <html>
                <head>
                <meta name="viewport" content="width=device-width, initial-scale=1">
                <meta name="color-scheme" content="$scheme">
                <style>
                $fontCss
                html,body{margin:0;padding:16px;background:$bg;color:$fg;}
                </style>
                </head>
                <body>${artifact.source}</body>
                </html>
                """.trimIndent()
            }
        }

        ArtifactKind.SVG -> {
            val escapedTitle = artifact.fileName.replace("&", "&amp;").replace("<", "&lt;")
            val outerBg = if (isDarkTheme) "#16161a" else "#ffffff"
            val stageStyle =
                if (isDarkTheme) {
                    "background:#ffffff;border-radius:12px;padding:16px;max-width:calc(100% - 32px);" +
                        "display:flex;align-items:center;justify-content:center;box-sizing:border-box;"
                } else {
                    "padding:16px;max-width:100%;display:flex;" +
                        "align-items:center;justify-content:center;box-sizing:border-box;"
                }
            """
            <!DOCTYPE html>
            <html>
            <head>
            <meta name="viewport" content="width=device-width, initial-scale=1">
            <style>
            $fontCss
            html,body{margin:0;min-height:100vh;background:$outerBg;display:flex;align-items:center;justify-content:center;}
            .svg-stage{$stageStyle}
            svg{max-width:100%;height:auto;display:block;}
            </style>
            <title>$escapedTitle</title>
            </head>
            <body><div class="svg-stage">${artifact.source}</div></body>
            </html>
            """.trimIndent()
        }

        ArtifactKind.MERMAID -> {
            // Escape the mermaid source for embedding inside <pre>. Only the
            // XML-significant sequences matter; mermaid reads textContent back.
            val escaped =
                artifact.source
                    .replace("&", "&amp;")
                    .replace("<", "&lt;")
                    .replace(">", "&gt;")
            val bg = if (isDarkTheme) "#16161a" else "#ffffff"
            val fg = if (isDarkTheme) "#e6e6eb" else "#1c1b1f"
            val errColor = if (isDarkTheme) "#ffb4ab" else "#b3261e"
            val mermaidTheme = if (isDarkTheme) "dark" else "default"
            """
            <!DOCTYPE html>
            <html>
            <head>
            <meta name="viewport" content="width=device-width, initial-scale=1">
            <style>
            $fontCss
            body{margin:0;padding:16px;background:$bg;color:$fg;}
            .mermaid{display:flex;justify-content:center;}
            </style>
            </head>
            <body>
            <pre class="mermaid">$escaped</pre>
            <script src="https://cdn.jsdelivr.net/npm/mermaid@11/dist/mermaid.min.js"></script>
            <script>
            (async function(){
              function fail(msg){
                console.error('Mermaid: ' + msg);
                document.body.insertAdjacentHTML('beforeend',
                  '<p style="color:$errColor">Could not load the diagram renderer ('+msg+'). Check your connection and reload the preview.</p>');
              }
              if (typeof mermaid === 'undefined') { fail('offline'); return; }
              try {
                await document.fonts.ready;
                mermaid.initialize({ startOnLoad: false, securityLevel: 'strict', theme: '$mermaidTheme',
                  fontFamily: "$fontFamilyCss" });
                await mermaid.run();
              } catch (e) { fail(e && e.message || e); }
            })();
            </script>
            </body>
            </html>
            """.trimIndent()
        }
    }
}

private const val PREVIEW_FONT_ORIGIN = "https://homie-font.invalid"

private fun bundledFontWeights(font: AppFont): List<Int> =
    when (font) {
        AppFont.MONOSPACE, AppFont.SANS_SERIF -> {
            emptyList()
        }

        AppFont.STANDARD, AppFont.INTER -> {
            listOf(
                R.font.inter_400,
                R.font.inter_500,
                R.font.inter_600,
                R.font.inter_700,
            )
        }

        AppFont.MANROPE -> {
            listOf(R.font.manrope_400, R.font.manrope_500, R.font.manrope_600, R.font.manrope_700)
        }

        AppFont.NUNITO -> {
            listOf(R.font.nunito_400, R.font.nunito_500, R.font.nunito_600, R.font.nunito_700)
        }

        AppFont.LITERATA -> {
            listOf(R.font.literata_400, R.font.literata_500, R.font.literata_600, R.font.literata_700)
        }
    }

private fun previewFontUrl(
    font: AppFont,
    weight: Int,
) = "$PREVIEW_FONT_ORIGIN/${font.id}/$weight.ttf"

// Every URL here is resolved directly to a bundled resource, never to the network or a file path.
private val previewFontResources =
    AppFont.entries
        .flatMap { font ->
            bundledFontWeights(font).mapIndexed { index, res -> previewFontUrl(font, 400 + index * 100) to res }
        }.toMap()

private fun appFontFaceCss(font: AppFont): String =
    bundledFontWeights(font).indices.joinToString("") { index ->
        val weight = 400 + index * 100
        "@font-face{font-family:HomieAppFont;font-weight:$weight;src:url('${previewFontUrl(font, weight)}')}"
    }

private fun appFontFamilyCss(font: AppFont): String =
    when (font) {
        AppFont.MONOSPACE -> "monospace"
        AppFont.SANS_SERIF -> "sans-serif"
        else -> "HomieAppFont,sans-serif"
    }

/**
 * Sandboxed WebView for artifact previews (HTML / SVG / Mermaid).
 *
 * Security posture:
 * - JavaScript is required for interactive HTML and Mermaid, but the WebView exposes
 *   **no** JavaScript bridge (`addJavascriptInterface` is never called) and loads
 *   content via `loadDataWithBaseURL(null, ...)` so the document has an opaque
 *   `about:blank`-derived origin with no file-scheme access.
 * - File access and content access are disabled; subresources are bundled app fonts or the
 *   Mermaid CDN (offline shows a fallback message in the document).
 * - No history, no DOM storage, no multiple windows: a pure one-shot renderer.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun ArtifactWebView(
    artifact: ArtifactModel,
    isDarkTheme: Boolean,
    reloadSignal: Int = 0,
    onLoadingChanged: (Boolean) -> Unit = {},
    onError: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val appFont = LocalAppFont.current
    val document =
        remember(artifact, isDarkTheme, appFont) {
            buildPreviewDocument(artifact, isDarkTheme, appFontFamilyCss(appFont), appFontFaceCss(appFont))
        }
    val currentOnLoadingChanged = rememberUpdatedState(onLoadingChanged)
    val currentOnError = rememberUpdatedState(onError)

    AndroidView(
        factory = {
            WebView(context).apply {
                settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = false
                    allowFileAccess = false
                    allowContentAccess = false
                    mediaPlaybackRequiresUserGesture = true
                    builtInZoomControls = true
                    displayZoomControls = false
                    setSupportMultipleWindows(false)
                }
                webChromeClient =
                    object : WebChromeClient() {
                        override fun onConsoleMessage(consoleMessage: ConsoleMessage): Boolean {
                            if (consoleMessage.messageLevel() == ConsoleMessage.MessageLevel.ERROR) {
                                val msg = consoleMessage.message()?.trim().orEmpty()
                                if (msg.isNotEmpty()) {
                                    currentOnError.value(msg)
                                }
                            }
                            return super.onConsoleMessage(consoleMessage)
                        }
                    }
                // Never send the preview anywhere: block navigations that
                // would leave the rendered document.
                webViewClient =
                    object : WebViewClient() {
                        override fun onPageStarted(
                            view: WebView,
                            url: String?,
                            favicon: Bitmap?,
                        ) {
                            currentOnLoadingChanged.value(true)
                        }

                        override fun onPageFinished(
                            view: WebView,
                            url: String?,
                        ) {
                            currentOnLoadingChanged.value(false)
                        }

                        override fun shouldOverrideUrlLoading(
                            view: WebView,
                            request: WebResourceRequest,
                        ): Boolean = true

                        override fun shouldInterceptRequest(
                            view: WebView,
                            request: WebResourceRequest,
                        ): WebResourceResponse? {
                            val url = request.url?.toString().orEmpty()
                            val isMainFrame = request.isForMainFrame
                            val fontRes = if (isMainFrame) null else previewFontResources[url]
                            if (fontRes != null) {
                                return WebResourceResponse(
                                    "font/ttf",
                                    null,
                                    200,
                                    "OK",
                                    mapOf("Access-Control-Allow-Origin" to "*"),
                                    context.resources.openRawResource(fontRes),
                                )
                            }
                            val isAllowListedCdn =
                                url.startsWith("https://cdn.jsdelivr.net/npm/mermaid@")
                            // Main frame is our injected document (about:blank). Apart from the
                            // local fonts above, subresources are limited to the Mermaid bundle.
                            if (!isMainFrame && !isAllowListedCdn) {
                                return WebResourceResponse(
                                    "text/plain",
                                    "utf-8",
                                    403,
                                    "Blocked",
                                    emptyMap(),
                                    ByteArrayInputStream(ByteArray(0)),
                                )
                            }
                            return super.shouldInterceptRequest(view, request)
                        }
                    }
            }
        },
        update = { view ->
            val loadKey = document to reloadSignal
            if (view.tag != loadKey) {
                view.tag = loadKey
                currentOnLoadingChanged.value(true)
                view.loadDataWithBaseURL(null, document, "text/html", "utf-8", null)
            }
        },
        onRelease = { view ->
            view.stopLoading()
            view.destroy()
        },
        modifier = modifier.fillMaxSize().testTag("artifact_webview"),
    )
}
