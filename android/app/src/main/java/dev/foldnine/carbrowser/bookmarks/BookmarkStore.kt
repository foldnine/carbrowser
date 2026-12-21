package dev.foldnine.carbrowser.bookmarks

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class Bookmark(val id: String, val title: String, val url: String, val createdAt: Long)

/** Local-only bookmarks stored as JSON in the app's private files. No sync. */
class BookmarkStore(context: Context) {
    private val file = File(context.filesDir, "bookmarks.json")

    val bookmarks = mutableStateListOf<Bookmark>()
    var lastError by mutableStateOf<String?>(null)
        private set

    init {
        load()
    }

    fun isBookmarked(url: String?): Boolean =
        url != null && bookmarks.any { key(it.url) == key(url) }

    fun toggle(url: String, title: String) {
        if (isBookmarked(url)) {
            bookmarks.removeAll { key(it.url) == key(url) }
        } else {
            val cleanTitle = title.trim().ifEmpty { android.net.Uri.parse(url).host ?: url }
            bookmarks.add(0, Bookmark(UUID.randomUUID().toString(), cleanTitle, url, System.currentTimeMillis()))
        }
        save()
    }

    fun remove(bookmark: Bookmark) {
        bookmarks.removeAll { it.id == bookmark.id }
        save()
    }

    private fun load() {
        if (!file.exists()) return
        try {
            val array = JSONArray(file.readText())
            val loaded = (0 until array.length()).map { i ->
                val o = array.getJSONObject(i)
                Bookmark(o.getString("id"), o.getString("title"), o.getString("url"), o.optLong("createdAt"))
            }
            bookmarks.addAll(loaded)
        } catch (e: Exception) {
            // Leave the unreadable file untouched; just report it.
            lastError = "Couldn't read saved bookmarks: ${e.message}"
        }
    }

    private fun save() {
        try {
            val array = JSONArray()
            bookmarks.forEach { b ->
                array.put(
                    JSONObject()
                        .put("id", b.id)
                        .put("title", b.title)
                        .put("url", b.url)
                        .put("createdAt", b.createdAt),
                )
            }
            // Write to a temp file, then rename, so a crash never leaves half a file.
            val temp = File(file.parentFile, "${file.name}.tmp")
            temp.writeText(array.toString())
            if (!temp.renameTo(file)) {
                file.delete()
                temp.renameTo(file)
            }
            lastError = null
        } catch (e: Exception) {
            lastError = "Couldn't save bookmarks: ${e.message}"
        }
    }

    /** Compare URLs ignoring the fragment, a trailing slash and case. */
    private fun key(url: String): String = url.substringBefore('#').trimEnd('/').lowercase()
}
