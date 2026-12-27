package com.example.ui.components

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.os.Build
import android.os.Message
import android.view.View
import android.view.ViewGroup
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.player.AdBlockFilter
import com.example.ui.theme.AmberPrimary
import kotlinx.coroutines.delay
import java.io.ByteArrayInputStream
import java.net.URI

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun AdBlockingWebViewPlayer(
    url: String,
    referer: String,
    allowedHosts: Set<String>,
    adBlockEnabled: Boolean,
    playbackSpeed: Float = 1f,
    reloadTrigger: Int = 0,
    onFullscreenChanged: (Boolean) -> Unit = {},
    onProgressTick: (positionMs: Long, durationMs: Long) -> Unit = { _, _ -> },
    onAdBlocked: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isFullSitePage = remember(url) { AdBlockFilter.isWatchPageUrl(url, referer) }
    var isLoading by remember(url) { mutableStateOf(true) }
    var isFrameIsolated by remember(url) { mutableStateOf(!isFullSitePage) }
    val sourceHost = remember(url) { runCatching { URI(url).host?.lowercase().orEmpty() }.getOrDefault("") }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var customView by remember { mutableStateOf<View?>(null) }
    var customViewCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }

    fun injectSpeed(view: WebView?, speed: Float) {
        val safeSpeed = speed.coerceIn(0.5f, 2.5f)
        val js = """
            (function(){
              var vids = document.querySelectorAll('video');
              for (var i = 0; i < vids.length; i++) {
                vids[i].playbackRate = $safeSpeed;
              }
            })();
        """.trimIndent()
        view?.evaluateJavascript(js, null)
    }

    fun injectIsolation(view: WebView?, currentUrl: String?, runFullPin: Boolean) {
        val checkUrl = currentUrl ?: url
        if (AdBlockFilter.isWatchPageUrl(checkUrl, referer)) {
            view?.evaluateJavascript(AdBlockFilter.PLAYER_ISOLATION_PREHIDE_JS, null)
            if (runFullPin) {
                view?.evaluateJavascript(AdBlockFilter.PLAYER_ISOLATION_JS) { result ->
                    if (result?.contains("ISOLATED") == true) {
                        isFrameIsolated = true
                    }
                }
            }
        } else {
            view?.evaluateJavascript(AdBlockFilter.EMBED_FULLBLEED_CSS_JS, null)
            isFrameIsolated = true
        }
    }

    LaunchedEffect(playbackSpeed, webViewRef) {
        injectSpeed(webViewRef, playbackSpeed)
    }

    // Poll until dynamic Halim player container mounts and is isolated cleanly
    LaunchedEffect(url, reloadTrigger, isLoading, isFrameIsolated, webViewRef) {
        if (!isFrameIsolated && webViewRef != null) {
            var elapsed = 0L
            while (!isFrameIsolated && elapsed < 2200L) {
                delay(220L)
                elapsed += 220L
                val view = webViewRef ?: break
                injectIsolation(view, view.url ?: url, runFullPin = true)
                if (!isLoading && elapsed >= 1500L) {
                    isFrameIsolated = true
                }
            }
            if (!isLoading) {
                isFrameIsolated = true
            }
        }
    }

    LaunchedEffect(url, webViewRef) {
        while (true) {
            delay(15_000L)
            val view = webViewRef ?: continue
            val js = """
                (function(){
                  var v = document.querySelector('video');
                  if (!v || !isFinite(v.duration) || v.duration <= 0) return '';
                  return Math.floor(v.currentTime * 1000) + '|' + Math.floor(v.duration * 1000);
                })();
            """.trimIndent()
            view.evaluateJavascript(js) { raw ->
                val cleaned = raw?.trim('"', ' ') ?: ""
                val parts = cleaned.split('|')
                if (parts.size == 2) {
                    val pos = parts[0].toLongOrNull() ?: 0L
                    val dur = parts[1].toLongOrNull() ?: 0L
                    if (dur > 0L && pos >= 0L) {
                        onProgressTick(pos, dur)
                    }
                }
            }
        }
    }

    LaunchedEffect(reloadTrigger) {
        if (reloadTrigger > 0) {
            isLoading = true
            isFrameIsolated = !AdBlockFilter.isWatchPageUrl(url, referer)
            webViewRef?.reload()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            customViewCallback?.onCustomViewHidden()
            customView = null
            customViewCallback = null
            webViewRef?.apply {
                stopLoading()
                destroy()
            }
            webViewRef = null
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                WebView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    keepScreenOn = true
                    setBackgroundColor(android.graphics.Color.BLACK)
                    settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        mediaPlaybackRequiresUserGesture = false
                        javaScriptCanOpenWindowsAutomatically = false
                        setSupportMultipleWindows(true)
                        loadWithOverviewMode = true
                        useWideViewPort = true
                        builtInZoomControls = false
                        displayZoomControls = false
                        mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                        // Keep WebView's native Chromium User-Agent so Cloudflare accepts Client Hints
                    }
                    webChromeClient = object : WebChromeClient() {
                        override fun onCreateWindow(
                            view: WebView?,
                            isDialog: Boolean,
                            isUserGesture: Boolean,
                            resultMsg: Message?
                        ): Boolean {
                            if (adBlockEnabled) {
                                onAdBlocked()
                                return false
                            }
                            return super.onCreateWindow(view, isDialog, isUserGesture, resultMsg)
                        }

                        override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                            if (customView != null) {
                                callback?.onCustomViewHidden()
                                return
                            }
                            customView = view
                            customViewCallback = callback
                            onFullscreenChanged(true)
                        }

                        override fun onHideCustomView() {
                            customView = null
                            customViewCallback?.onCustomViewHidden()
                            customViewCallback = null
                            onFullscreenChanged(false)
                        }
                    }
                    webViewClient = object : WebViewClient() {
                        override fun shouldInterceptRequest(
                            view: WebView?,
                            request: WebResourceRequest?
                        ): WebResourceResponse? {
                            val reqUrl = request?.url?.toString().orEmpty()
                            if (adBlockEnabled && reqUrl.isNotBlank() && AdBlockFilter.isAdRequest(reqUrl)) {
                                view?.post { onAdBlocked() }
                                return WebResourceResponse(
                                    "text/plain",
                                    "UTF-8",
                                    ByteArrayInputStream(ByteArray(0))
                                )
                            }
                            return super.shouldInterceptRequest(view, request)
                        }

                        override fun shouldOverrideUrlLoading(
                            view: WebView?,
                            request: WebResourceRequest?
                        ): Boolean {
                            val target = request?.url?.toString().orEmpty()
                            if (adBlockEnabled &&
                                AdBlockFilter.shouldBlockNavigation(target, sourceHost, allowedHosts)
                            ) {
                                onAdBlocked()
                                return true
                            }
                            return false
                        }

                        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                            isLoading = true
                            val pageIsWatchSite = AdBlockFilter.isWatchPageUrl(url.orEmpty(), referer)
                            if (pageIsWatchSite) {
                                isFrameIsolated = false
                            }
                            injectIsolation(view, url, runFullPin = false)
                            if (adBlockEnabled) {
                                view?.evaluateJavascript(AdBlockFilter.COSMETIC_AD_BLOCK_JS, null)
                            }
                        }

                        override fun onPageCommitVisible(view: WebView?, url: String?) {
                            injectIsolation(view, url, runFullPin = true)
                            if (adBlockEnabled) {
                                view?.evaluateJavascript(AdBlockFilter.COSMETIC_AD_BLOCK_JS, null)
                            }
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            isLoading = false
                            injectIsolation(view, url, runFullPin = true)
                            if (adBlockEnabled) {
                                view?.evaluateJavascript(AdBlockFilter.COSMETIC_AD_BLOCK_JS, null)
                            }
                            injectSpeed(view, playbackSpeed)
                        }

                        override fun onRenderProcessGone(
                            view: WebView?,
                            detail: RenderProcessGoneDetail?
                        ): Boolean {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                isLoading = false
                                isFrameIsolated = true
                                view?.setLayerType(View.LAYER_TYPE_SOFTWARE, null)
                                return true
                            }
                            return super.onRenderProcessGone(view, detail)
                        }
                    }
                    val headers = if (referer.isNotBlank()) mapOf("Referer" to referer) else emptyMap()
                    loadUrl(url, headers)
                    webViewRef = this
                }
            },
            update = { view ->
                if (view.url != url && url.isNotBlank()) {
                    val headers = if (referer.isNotBlank()) mapOf("Referer" to referer) else emptyMap()
                    view.loadUrl(url, headers)
                }
            }
        )

        // Real HTML5 fullscreen video overlay
        val fsView = customView
        if (fsView != null) {
            AndroidView(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black),
                factory = { ctx ->
                    FrameLayout(ctx).apply {
                        setBackgroundColor(android.graphics.Color.BLACK)
                        (fsView.parent as? ViewGroup)?.removeView(fsView)
                        addView(
                            fsView,
                            FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                        )
                    }
                }
            )
        }

        if ((isLoading || !isFrameIsolated) && fsView == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CircularProgressIndicator(
                        color = AmberPrimary,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier
                            .size(34.dp)
                            .padding(2.dp)
                    )
                    Text(
                        text = if (isFullSitePage) "Đang tách khung video sạch..." else "Đang tải trình phát...",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.78f)
                    )
                }
            }
        }
    }
}
