package dev.foldnine.carbrowser

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import dev.foldnine.carbrowser.browser.SearchEngine

/** Small local preferences (SharedPreferences). */
class AppSettings(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    var searchEngine by mutableStateOf(
        SearchEngine.entries.firstOrNull { it.name == prefs.getString(KEY_ENGINE, null) }
            ?: SearchEngine.DUCK_DUCK_GO,
    )
        private set

    /** Media experiment: don't pause WebViews when the app goes to the background. */
    var keepWebViewRunning by mutableStateOf(prefs.getBoolean(KEY_KEEP_RUNNING, false))
        private set

    fun updateSearchEngine(engine: SearchEngine) {
        searchEngine = engine
        prefs.edit { putString(KEY_ENGINE, engine.name) }
    }

    fun updateKeepWebViewRunning(enabled: Boolean) {
        keepWebViewRunning = enabled
        prefs.edit { putBoolean(KEY_KEEP_RUNNING, enabled) }
    }

    private companion object {
        const val KEY_ENGINE = "searchEngine"
        const val KEY_KEEP_RUNNING = "media.keepWebViewRunning"
    }
}
