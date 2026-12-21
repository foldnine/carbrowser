import Foundation
import WebKit

/// Owns the open tabs and the current selection. Tabs live only for the
/// app session (no tab restore in POC 0.1).
@MainActor
final class TabManager: ObservableObject {
    static let homeURL = URL(string: "https://m.youtube.com")!

    @Published private(set) var tabs: [BrowserTab] = []
    @Published private(set) var selectedTabID: BrowserTab.ID?

    private let mediaLog: MediaEventLog

    init(mediaLog: MediaEventLog) {
        self.mediaLog = mediaLog
        newTab(url: Self.homeURL)
    }

    var selectedTab: BrowserTab? {
        tabs.first { $0.id == selectedTabID } ?? tabs.first
    }

    @discardableResult
    func newTab(url: URL? = TabManager.homeURL) -> BrowserTab {
        let tab = makeTab(configuration: WebViewConfigurationFactory.make(mediaLog: mediaLog))
        tabs.append(tab)
        selectedTabID = tab.id
        if let url { tab.load(url) }
        return tab
    }

    func select(_ tab: BrowserTab) {
        guard tabs.contains(where: { $0.id == tab.id }) else { return }
        selectedTabID = tab.id
    }

    func close(_ tab: BrowserTab) {
        guard let index = tabs.firstIndex(where: { $0.id == tab.id }) else { return }
        tab.prepareForClose()
        tabs.remove(at: index)

        if tabs.isEmpty {
            newTab()
        } else if selectedTabID == tab.id {
            selectedTabID = tabs[min(index, tabs.count - 1)].id
        }
    }

    func close(atOffsets offsets: IndexSet) {
        for tab in offsets.map({ tabs[$0] }) {
            close(tab)
        }
    }

    // MARK: - Private

    private func makeTab(configuration: WKWebViewConfiguration) -> BrowserTab {
        let tab = BrowserTab(configuration: configuration)

        tab.openNewWindow = { [weak self, weak tab] childConfiguration in
            guard let self else { return nil }
            // WebKit requires the returned view to use exactly this configuration.
            let child = self.makeTab(configuration: childConfiguration)
            let openerIndex = tab.flatMap { opener in self.tabs.firstIndex { $0.id == opener.id } }
            if let openerIndex {
                self.tabs.insert(child, at: openerIndex + 1)
            } else {
                self.tabs.append(child)
            }
            self.selectedTabID = child.id
            return child.webView
        }

        tab.closeRequested = { [weak self, weak tab] in
            guard let self, let tab else { return }
            self.close(tab)
        }

        return tab
    }
}
