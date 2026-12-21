import SwiftUI

struct BookmarksView: View {
    @EnvironmentObject private var store: BookmarkStore
    @Environment(\.dismiss) private var dismiss

    /// Called with the chosen bookmark's URL.
    let onOpen: (URL) -> Void

    var body: some View {
        NavigationStack {
            Group {
                if store.bookmarks.isEmpty {
                    ContentUnavailableView("No Bookmarks",
                                           systemImage: "book",
                                           description: Text("Tap the star in the address bar to bookmark a page."))
                } else {
                    List {
                        if let error = store.lastError {
                            Text(error).font(.footnote).foregroundStyle(.red)
                        }
                        ForEach(store.bookmarks) { bookmark in
                            Button {
                                onOpen(bookmark.url)
                                dismiss()
                            } label: {
                                VStack(alignment: .leading, spacing: 2) {
                                    Text(bookmark.title).lineLimit(1)
                                    Text(bookmark.url.host ?? bookmark.url.absoluteString)
                                        .font(.caption)
                                        .foregroundStyle(.secondary)
                                        .lineLimit(1)
                                }
                            }
                            .tint(.primary)
                        }
                        .onDelete(perform: store.remove)
                        .onMove(perform: store.move)
                    }
                }
            }
            .navigationTitle("Bookmarks")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .topBarLeading) {
                    if !store.bookmarks.isEmpty { EditButton() }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Done") { dismiss() }
                }
            }
        }
    }
}
