package dev.foldnine.carbrowser.browser

import java.net.URI
import java.net.URLEncoder

enum class SearchEngine(val displayName: String, private val baseUrl: String) {
    DUCK_DUCK_GO("DuckDuckGo", "https://duckduckgo.com/?q="),
    GOOGLE("Google", "https://www.google.com/search?q=");

    /** URLEncoder turns spaces into "+" and "+" into "%2B", so "c++" survives. */
    fun searchUrl(query: String): String = baseUrl + URLEncoder.encode(query, "UTF-8")
}

/**
 * Turns address-bar text into a URL to load: a web address if it looks like
 * one, otherwise a search. Pure JVM code (no android.* imports) so it is
 * covered by local unit tests. Same rules as the iOS URLInputParser.
 */
object UrlInputParser {

    fun destination(rawInput: String, engine: SearchEngine): String? {
        val input = rawInput.trim()
        if (input.isEmpty()) return null
        return webUrl(input) ?: engine.searchUrl(input)
    }

    /**
     * Returns a URL only for http(s) addresses or text that looks like a host
     * ("example.com", "example.com/path", "192.168.1.1:8080", "localhost:3000").
     */
    fun webUrl(input: String): String? {
        if (input.any { it.isWhitespace() }) return null
        val lower = input.lowercase()

        if (lower.startsWith("http://") || lower.startsWith("https://")) {
            return if (hostOf(input).isNullOrEmpty()) null else input
        }
        // Other explicit schemes (ftp://, file://, javascript:, intent://) are
        // never loaded from the address bar; they become a search.
        if ("://" in lower || lower.startsWith("javascript:")) return null

        val candidate = "https://$input"
        val host = hostOf(candidate) ?: return null
        return if (looksLikeHost(host)) candidate else null
    }

    private fun hostOf(url: String): String? =
        try {
            URI(url).host
        } catch (e: Exception) {
            null
        }

    private fun looksLikeHost(host: String): Boolean {
        if (host.equals("localhost", ignoreCase = true)) return true
        val labels = host.split(".")
        if (labels.size < 2 || labels.any { it.isEmpty() }) return false

        val isIpv4 = labels.size == 4 && labels.all { label -> label.toIntOrNull()?.let { it in 0..255 } == true }
        if (isIpv4) return true

        val tld = labels.last()
        return tld.length >= 2 &&
            tld.all { it.isLetterOrDigit() || it == '-' } &&
            !tld.all { it.isDigit() }
    }
}
