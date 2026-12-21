package dev.foldnine.carbrowser.browser

import android.content.Context
import android.content.Intent
import android.os.Message
import android.view.View
import android.webkit.WebChromeClient
import android.webkit.WebView
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.foldnine.carbrowser.media.MediaEventLog

/**
 * Owns the open tabs, the selection and the full-screen video view.
 * Tabs live only while the app runs (no restore in POC 0.1).
 */
class TabManager(
    private val context: Context,
    private val mediaLog: MediaEventLog,
    private val openExternalIntent: (Intent) -> Boolean,
    private val onFullscreenChanged: (Boolean) -> Unit,
) : BrowserTab.Host {

    data class FullscreenView(val view: View, val callback: WebChromeClient.CustomViewCallback)

    val tabs = mutableStateListOf<BrowserTab>()
    var selectedTabId by mutableLongStateOf(-1L)
        private set
    var fullscreenView by mutableStateOf<FullscreenView?>(null)
        private set

    private var nextId = 0L

    val selectedTab: BrowserTab?
        get() = tabs.firstOrNull { it.id == selectedTabId } ?: tabs.firstOrNull()

    init {
        newTab()
    }

    fun newTab(url: String? = HOME_URL): BrowserTab {
        val tab = makeTab()
        tabs.add(tab)
        selectedTabId = tab.id
        url?.let(tab::load)
        return tab
    }

    fun select(tab: BrowserTab) {
        if (tabs.any { it.id == tab.id }) selectedTabId = tab.id
    }

    fun close(tab: BrowserTab) {
        val index = tabs.indexOfFirst { it.id == tab.id }
        if (index < 0) return
        tabs.removeAt(index)
        tab.destroy()
        when {
            tabs.isEmpty() -> newTab()
            selectedTabId == tab.id -> selectedTabId = tabs[minOf(index, tabs.lastIndex)].id
        }
    }

    fun exitFullscreen() {
        fullscreenView?.callback?.onCustomViewHidden()
        onHideCustomView()
    }

    /**
     * Experiment: when [keepRunning] is false, WebViews are paused in the
     * background (normal browser behaviour; media stops). When true, they
     * are left running, but Android may still freeze or kill the app, and
     * sites such as YouTube pause on their own when the page is hidden.
     */
    fun onAppBackground(keepRunning: Boolean) {
        if (!keepRunning) tabs.forEach { it.webView.onPause() }
    }

    fun onAppForeground() {
        tabs.forEach { it.webView.onResume() }
    }

    fun destroyAll() {
        tabs.forEach(BrowserTab::destroy)
        tabs.clear()
    }

    // BrowserTab.Host

    override fun onCreateWindow(opener: BrowserTab, resultMsg: Message): Boolean {
        val transport = resultMsg.obj as? WebView.WebViewTransport ?: return false
        val child = makeTab()
        val openerIndex = tabs.indexOfFirst { it.id == opener.id }
        if (openerIndex >= 0) tabs.add(openerIndex + 1, child) else tabs.add(child)
        selectedTabId = child.id
        transport.webView = child.webView
        resultMsg.sendToTarget()
        return true
    }

    override fun onCloseWindow(tab: BrowserTab) = close(tab)

    override fun onShowCustomView(view: View, callback: WebChromeClient.CustomViewCallback) {
        if (fullscreenView != null) {
            callback.onCustomViewHidden()
            return
        }
        fullscreenView = FullscreenView(view, callback)
        onFullscreenChanged(true)
    }

    override fun onHideCustomView() {
        if (fullscreenView == null) return
        fullscreenView = null
        onFullscreenChanged(false)
    }

    override fun openExternal(intent: Intent): Boolean = openExternalIntent(intent)

    private fun makeTab() = BrowserTab(nextId++, context, this, mediaLog)

    companion object {
        const val HOME_URL = "https://m.youtube.com"
    }
}
