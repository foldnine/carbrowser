package dev.foldnine.carbrowser.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.foldnine.carbrowser.AppSettings
import dev.foldnine.carbrowser.bookmarks.BookmarkStore
import dev.foldnine.carbrowser.browser.TabManager
import dev.foldnine.carbrowser.media.MediaEventLog
import dev.foldnine.carbrowser.media.MediaMonitor
import java.text.DateFormat
import java.util.Date

/** Full-screen panel with a title row; drawn over the browser. */
@Composable
private fun Panel(
    title: String,
    onClose: () -> Unit,
    actions: @Composable () -> Unit = {},
    content: @Composable () -> Unit,
) {
    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f).padding(start = 8.dp))
                actions()
                TextButton(onClick = onClose) { Text("Done") }
            }
            HorizontalDivider()
            content()
        }
    }
}

@Composable
private fun TwoLineRow(
    title: String,
    subtitle: String?,
    modifier: Modifier = Modifier,
    trailing: @Composable () -> Unit = {},
) {
    Row(modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!subtitle.isNullOrEmpty()) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        trailing()
    }
}

private fun hostOf(url: String?): String? = url?.let { android.net.Uri.parse(it).host ?: it }

@Composable
fun TabsPanel(tabManager: TabManager, onClose: () -> Unit) {
    Panel(
        title = "${tabManager.tabs.size} tabs",
        onClose = onClose,
        actions = {
            IconButton(onClick = {
                tabManager.newTab()
                onClose()
            }) { Icon(Icons.Filled.Add, contentDescription = "New tab") }
        },
    ) {
        LazyColumn {
            items(tabManager.tabs, key = { it.id }) { tab ->
                TwoLineRow(
                    title = tab.displayTitle,
                    subtitle = hostOf(tab.url),
                    modifier = Modifier.clickable {
                        tabManager.select(tab)
                        onClose()
                    },
                ) {
                    if (tab.id == tabManager.selectedTab?.id) {
                        Icon(Icons.Filled.Check, contentDescription = "Current tab")
                    }
                    IconButton(onClick = { tabManager.close(tab) }) {
                        Icon(Icons.Filled.Close, contentDescription = "Close tab")
                    }
                }
                HorizontalDivider()
            }
        }
    }
}

@Composable
fun BookmarksPanel(bookmarks: BookmarkStore, onOpen: (String) -> Unit, onClose: () -> Unit) {
    Panel(title = "Bookmarks", onClose = onClose) {
        bookmarks.lastError?.let {
            Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(16.dp))
        }
        if (bookmarks.bookmarks.isEmpty()) {
            Text(
                "No bookmarks yet. Tap the heart in the address bar to save a page.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(24.dp),
            )
        }
        LazyColumn {
            items(bookmarks.bookmarks, key = { it.id }) { bookmark ->
                TwoLineRow(
                    title = bookmark.title,
                    subtitle = hostOf(bookmark.url),
                    modifier = Modifier.clickable { onOpen(bookmark.url) },
                ) {
                    IconButton(onClick = { bookmarks.remove(bookmark) }) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete bookmark")
                    }
                }
                HorizontalDivider()
            }
        }
    }
}

@Composable
fun MediaDiagnosticsPanel(media: MediaMonitor, log: MediaEventLog, settings: AppSettings, onClose: () -> Unit) {
    val timeFormat = DateFormat.getTimeInstance(DateFormat.MEDIUM)

    Panel(
        title = "Media diagnostics",
        onClose = onClose,
        actions = { TextButton(onClick = log::clear) { Text("Clear log") } },
    ) {
        LazyColumn(Modifier.fillMaxSize()) {
            item {
                Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Keep web pages running in background")
                        Text(
                            "Experimental. Off: pages pause when you leave the app (normal). On: pages keep running, " +
                                "but Android may still freeze the app and YouTube usually pauses itself.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(checked = settings.keepWebViewRunning, onCheckedChange = settings::updateKeepWebViewRunning)
                }
                HorizontalDivider()
                StateRow("Media audio route", media.mediaRoute)
                StateRow("Car connection", media.carConnection)
                StateRow("Active players (this app)", media.activePlayers.toString())
                TextButton(onClick = media::refresh, modifier = Modifier.padding(horizontal = 8.dp)) { Text("Refresh") }
                HorizontalDivider()
                Text(
                    "Event log",
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 4.dp),
                )
                if (log.entries.isEmpty()) {
                    Text(
                        "No events yet. Play a video, leave the app, connect Android Auto or take a call, then come back.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
            }
            items(log.entries, key = { it.id }) { entry ->
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text(entry.source.label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        Text(timeFormat.format(Date(entry.timeMillis)), style = MaterialTheme.typography.labelSmall)
                    }
                    Text(entry.message, style = MaterialTheme.typography.bodySmall)
                }
            }
            item {
                HorizontalDivider()
                Text(
                    "Known limits: background playback is not guaranteed. YouTube's website normally pauses when the page " +
                        "is hidden; background play is a YouTube Premium feature of YouTube's own apps. Android Auto: audio " +
                        "plays through the car like any app's; nothing from this app appears on the car's screen.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp),
                )
            }
        }
    }
}

@Composable
private fun StateRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
        Text(label, modifier = Modifier.weight(1f))
        Text(value, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
