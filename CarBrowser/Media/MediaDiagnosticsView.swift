import SwiftUI

/// On-device view of the Phase 3 media experiments: audio session state,
/// route (including CarPlay audio), interruptions and page media events.
struct MediaDiagnosticsView: View {
    @EnvironmentObject private var media: MediaSessionController
    @ObservedObject var log: MediaEventLog
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        NavigationStack {
            List {
                Section {
                    Toggle("Use Playback audio category", isOn: $media.usePlaybackCategory)
                } footer: {
                    Text("On: audio plays with the silent switch on and may continue in the background. Off: Ambient, which follows the silent switch. WebKit can override this while media plays, so check the current category below.")
                }

                Section("Current state") {
                    LabeledContent("Category / mode", value: media.categoryDescription)
                    LabeledContent("Output", value: media.outputsDescription)
                    LabeledContent("CarPlay audio route", value: media.isCarAudioRoute ? "Yes" : "No")
                    LabeledContent("Other audio playing", value: media.isOtherAudioPlaying ? "Yes" : "No")
                    Button("Refresh") { media.refresh() }
                }

                Section {
                    if log.entries.isEmpty {
                        Text("No events yet. Play a video, lock the phone, plug in CarPlay or take a call, then come back here.")
                            .foregroundStyle(.secondary)
                    }
                    ForEach(log.entries) { entry in
                        VStack(alignment: .leading, spacing: 2) {
                            HStack {
                                Text(entry.source.rawValue).font(.caption.bold())
                                Spacer()
                                Text(entry.date, format: .dateTime.hour().minute().second())
                                    .font(.caption.monospacedDigit())
                                    .foregroundStyle(.secondary)
                            }
                            Text(entry.message).font(.footnote)
                        }
                    }
                } header: {
                    HStack {
                        Text("Event log")
                        Spacer()
                        if !log.entries.isEmpty {
                            Button("Clear", role: .destructive) { log.clear() }
                                .font(.caption)
                        }
                    }
                }

                Section("Known limits") {
                    Text("Background audio is allowed by this app but not guaranteed. YouTube's website normally pauses video when the app goes to the background or the screen locks; background play on YouTube is a YouTube Premium feature of YouTube's own apps.")
                    Text("CarPlay: audio is routed to the car like any app's audio. Nothing from this app appears on the car's screen, and video is never shown there.")
                }
                .font(.footnote)
                .foregroundStyle(.secondary)
            }
            .navigationTitle("Media Diagnostics")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button("Done") { dismiss() }
                }
            }
            .onAppear { media.refresh() }
        }
    }
}
