import SwiftUI

@main
struct CarBrowserApp: App {
    @StateObject private var media: MediaSessionController
    @StateObject private var tabManager: TabManager
    @StateObject private var bookmarks = BookmarkStore()
    @Environment(\.scenePhase) private var scenePhase

    init() {
        let media = MediaSessionController()
        _media = StateObject(wrappedValue: media)
        _tabManager = StateObject(wrappedValue: TabManager(mediaLog: media.log))
    }

    var body: some Scene {
        WindowGroup {
            ContentView()
                .environmentObject(tabManager)
                .environmentObject(bookmarks)
                .environmentObject(media)
        }
        .onChange(of: scenePhase) { _, phase in
            media.scenePhaseChanged(to: phase)
        }
    }
}

// No CarPlay scene is declared. A CarPlay scene requires an Apple-granted
// CarPlay entitlement (see docs/CARPLAY.md); adding one without it would not
// work and is intentionally not attempted.
