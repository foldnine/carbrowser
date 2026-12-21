package dev.foldnine.carbrowser.ui

import android.content.Intent
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import dev.foldnine.carbrowser.AppSettings
import dev.foldnine.carbrowser.bookmarks.BookmarkStore
import dev.foldnine.carbrowser.browser.BrowserError
import dev.foldnine.carbrowser.browser.BrowserTab
import dev.foldnine.carbrowser.browser.SearchEngine
import dev.foldnine.carbrowser.browser.TabManager
import dev.foldnine.carbrowser.browser.UrlInputParser
import dev.foldnine.carbrowser.media.MediaEventLog
import dev.foldnine.carbrowser.media.MediaMonitor

enum class Overlay { NONE, TABS, BOOKMARKS, MEDIA }

@Composable
fun BrowserApp(
    tabManager: TabManager,
    bookmarks: BookmarkStore,
    settings: AppSettings,
    media: MediaMonitor,
    log: MediaEventLog,
) {
    var overlay by rememberSaveable { mutableStateOf(Overlay.NONE) }
    val tab = tabManager.selectedTab ?: return
    val close = { overlay = Overlay.NONE }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        // The browser stays composed under the overlays so the WebView stays
        // attached (detaching it would make sites like YouTube pause).
        BrowserScreen(tab, tabManager, bookmarks, settings, media) { overlay = it }

        when (overlay) {
            Overlay.TABS -> TabsPanel(tabManager, onClose = close)
            Overlay.BOOKMARKS -> BookmarksPanel(bookmarks, onOpen = { tab.load(it); close() }, onClose = close)
            Overlay.MEDIA -> MediaDiagnosticsPanel(media, log, settings, onClose = close)
            Overlay.NONE -> Unit
        }

        tabManager.fullscreenView?.let { fullscreen ->
            key(fullscreen.view) {
                AndroidView(
                    factory = { fullscreen.view.also { (it.parent as? ViewGroup)?.removeView(it) } },
                    modifier = Modifier.fillMaxSize().background(Color.Black),
                )
            }
        }
    }

    // Declared last = highest priority.
    BackHandler(enabled = overlay != Overlay.NONE) { close() }
    BackHandler(enabled = tabManager.fullscreenView != null) { tabManager.exitFullscreen() }
}

@Composable
private fun BrowserScreen(
    tab: BrowserTab,
    tabManager: TabManager,
    bookmarks: BookmarkStore,
    settings: AppSettings,
    media: MediaMonitor,
    showOverlay: (Overlay) -> Unit,
) {
    BackHandler(enabled = tab.canGoBack) { tab.goBack() }

    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
        AddressBar(tab, bookmarks, settings.searchEngine)

        if (tab.isLoading) {
            LinearProgressIndicator(progress = { tab.progress / 100f }, modifier = Modifier.fillMaxWidth())
        } else {
            Spacer(Modifier.height(4.dp))
        }

        if (media.isCarConnected) CarSafetyBanner()

        Box(Modifier.weight(1f).fillMaxWidth()) {
            key(tab.id, tab.webView) {
                AndroidView(
                    factory = { tab.webView.also { (it.parent as? ViewGroup)?.removeView(it) } },
                    modifier = Modifier.fillMaxSize(),
                )
            }
            tab.error?.let { ErrorPanel(it, onRetry = tab::retry, onDismiss = tab::dismissError) }
        }

        HorizontalDivider()
        BottomBar(tab, tabManager, settings, showOverlay)
    }
}

