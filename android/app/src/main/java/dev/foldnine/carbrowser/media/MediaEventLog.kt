package dev.foldnine.carbrowser.media

import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.mutableStateListOf

/**
 * In-memory, on-device log for the media experiments. Never persisted or
 * sent anywhere; gone when the app process ends. Safe to call from any
 * thread (JavaScript-interface calls arrive on a background thread).
 */
class MediaEventLog {
    enum class Source(val label: String) {
        AUDIO("Audio"),
        ROUTE("Route"),
        CAR("Car"),
        LIFECYCLE("App"),
        PAGE("Page"),
    }

    data class Entry(val id: Long, val timeMillis: Long, val source: Source, val message: String)

    /** Newest first. */
    val entries = mutableStateListOf<Entry>()

    private val mainHandler = Handler(Looper.getMainLooper())
    private var nextId = 0L

    fun record(source: Source, message: String) {
        val time = System.currentTimeMillis()
        if (Looper.myLooper() == Looper.getMainLooper()) {
            add(time, source, message)
        } else {
            mainHandler.post { add(time, source, message) }
        }
    }

    fun clear() = entries.clear()

    private fun add(time: Long, source: Source, message: String) {
        entries.add(0, Entry(nextId++, time, source, message))
        while (entries.size > CAPACITY) entries.removeAt(entries.lastIndex)
    }

    private companion object {
        const val CAPACITY = 300
    }
}
