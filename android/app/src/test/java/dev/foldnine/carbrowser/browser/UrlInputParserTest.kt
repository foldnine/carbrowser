package dev.foldnine.carbrowser.browser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UrlInputParserTest {

    private fun go(input: String) = UrlInputParser.destination(input, SearchEngine.DUCK_DUCK_GO)

    @Test fun emptyInputDoesNothing() {
        assertNull(go("   "))
    }

    @Test fun bareDomainGetsHttps() {
        assertEquals("https://example.com", go("example.com"))
        assertEquals("https://m.youtube.com/watch?v=abc", go("m.youtube.com/watch?v=abc"))
    }

    @Test fun explicitHttpUrlsAreKept() {
        assertEquals("https://www.youtube.com/", go("https://www.youtube.com/"))
        assertEquals("http://neverssl.com", go("http://neverssl.com"))
    }

    @Test fun localAddressesAreUrls() {
        assertEquals("https://localhost:3000", go("localhost:3000"))
        assertEquals("https://192.168.1.1", go("192.168.1.1"))
    }

    @Test fun wordsBecomeSearches() {
        assertEquals("https://duckduckgo.com/?q=cats", go("cats"))
        assertEquals("https://duckduckgo.com/?q=road+trip+playlist", go("road trip playlist"))
        assertEquals("https://duckduckgo.com/?q=3.14", go("3.14"))
    }

    @Test fun plusSignIsEscapedInSearches() {
        assertEquals("https://duckduckgo.com/?q=c%2B%2B+tutorial", go("c++ tutorial"))
    }

    @Test fun unsupportedSchemesBecomeSearches() {
        assertEquals(SearchEngine.DUCK_DUCK_GO.searchUrl("javascript:alert(1)"), go("javascript:alert(1)"))
        assertEquals(SearchEngine.DUCK_DUCK_GO.searchUrl("ftp://example.com"), go("ftp://example.com"))
    }

    @Test fun googleEngineIsUsedWhenSelected() {
        assertEquals(
            "https://www.google.com/search?q=cats",
            UrlInputParser.destination("cats", SearchEngine.GOOGLE),
        )
    }
}
