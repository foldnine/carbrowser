import SwiftUI

struct AddressBar: View {
    @ObservedObject var tab: BrowserTab
    @EnvironmentObject private var bookmarks: BookmarkStore
    let searchEngine: SearchEngine

    @State private var text = ""
    @FocusState private var isFocused: Bool

    var body: some View {
        HStack(spacing: 8) {
            HStack(spacing: 6) {
                securityIcon
                TextField("Search or enter website", text: $text)
                    .focused($isFocused)
                    .keyboardType(.webSearch)
                    .textInputAutocapitalization(.never)
                    .autocorrectionDisabled()
                    .submitLabel(.go)
                    .onSubmit(submit)

                if isFocused, !text.isEmpty {
                    Button { text = "" } label: {
                        Image(systemName: "xmark.circle.fill").foregroundStyle(.secondary)
                    }
                    .accessibilityLabel("Clear")
                } else if !isFocused, let url = tab.url {
                    Button {
                        bookmarks.toggle(url: url, title: tab.title)
                    } label: {
                        Image(systemName: bookmarks.isBookmarked(url) ? "star.fill" : "star")
                    }
                    .accessibilityLabel(bookmarks.isBookmarked(url) ? "Remove bookmark" : "Add bookmark")
                }
            }
            .padding(.horizontal, 10)
            .padding(.vertical, 8)
            .background(Color(.secondarySystemBackground), in: RoundedRectangle(cornerRadius: 10))

            if isFocused {
                Button("Cancel") { isFocused = false }
            }
        }
        .padding(.horizontal, 12)
        .padding(.vertical, 6)
        .onAppear { text = displayText }
        .onChange(of: tab.url) { _, _ in
            if !isFocused { text = displayText }
        }
        .onChange(of: isFocused) { _, focused in
            // Full URL while editing, host only otherwise.
            text = focused ? (tab.url?.absoluteString ?? "") : displayText
        }
    }

    private var displayText: String {
        tab.url?.host ?? tab.url?.absoluteString ?? ""
    }

    @ViewBuilder
    private var securityIcon: some View {
        if let url = tab.url, !isFocused {
            if url.scheme == "https" && tab.hasOnlySecureContent {
                Image(systemName: "lock.fill")
                    .foregroundStyle(.secondary)
                    .accessibilityLabel("Secure connection")
            } else {
                Label("Not secure", systemImage: "exclamationmark.triangle.fill")
                    .labelStyle(.iconOnly)
                    .foregroundStyle(.orange)
            }
        } else {
            Image(systemName: "magnifyingglass").foregroundStyle(.secondary)
        }
    }

    private func submit() {
        guard let url = URLInputParser.destination(for: text, searchEngine: searchEngine) else { return }
        isFocused = false
        tab.load(url)
    }
}
