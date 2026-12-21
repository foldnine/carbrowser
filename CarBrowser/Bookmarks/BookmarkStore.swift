import Foundation

struct Bookmark: Codable, Identifiable, Hashable {
    var id = UUID()
    var title: String
    var url: URL
    var createdAt = Date()
}

/// Local-only bookmarks, stored as JSON in Application Support.
/// No sync, no backend.
@MainActor
final class BookmarkStore: ObservableObject {
    @Published private(set) var bookmarks: [Bookmark] = []
    @Published private(set) var lastError: String?

    private let fileURL: URL

    init(fileURL: URL? = nil) {
        self.fileURL = fileURL ?? FileManager.default
            .urls(for: .applicationSupportDirectory, in: .userDomainMask)[0]
            .appendingPathComponent("bookmarks.json")
        load()
    }

    func isBookmarked(_ url: URL?) -> Bool {
        guard let url else { return false }
        return bookmarks.contains { Self.key($0.url) == Self.key(url) }
    }

    func toggle(url: URL, title: String) {
        if isBookmarked(url) {
            bookmarks.removeAll { Self.key($0.url) == Self.key(url) }
        } else {
            let cleanTitle = title.trimmingCharacters(in: .whitespacesAndNewlines)
            bookmarks.insert(Bookmark(title: cleanTitle.isEmpty ? (url.host ?? url.absoluteString) : cleanTitle,
                                      url: url), at: 0)
        }
        save()
    }

    func remove(atOffsets offsets: IndexSet) {
        bookmarks.remove(atOffsets: offsets)
        save()
    }

    func move(fromOffsets source: IndexSet, toOffset destination: Int) {
        bookmarks.move(fromOffsets: source, toOffset: destination)
        save()
    }

    // MARK: - Persistence

    private func load() {
        guard FileManager.default.fileExists(atPath: fileURL.path) else { return }
        do {
            let data = try Data(contentsOf: fileURL)
            bookmarks = try JSONDecoder().decode([Bookmark].self, from: data)
        } catch {
            // Keep the unreadable file untouched; just report it.
            lastError = "Couldn't read saved bookmarks: \(error.localizedDescription)"
        }
    }

    private func save() {
        do {
            try FileManager.default.createDirectory(at: fileURL.deletingLastPathComponent(),
                                                    withIntermediateDirectories: true)
            let data = try JSONEncoder().encode(bookmarks)
            try data.write(to: fileURL, options: .atomic)
            lastError = nil
        } catch {
            lastError = "Couldn't save bookmarks: \(error.localizedDescription)"
        }
    }

    /// Compare URLs ignoring a trailing slash and fragment.
    private static func key(_ url: URL) -> String {
        var components = URLComponents(url: url, resolvingAgainstBaseURL: false)
        components?.fragment = nil
        var string = components?.string ?? url.absoluteString
        if string.hasSuffix("/") { string.removeLast() }
        return string.lowercased()
    }
}
