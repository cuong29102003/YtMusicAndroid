package com.ytmusic.ui.webview

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.net.http.SslError
import android.os.Build
import android.util.AttributeSet
import android.webkit.CookieManager
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.ui.platform.ViewFactory
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

sealed interface WebViewState {
    data class Idle : WebViewState
    data class Loading(val progress: Int) : WebViewState
    data class Playing(val mediaTitle: String, val mediaArtist: String?, val mediaArtUrl: String?) : WebViewState
    data class Error(val message: String) : WebViewState
    data class Paused : WebViewState
}

@SuppressLint("SetJavaScriptEnabled")
class YtMusicWebViewInternal @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : WebView(context, attrs, defStyleAttr) {

    private var stateCallback: ((WebViewState) -> Unit)? = null
    private var isPlaying = false

    init {
        setupWebView()
    }

    private fun setupWebView() {
        settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            cacheMode = WebSettings.LOAD_DEFAULT
            mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
            mediaPlaybackRequiresUserGesture = false
            allowFileAccess = true
            allowContentAccess = true
            setSupportZoom(true)
            builtInZoomControls = false
            displayZoomControls = false
            loadWithOverviewMode = true
            useWideViewPort = true
            userAgentString = "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
        }

        webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val url = request.url.toString()
                if (url.startsWith("https://music.youtube.com") || url.startsWith("https://www.youtube.com")) {
                    return false
                }
                // Open external links in browser
                if (url.startsWith("http")) {
                    CoroutineScope(Dispatchers.IO).launch {
                        context.startActivity(
                            android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))
                                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }
                    return true
                }
                return super.shouldOverrideUrlLoading(view, request)
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                stateCallback?.invoke(WebViewState.Loading(0))
                super.onPageStarted(view, url, favicon)
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                injectMediaDetectionScript()
            }

            override fun onReceivedSslError(view: WebView?, handler: SslErrorHandler?, error: SslError?) {
                handler?.proceed()
            }
        }

        webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                stateCallback?.invoke(WebViewState.Loading(newProgress))
                super.onProgressChanged(view, newProgress)
            }

            override fun onPermissionRequest(request: android.webkit.PermissionRequest?) {
                request?.grant(request.resources)
            }
        }
    }

    private fun injectMediaDetectionScript() {
        val script = """
            (function() {
                function detectMedia() {
                    const video = document.querySelector('video') || document.querySelector('audio');
                    if (video && !video.paused) {
                        const title = document.querySelector('.title.style-scope.ytmusic-player-bar')?.textContent ||
                                     document.querySelector('h1.title')?.textContent ||
                                     document.title;
                        const artist = document.querySelector('.byline.style-scope.ytmusic-player-bar')?.textContent ||
                                      document.querySelector('.ytmusic-player-bar .byline')?.textContent;
                        const art = document.querySelector('yt-img-shadow img')?.src ||
                                   document.querySelector('.ytmusic-player-bar img')?.src;
                        if (window.AndroidBridge) {
                            window.AndroidBridge.onMediaPlaying(title, artist || '', art || '');
                        }
                    } else if (window.AndroidBridge) {
                        window.AndroidBridge.onMediaPaused();
                    }
                }
                setInterval(detectMedia, 2000);
                detectMedia();
            })();
        """.trimIndent()

        evaluateJavascript(script, null)
    }

    fun setStateCallback(callback: (WebViewState) -> Unit) {
        stateCallback = callback
    }

    fun loadUrl(url: String) {
        super.loadUrl(url)
    }

    fun playPause() {
        evaluateJavascript("""
            (function() {
                const video = document.querySelector('video') || document.querySelector('audio');
                if (video) {
                    if (video.paused) video.play(); else video.pause();
                }
            })();
        """.trimIndent(), null)
    }

    fun next() {
        evaluateJavascript("document.querySelector('[aria-label=\"Next\"]')?.click()", null)
    }

    fun previous() {
        evaluateJavascript("document.querySelector('[aria-label=\"Previous\"]')?.click()", null)
    }
}

@Composable
fun YtMusicWebView(
    url: String,
    onStateChange: (WebViewState) -> Unit,
    modifier: Modifier = Modifier
) {
    val webView = remember { YtMusicWebViewInternal(androidx.compose.ui.platform.LocalContext.current) }
    var urlLoaded by remember { mutableStateOf(false) }

    AndroidView(
        factory = { webView },
        modifier = modifier,
        update = { view ->
            if (!urlLoaded) {
                view.loadUrl(url)
                view.setStateCallback(onStateChange)
                urlLoaded = true
            }
        }
    )

    // JavaScript bridge for media state
    androidx.compose.runtime.DisposableEffect(webView) {
        webView.addJavascriptInterface(object {
            @android.webkit.JavascriptInterface
            fun onMediaPlaying(title: String, artist: String, art: String) {
                onStateChange(WebViewState.Playing(title, artist, art))
            }

            @android.webkit.JavascriptInterface
            fun onMediaPaused() {
                onStateChange(WebViewState.Paused)
            }
        }, "AndroidBridge")
        onDispose {
            webView.removeJavascriptInterface("AndroidBridge")
        }
    }
}