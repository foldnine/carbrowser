package dev.foldnine.carbrowser.browser

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.http.SslError
import android.os.Message
import android.view.View
import android.view.ViewGroup
import android.webkit.RenderProcessGoneDetail
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.foldnine.carbrowser.media.MediaEventLog
import dev.foldnine.carbrowser.media.MediaProbe
import java.net.URISyntaxException

data class BrowserError(val title: String, val message: String, val failingUrl: String?)

/** One browser tab: owns a WebView and exposes its state to Compose. */
class BrowserTab internal constructor(
    val id: Long,
    private val context: Context,
    private val host: Host,
    private val mediaLog: MediaEventLog,
) {
    /** Implemented by TabManager. */
    interface Host {
        fun onCreateWindow(opener: BrowserTab, resultMsg: Message): Boolean
        fun onCloseWindow(tab: BrowserTab)
        fun onShowCustomView(view: View, callback: WebChromeClient.CustomViewCallback)
        fun onHideCustomView()
        fun openExternal(intent: Intent): Boolean
    }

    var title by mutableStateOf("")
        private set
    var url by mutableStateOf<String?>(null)
        private set
    var progress by mutableIntStateOf(0)
        private set
    var isLoading by mutableStateOf(false)
        private set
    var canGoBack by mutableStateOf(false)
        private set
    var canGoForward by mutableStateOf(false)
        private set
    var error by mutableStateOf<BrowserError?>(null)
        private set

    val isSecure: Boolean get() = url?.startsWith("https://") == true

    val displayTitle: String
        get() = title.ifBlank { url?.let { android.net.Uri.parse(it).host } ?: "New Tab" }

    private val mediaProbe = MediaProbe(mediaLog)

    private val client = object : WebViewClient() {
        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
            val uri = request.url
            val scheme = uri.scheme?.lowercase() ?: return false
            if (scheme in setOf("http", "https", "about", "data", "blob")) return false

            // Non-web links never navigate the WebView. Hand them to Android
            // only for a main-frame navigation the user actually tapped, so
            // pages cannot launch other apps on their own.
            if (!request.isForMainFrame || !request.hasGesture()) return true

            if (scheme == "intent") {
                val intent = try {
                    Intent.parseUri(uri.toString(), Intent.URI_INTENT_SCHEME)
                } catch (e: URISyntaxException) {
                    return true
                }
                // Security: only allow browsable activities, never an explicit component.
                intent.addCategory(Intent.CATEGORY_BROWSABLE)
                intent.component = null
                intent.selector = null
                if (host.openExternal(intent)) return true
                val fallback = intent.getStringExtra("browser_fallback_url")
                if (fallback != null && (fallback.startsWith("https://") || fallback.startsWith("http://"))) {
                    view.loadUrl(fallback)
                }
                return true
            }

            host.openExternal(Intent(Intent.ACTION_VIEW, uri).addCategory(Intent.CATEGORY_BROWSABLE))
            return true
        }

        override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
            isLoading = true
            error = null
            this@BrowserTab.url = url
            updateNavigationState(view)
        }

        override fun onPageFinished(view: WebView, url: String?) {
            isLoading = false
            updateNavigationState(view)
            view.evaluateJavascript(MediaProbe.SCRIPT, null)
        }

        override fun doUpdateVisitedHistory(view: WebView, url: String?, isReload: Boolean) {
            // Also fires for single-page-app navigations (YouTube changes
            // videos without a full page load).
            this@BrowserTab.url = url
            updateNavigationState(view)
        }

        override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
            if (!request.isForMainFrame) return
            this@BrowserTab.error = BrowserErrors.from(error.errorCode, error.description?.toString(), request.url.toString())
        }

        @SuppressLint("WebViewClientOnReceivedSslError")
        override fun onReceivedSslError(view: WebView, handler: SslErrorHandler, sslError: SslError) {
            // Never proceed past certificate errors.
            handler.cancel()
            this@BrowserTab.error = BrowserError(
                title = "Connection Not Secure",
                message = "The site's security certificate couldn't be verified, so the page wasn't loaded.",
                failingUrl = sslError.url,
            )
        }

        /**
         * Android can kill the WebView renderer under memory pressure (common
         * with long video sessions). The dead WebView must be removed and
         * destroyed; a fresh one replaces it and reloads the page.
         */
        override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
            val lastUrl = url
            mediaLog.record(
                MediaEventLog.Source.PAGE,
                if (detail.didCrash()) "Web renderer crashed — reloading tab" else "Web renderer killed by system (memory) — reloading tab",
            )
            replaceWebView()
            lastUrl?.let { load(it) }
            return true
        }
    }

    private val chromeClient = object : WebChromeClient() {
        override fun onProgressChanged(view: WebView, newProgress: Int) {
            progress = newProgress
        }

        override fun onReceivedTitle(view: WebView, title: String?) {
            this@BrowserTab.title = title.orEmpty()
        }

        /** target=_blank and window.open (only reached from a user gesture). */
        override fun onCreateWindow(view: WebView, isDialog: Boolean, isUserGesture: Boolean, resultMsg: Message): Boolean {
            if (!isUserGesture) return false
            return host.onCreateWindow(this@BrowserTab, resultMsg)
        }

        override fun onCloseWindow(window: WebView) {
            host.onCloseWindow(this@BrowserTab)
        }

        /** HTML5 full-screen video (YouTube's full-screen button). */
        override fun onShowCustomView(view: View, callback: WebChromeClient.CustomViewCallback) {
            host.onShowCustomView(view, callback)
        }

        override fun onHideCustomView() {
            host.onHideCustomView()
        }
    }

    var webView: WebView by mutableStateOf(createWebView())
        private set

    // MARK: commands

    fun load(url: String) {
        error = null
        webView.loadUrl(url)
    }

    fun goBack() {
        if (webView.canGoBack()) webView.goBack()
    }

    fun goForward() {
        if (webView.canGoForward()) webView.goForward()
    }

    fun reloadOrStop() {
        when {
            isLoading -> webView.stopLoading()
            error != null || webView.url == null -> retry()
            else -> webView.reload()
        }
    }

    fun retry() {
        val target = error?.failingUrl ?: webView.url
        error = null
        if (target != null) load(target) else webView.reload()
    }

    fun dismissError() {
        error = null
    }

    fun destroy() {
        webView.stopLoading()
        (webView.parent as? ViewGroup)?.removeView(webView)
        webView.destroy()
    }

    // MARK: private

    private fun updateNavigationState(view: WebView) {
        canGoBack = view.canGoBack()
        canGoForward = view.canGoForward()
    }

    private fun replaceWebView() {
        destroy()
        webView = createWebView()
    }

    @SuppressLint("SetJavaScriptEnabled", "JavascriptInterface")
    private fun createWebView(): WebView = WebView(context).apply {
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        // Never autoplay: media starts from a tap on the site's own controls.
        settings.mediaPlaybackRequiresUserGesture = true
        settings.setSupportMultipleWindows(true)
        // Pop-up blocking: window.open only from a user gesture.
        settings.javaScriptCanOpenWindowsAutomatically = false
        settings.useWideViewPort = true
        settings.loadWithOverviewMode = true
        settings.builtInZoomControls = true
        settings.displayZoomControls = false
        webViewClient = client
        webChromeClient = chromeClient
        // The probe only appends text to the on-device media log. Pages can
        // call it too; the worst they can do is add log lines.
        addJavascriptInterface(mediaProbe, MediaProbe.INTERFACE_NAME)
    }
}

private object BrowserErrors {
    fun from(code: Int, description: String?, url: String?): BrowserError = when (code) {
        WebViewClient.ERROR_HOST_LOOKUP -> BrowserError(
            "Can't Find the Server",
            "You may be offline, or the address may be mistyped. Check mobile data or Wi-Fi.",
            url,
        )
        WebViewClient.ERROR_CONNECT -> BrowserError("Can't Connect", "The server didn't accept the connection.", url)
        WebViewClient.ERROR_TIMEOUT -> BrowserError("The Page Took Too Long", "The server didn't respond in time.", url)
        WebViewClient.ERROR_FAILED_SSL_HANDSHAKE -> BrowserError(
            "Connection Not Secure",
            "A secure connection to the site couldn't be established.",
            url,
        )
        WebViewClient.ERROR_UNSAFE_RESOURCE -> BrowserError(
            "Unsafe Site Blocked",
            "Google Safe Browsing flagged this page as unsafe.",
            url,
        )
        else -> BrowserError("Can't Open the Page", description ?: "Error $code", url)
    }
}
