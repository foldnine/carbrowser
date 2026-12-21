package dev.foldnine.carbrowser

import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import dev.foldnine.carbrowser.bookmarks.BookmarkStore
import dev.foldnine.carbrowser.browser.TabManager
import dev.foldnine.carbrowser.media.MediaEventLog
import dev.foldnine.carbrowser.media.MediaMonitor
import dev.foldnine.carbrowser.ui.BrowserApp
import dev.foldnine.carbrowser.ui.CarBrowserTheme

/**
 * Single activity. It owns the WebViews (through TabManager), which is why the
 * manifest declares configChanges: rotation must not recreate it.
 *
 * No Android Auto / car-screen code: see docs/ANDROID.md.
 */
class MainActivity : ComponentActivity() {

    private lateinit var mediaLog: MediaEventLog
    private lateinit var mediaMonitor: MediaMonitor
    private lateinit var settings: AppSettings
    private lateinit var bookmarks: BookmarkStore
    private lateinit var tabManager: TabManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        mediaLog = MediaEventLog()
        settings = AppSettings(this)
        bookmarks = BookmarkStore(this)
        mediaMonitor = MediaMonitor(this, mediaLog).also { it.start(this) }
        tabManager = TabManager(
            context = this,
            mediaLog = mediaLog,
            openExternalIntent = ::openExternal,
            onFullscreenChanged = ::applyVideoFullscreen,
        )

        setContent {
            CarBrowserTheme {
                BrowserApp(tabManager, bookmarks, settings, mediaMonitor, mediaLog)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        tabManager.onAppForeground()
        mediaLog.record(MediaEventLog.Source.LIFECYCLE, "Foreground · route ${mediaMonitor.mediaRoute}")
    }

    override fun onStop() {
        mediaMonitor.refresh()
        mediaLog.record(
            MediaEventLog.Source.LIFECYCLE,
            "Background · WebViews ${if (settings.keepWebViewRunning) "kept running" else "paused"} · route ${mediaMonitor.mediaRoute}",
        )
        tabManager.onAppBackground(settings.keepWebViewRunning)
        super.onStop()
    }

    override fun onDestroy() {
        mediaMonitor.stop()
        tabManager.destroyAll()
        super.onDestroy()
    }

    private fun openExternal(intent: Intent): Boolean =
        try {
            startActivity(intent)
            true
        } catch (e: ActivityNotFoundException) {
            false
        }

    /** Hide system bars while a video is full screen. */
    private fun applyVideoFullscreen(enabled: Boolean) {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        if (enabled) {
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }
}
