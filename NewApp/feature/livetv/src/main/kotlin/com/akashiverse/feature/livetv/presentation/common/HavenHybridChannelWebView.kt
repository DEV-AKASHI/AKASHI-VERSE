package com.akashiverse.feature.livetv.presentation.common

import android.annotation.SuppressLint
import android.graphics.Color
import android.net.Uri
import android.os.Message
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.akashiverse.core.designsystem.theme.HavenColors
import com.akashiverse.core.model.Channel

private const val OPENPLAYER_HOST = "openplayer.sbs"
private const val OPENPLAYER_EMBED_PREFIX = "https://openplayer.sbs/e/channel/"
private const val HYBRID_USER_AGENT =
    "Mozilla/5.0 (Linux; Android 11; TV) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"

internal val Channel.isHybridEmbed: Boolean
    get() = headers["X-Haven-Playback"].equals("embed", ignoreCase = true) ||
        url.startsWith(OPENPLAYER_EMBED_PREFIX, ignoreCase = true)

internal fun isAllowedHybridEmbedUrl(rawUrl: String): Boolean {
    val parsed = runCatching { Uri.parse(rawUrl.trim()) }.getOrNull() ?: return false
    val scheme = parsed.scheme?.lowercase() ?: return false
    val host = parsed.host?.lowercase() ?: return false
    val path = parsed.path ?: return false
    return scheme == "https" && host == OPENPLAYER_HOST && path.startsWith("/e/channel/")
}

private fun isAllowedHybridNavigationHost(host: String?): Boolean {
    val clean = host?.lowercase() ?: return false
    return clean == OPENPLAYER_HOST || clean.endsWith(".$OPENPLAYER_HOST")
}

/**
 * Reproductor híbrido aislado estrictamente para canales embed oficiales de TV en vivo (`openplayer.sbs`).
 *
 * `openplayer.sbs/e/channel/...` exige cargarse dentro de un `<iframe>` (de lo contrario muestra
 * "This content can only be played inside an iframe") y declara `X-Frame-Options: SAMEORIGIN` +
 * `CSP: frame-ancestors *`. Al alojar el `<iframe>` con `baseUrl = https://openplayer.sbs/` se
 * cumplen ambas políticas, se bloquean ventanas emergentes y redirecciones externas y el `WebView`
 * se destruye al salir para no retener memoria ni audio.
 */
internal fun buildHybridIframeHtml(safeUrl: String, channelName: String): String {
    val escapedUrl = safeUrl
        .replace("&", "&amp;")
        .replace("\"", "&quot;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
    val escapedTitle = channelName
        .replace("&", "&amp;")
        .replace("\"", "&quot;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
    return """
        <!DOCTYPE html>
        <html lang="es">
        <head>
          <meta charset="utf-8" />
          <meta name="viewport" content="width=device-width,initial-scale=1,maximum-scale=1,user-scalable=no" />
          <style>
            html, body { margin: 0; padding: 0; width: 100%; height: 100%; overflow: hidden; background: #080C14; }
            iframe { position: fixed; inset: 0; width: 100%; height: 100%; border: 0; background: #080C14; }
          </style>
        </head>
        <body>
          <iframe
            id="havenHybridFrame"
            title="$escapedTitle"
            src="$escapedUrl"
            allow="autoplay; fullscreen; encrypted-media; picture-in-picture"
            allowfullscreen
            referrerpolicy="no-referrer"
          ></iframe>
          <script>
            (function() {
              var frame = document.getElementById('havenHybridFrame');
              if (!frame) return;
              function kickPlay() {
                try {
                  var doc = frame.contentDocument || (frame.contentWindow && frame.contentWindow.document);
                  if (!doc) return;
                  var btn = doc.getElementById('playBtn');
                  var overlay = doc.getElementById('overlay');
                  if (btn && (!overlay || overlay.getAttribute('data-state') === 'idle')) {
                    btn.click();
                  }
                } catch (e) {}
              }
              frame.addEventListener('load', function() {
                setTimeout(kickPlay, 450);
                setTimeout(kickPlay, 1500);
              });
            })();
          </script>
        </body>
        </html>
    """.trimIndent()
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
internal fun HavenHybridChannelWebView(
    embedUrl: String,
    channelName: String,
    modifier: Modifier = Modifier,
) {
    val safeUrl = remember(embedUrl) {
        embedUrl.trim().takeIf(::isAllowedHybridEmbedUrl)
    }

    if (safeUrl == null) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(HavenColors.BgPrimary)
                .padding(16.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "Señal híbrida no disponible para $channelName.",
                style = MaterialTheme.typography.bodySmall,
                color = HavenColors.StatusWarning,
                textAlign = TextAlign.Center,
            )
        }
        return
    }

    val html = remember(safeUrl, channelName) {
        buildHybridIframeHtml(safeUrl, channelName)
    }

    AndroidView(
        modifier = modifier.fillMaxSize(),
        factory = { context ->
            WebView(context).apply {
                setBackgroundColor(Color.parseColor("#080C14"))
                isVerticalScrollBarEnabled = false
                isHorizontalScrollBarEnabled = false
                isFocusable = true
                isFocusableInTouchMode = true
                runCatching {
                    val cookies = CookieManager.getInstance()
                    cookies.setAcceptCookie(true)
                    cookies.setAcceptThirdPartyCookies(this, true)
                }
                settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    mediaPlaybackRequiresUserGesture = false
                    setSupportMultipleWindows(false)
                    javaScriptCanOpenWindowsAutomatically = false
                    allowFileAccess = false
                    allowContentAccess = false
                    mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                    loadWithOverviewMode = true
                    useWideViewPort = true
                    userAgentString = HYBRID_USER_AGENT
                }
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                        view: WebView?,
                        request: WebResourceRequest?,
                    ): Boolean {
                        val target = request?.url ?: return true
                        val scheme = target.scheme?.lowercase()
                        if (scheme == "about" || scheme == "blob" || scheme == "data") return false
                        if (scheme != "https") return true
                        if (request.isForMainFrame) {
                            return !isAllowedHybridNavigationHost(target.host)
                        }
                        return !isAllowedHybridNavigationHost(target.host)
                    }
                }
                webChromeClient = object : WebChromeClient() {
                    override fun onCreateWindow(
                        view: WebView?,
                        isDialog: Boolean,
                        isUserGesture: Boolean,
                        resultMsg: Message?,
                    ): Boolean = false
                }
                tag = safeUrl
                loadDataWithBaseURL(
                    "https://$OPENPLAYER_HOST/",
                    html,
                    "text/html",
                    "utf-8",
                    "https://$OPENPLAYER_HOST/",
                )
            }
        },
        update = { webView ->
            if (webView.tag != safeUrl) {
                webView.tag = safeUrl
                webView.stopLoading()
                webView.loadDataWithBaseURL(
                    "https://$OPENPLAYER_HOST/",
                    html,
                    "text/html",
                    "utf-8",
                    "https://$OPENPLAYER_HOST/",
                )
            }
        },
        onRelease = { webView ->
            webView.stopLoading()
            webView.loadUrl("about:blank")
            webView.clearHistory()
            webView.removeAllViews()
            webView.destroy()
        },
    )
}
