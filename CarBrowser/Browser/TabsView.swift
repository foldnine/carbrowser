import SwiftUI

struct TabsView: View {
    @EnvironmentObject private var tabManager: TabManager
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        NavigationStack {
            List {
                ForEach(tabManager.tabs) { tab in
                    TabRow(tab: tab, isSelected: tab.id == tabManager.selectedTab?.id) {
                        tabManager.select(tab)
                        dismiss()
                    } close: {
                        tabManager.close(tab)
                    }
                }
                .onDelete(perform: tabManager.close(atOffsets:))
            }
            .navigationTitle("\(tabManager.tabs.count) Tabs")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .topBarLeading) {
                    Button {
                        tabManager.newTab()
                        dismiss()
                    } label: {
                        Label("New Tab", systemImage: "plus")
                    }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Done") { dismiss() }
                }
            }
        }
    }
}

private struct TabRow: View {
    @ObservedObject var tab: BrowserTab
    let isSelected: Bool
    let select: () -> Void
    let close: () -> Void

    var body: some View {
        HStack {
            Button(action: select) {
                VStack(alignment: .leading, spacing: 2) {
                    Text(tab.displayTitle).lineLimit(1)
                    if let host = tab.url?.host {
                        Text(host).font(.caption).foregroundStyle(.secondary).lineLimit(1)
                    }
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                .contentShape(Rectangle())
            }
            .tint(.primary)

            if isSelected {
                Image(systemName: "checkmark").foregroundStyle(.tint)
            }
            Button(action: close) {
                Image(systemName: "xmark.circle.fill").foregroundStyle(.secondary)
            }
            .buttonStyle(.borderless)
            .accessibilityLabel("Close tab")
        }
    }
}
