import Foundation

/// In-memory, on-device log for the media experiments. Nothing is persisted
/// or sent anywhere; it is cleared when the app quits.
@MainActor
final class MediaEventLog: ObservableObject {
    enum Source: String {
        case session = "Session"
        case interruption = "Interruption"
        case route = "Route"
        case lifecycle = "App"
        case page = "Page"
    }

    struct Entry: Identifiable {
        let id = UUID()
        let date: Date
        let source: Source
        let message: String
    }

    private let capacity = 300

    /// Newest first.
    @Published private(set) var entries: [Entry] = []

    func record(_ source: Source, _ message: String) {
        entries.insert(Entry(date: Date(), source: source, message: message), at: 0)
        if entries.count > capacity {
            entries.removeLast(entries.count - capacity)
        }
    }

    func clear() {
        entries.removeAll()
    }
}