@Composable
private fun AddressBar(tab: BrowserTab, bookmarks: BookmarkStore, engine: SearchEngine) {
    var focused by remember { mutableStateOf(false) }
    var text by remember(tab.id) { mutableStateOf("") }
    val focusManager = LocalFocusManager.current

    // Host only while not editing; the full URL while editing.
    LaunchedEffect(tab.url, focused) {
        if (!focused) text = tab.url?.let { android.net.Uri.parse(it).host ?: it }.orEmpty()
    }

    OutlinedTextField(
        value = text,
        onValueChange = { text = it },
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .onFocusChanged { state ->
                if (state.isFocused && !focused) text = tab.url.orEmpty()
                focused = state.isFocused
            },
        singleLine = true,
        shape = RoundedCornerShape(24.dp),
        placeholder = { Text("Search or enter website") },
        leadingIcon = {
            val url = tab.url
            when {
                focused || url == null -> Icon(Icons.Filled.Search, contentDescription = null)
                tab.isSecure -> Icon(Icons.Filled.Lock, contentDescription = "Secure connection")
                else -> Icon(Icons.Filled.Warning, contentDescription = "Not secure", tint = Color(0xFFE65100))
            }
        },
        trailingIcon = {
            val url = tab.url
            if (focused && text.isNotEmpty()) {
                IconButton(onClick = { text = "" }) { Icon(Icons.Filled.Clear, contentDescription = "Clear") }
            } else if (!focused && url != null) {
                val saved = bookmarks.isBookmarked(url)
                IconButton(onClick = { bookmarks.toggle(url, tab.title) }) {
                    Icon(
                        if (saved) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        contentDescription = if (saved) "Remove bookmark" else "Add bookmark",
                    )
                }
            }
        },
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.None,
            autoCorrectEnabled = false,
            keyboardType = KeyboardType.Uri,
            imeAction = ImeAction.Go,
        ),
        keyboardActions = KeyboardActions(onGo = {
            UrlInputParser.destination(text, engine)?.let {
                tab.load(it)
                focusManager.clearFocus()
            }
        }),
    )
}

@Composable
private fun BottomBar(tab: BrowserTab, tabManager: TabManager, settings: AppSettings, showOverlay: (Overlay) -> Unit) {
    val context = LocalContext.current
    var menuOpen by remember { mutableStateOf(false) }

    Row(
        Modifier.fillMaxWidth().padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = tab::goBack, enabled = tab.canGoBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
        }
        IconButton(onClick = tab::goForward, enabled = tab.canGoForward) {
            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Forward")
        }
        IconButton(onClick = tab::reloadOrStop) {
            if (tab.isLoading) {
                Icon(Icons.Filled.Close, contentDescription = "Stop")
            } else {
                Icon(Icons.Filled.Refresh, contentDescription = "Reload")
            }
        }
        IconButton(onClick = { showOverlay(Overlay.BOOKMARKS) }) {
            Icon(Icons.AutoMirrored.Filled.List, contentDescription = "Bookmarks")
        }
        IconButton(onClick = { showOverlay(Overlay.TABS) }) {
            Box(
                Modifier.size(22.dp).border(2.dp, LocalContentColor.current, RoundedCornerShape(5.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Text("${tabManager.tabs.size}", fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }
        Box {
            IconButton(onClick = { menuOpen = true }) {
                Icon(Icons.Filled.MoreVert, contentDescription = "More")
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(text = { Text("New tab") }, onClick = {
                    menuOpen = false
                    tabManager.newTab()
                })
                tab.url?.let { url ->
                    DropdownMenuItem(text = { Text("Share") }, onClick = {
                        menuOpen = false
                        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, url)
                        context.startActivity(Intent.createChooser(send, null))
                    })
                }
                HorizontalDivider()
                Text(
                    "Search engine",
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                )
                SearchEngine.entries.forEach { engine ->
                    DropdownMenuItem(
                        text = { Text(engine.displayName) },
                        leadingIcon = { RadioButton(selected = settings.searchEngine == engine, onClick = null) },
                        onClick = {
                            settings.updateSearchEngine(engine)
                            menuOpen = false
                        },
                    )
                }
                HorizontalDivider()
                DropdownMenuItem(text = { Text("Media diagnostics") }, onClick = {
                    menuOpen = false
                    showOverlay(Overlay.MEDIA)
                })
            }
        }
    }
}

@Composable
private fun ErrorPanel(error: BrowserError, onRetry: () -> Unit, onDismiss: () -> Unit) {
    Surface(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().padding(32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(Icons.Filled.Warning, contentDescription = null, modifier = Modifier.size(48.dp))
            Spacer(Modifier.height(12.dp))
            Text(error.title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
            Spacer(Modifier.height(8.dp))
            Text(error.message, textAlign = TextAlign.Center)
            error.failingUrl?.let { android.net.Uri.parse(it).host }?.let { host ->
                Text(host, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(16.dp))
            Button(onClick = onRetry) { Text("Try again") }
            TextButton(onClick = onDismiss) { Text("Dismiss") }
        }
    }
}

/** Shown while Android Auto is connected. Nothing is shown on the car's screen. */
@Composable
private fun CarSafetyBanner() {
    Text(
        "Connected to Android Auto. Don't watch video while driving.",
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0x33FF9800))
            .padding(vertical = 6.dp),
        textAlign = TextAlign.Center,
        style = MaterialTheme.typography.labelLarge,
    )
}
