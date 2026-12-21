import SwiftUI

struct ContentView: View {
    @EnvironmentObject private var tabManager: TabManager
    @EnvironmentObject private var media: MediaSessionController

    @State private var sheet: BrowserSheet?

    var body: some View {
        Group {
            if let tab = tabManager.selectedTab {
                BrowserView(tab: tab, sheet: $sheet)
                    // A fresh view per tab so address-bar state never leaks between tabs.
                    .id(tab.id)
            }
        }
        .sheet(item: $sheet) { sheet in
            switch sheet {
            case .tabs:
                TabsView()
            case .bookmarks:
                BookmarksView { url in
                    tabManager.selectedTab?.load(url)
                }
            case .media:
                MediaDiagnosticsView(log: media.log)
            }
        }
    }
}
