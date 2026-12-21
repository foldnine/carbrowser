import SwiftUI

enum BrowserSheet: String, Identifiable {
    case tabs, bookmarks, media
    var id: String { rawValue }
}

/// The browser screen for one tab: address bar, progress, page, toolbar.
struct BrowserView: View {
    @ObservedObject var tab: BrowserTab
    @Binding var sheet: BrowserSheet?

    @EnvironmentObject private var tabManager: TabManager
    @EnvironmentObject private var media: MediaSessionController
    @AppStorage("searchEngine") private var searchEngine: SearchEngine = .duckDuckGo

    var body: some View {
        VStack(spacing: 0) {
            AddressBar(tab: tab, searchEngine: searchEngine)

            ProgressView(value: tab.progress)
                .progressViewStyle(.linear)
                .opacity(tab.isLoading ? 1 : 0)
                .animation(.easeOut(duration: 0.2), value: tab.isLoading)
                .accessibilityHidden(!tab.isLoading)

            if media.isCarAudioRoute {
                CarSafetyBanner()
            }

            ZStack {
                WebViewContainer(webView: tab.webView)
                if let error = tab.error {
                    ErrorOverlay(error: error, retry: tab.retry, dismiss: tab.dismissError)
                }
            }

            Divider()
            toolbar
        }
    }

    private var toolbar: some View {
        HStack {
            toolbarButton("chevron.backward", label: "Back", enabled: tab.canGoBack, action: tab.goBack)
            Spacer()
            toolbarButton("chevron.forward", label: "Forward", enabled: tab.canGoForward, action: tab.goForward)
            Spacer()
            toolbarButton(tab.isLoading ? "xmark" : "arrow.clockwise",
                          label: tab.isLoading ? "Stop" : "Reload",
                          enabled: true, action: tab.reloadOrStop)
            Spacer()
            toolbarButton("book", label: "Bookmarks", enabled: true) { sheet = .bookmarks }
            Spacer()
            Button { sheet = .tabs } label: {
                Image(systemName: "square.on.square")
                    .overlay {
                        Text("\(tabManager.tabs.count)")
                            .font(.system(size: 9, weight: .bold))
                            .offset(x: 2, y: 2)
                    }
                    .frame(width: 44, height: 44)
            }
            .accessibilityLabel("Tabs, \(tabManager.tabs.count) open")
            Spacer()
            moreMenu
        }
        .font(.title3)
        .padding(.horizontal, 16)
        .background(.bar)
    }

    private var moreMenu: some View {
        Menu {
            Button { tabManager.newTab() } label: { Label("New Tab", systemImage: "plus.square.on.square") }
            if let url = tab.url {
                ShareLink(item: url) { Label("Share", systemImage: "square.and.arrow.up") }
            }
            Picker(selection: $searchEngine) {
                ForEach(SearchEngine.allCases) { engine in
                    Text(engine.displayName).tag(engine)
                }
            } label: {
                Label("Search Engine", systemImage: "magnifyingglass")
            }
            .pickerStyle(.menu)
            Divider()
            Button { sheet = .media } label: { Label("Media Diagnostics", systemImage: "waveform") }
        } label: {
            Image(systemName: "ellipsis.circle").frame(width: 44, height: 44)
        }
        .accessibilityLabel("More")
    }

    private func toolbarButton(_ systemImage: String, label: String, enabled: Bool,
                               action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Image(systemName: systemImage).frame(width: 44, height: 44)
        }
        .disabled(!enabled)
        .accessibilityLabel(label)
    }
}

private struct ErrorOverlay: View {
    let error: BrowserError
    let retry: () -> Void
    let dismiss: () -> Void

    var body: some View {
        ContentUnavailableView {
            Label(error.title, systemImage: error.systemImage)
        } description: {
            VStack(spacing: 6) {
                Text(error.message)
                if let host = error.failingURL?.host {
                    Text(host).font(.footnote).foregroundStyle(.secondary)
                }
            }
        } actions: {
            Button("Try Again", action: retry).buttonStyle(.borderedProminent)
            Button("Dismiss", action: dismiss)
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background(Color(.systemBackground))
    }
}

/// Shown while audio is routed to CarPlay. The app never shows anything on
/// the car's display; this is a reminder about the phone screen.
private struct CarSafetyBanner: View {
    var body: some View {
        Label("Connected to car audio. Don't watch video while driving.", systemImage: "car.fill")
            .font(.footnote.weight(.medium))
            .frame(maxWidth: .infinity)
            .padding(.vertical, 6)
            .background(Color.orange.opacity(0.2))
    }
}
