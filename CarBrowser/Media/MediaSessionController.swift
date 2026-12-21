import AVFoundation
import SwiftUI

/// Experimental AVAudioSession handling for web media.
///
/// Platform notes (why this is an experiment, not a guarantee):
/// - WKWebView plays media in a separate WebKit process. WebKit manages the
///   app's audio session itself while media plays and can override the
///   category set here. The diagnostics screen shows what is actually active.
/// - `.playback` + UIBackgroundModes "audio" is what *permits* audio to keep
///   going in the background or with the silent switch on. Whether it does
///   depends on WebKit and on the site: YouTube's website normally pauses
///   video when the page becomes hidden.
/// - This controller never activates the session itself. Activating at
///   launch would interrupt other audio (music, the car's own media) before
///   the user has played anything. WebKit activates it when media starts.
/// - When CarPlay is connected, the app's audio is routed to the car like
///   any app's audio (port type `.carAudio`). That is audio routing only:
///   it does not put anything on the CarPlay display.
@MainActor
final class MediaSessionController: ObservableObject {
    let log = MediaEventLog()

    @Published private(set) var categoryDescription = ""
    @Published private(set) var outputsDescription = ""
    @Published private(set) var isCarAudioRoute = false
    @Published private(set) var isOtherAudioPlaying = false

    /// When on, the app uses the `.playback` category (audio continues with
    /// the silent switch on and may continue in the background). When off,
    /// `.ambient` (respects the silent switch, mixes with other audio).
    @Published var usePlaybackCategory: Bool {
        didSet {
            UserDefaults.standard.set(usePlaybackCategory, forKey: Self.playbackCategoryKey)
            applyCategory()
        }
    }

    private static let playbackCategoryKey = "media.usePlaybackCategory"
    private var observers: [NSObjectProtocol] = []

    init() {
        usePlaybackCategory = UserDefaults.standard.object(forKey: Self.playbackCategoryKey) as? Bool ?? true
        observeSessionNotifications()
        applyCategory()
        refresh()
    }

    deinit {
        for observer in observers {
            NotificationCenter.default.removeObserver(observer)
        }
    }

    // MARK: - Category

    func applyCategory() {
        let session = AVAudioSession.sharedInstance()
        do {
            if usePlaybackCategory {
                try session.setCategory(.playback, mode: .moviePlayback, options: [])
            } else {
                try session.setCategory(.ambient, mode: .default, options: [])
            }
            log.record(.session, "Requested category \(Self.short(session.category.rawValue)) / \(Self.short(session.mode.rawValue))")
        } catch {
            log.record(.session, "setCategory failed: \(error.localizedDescription)")
        }
        refresh()
    }

    func refresh() {
        let session = AVAudioSession.sharedInstance()
        categoryDescription = "\(Self.short(session.category.rawValue)) / \(Self.short(session.mode.rawValue))"
        let outputs = session.currentRoute.outputs
        outputsDescription = outputs.isEmpty
            ? "None"
            : outputs.map { "\($0.portName) (\(Self.short($0.portType.rawValue)))" }.joined(separator: ", ")
        isCarAudioRoute = outputs.contains { $0.portType == .carAudio }
        isOtherAudioPlaying = session.isOtherAudioPlaying
    }

    // MARK: - App lifecycle

    func scenePhaseChanged(to phase: ScenePhase) {
        refresh()
        let name: String
        switch phase {
        case .active: name = "active"
        case .inactive: name = "inactive"
        case .background: name = "background"
        @unknown default: name = "unknown"
        }
        log.record(.lifecycle, "Scene \(name) · category \(categoryDescription) · output \(outputsDescription)")
    }

    // MARK: - Notifications

    private func observeSessionNotifications() {
        let center = NotificationCenter.default
        let session = AVAudioSession.sharedInstance()

        observers.append(center.addObserver(forName: AVAudioSession.interruptionNotification,
                                            object: session, queue: .main) { [weak self] note in
            MainActor.assumeIsolated { self?.handleInterruption(note) }
        })
        observers.append(center.addObserver(forName: AVAudioSession.routeChangeNotification,
                                            object: session, queue: .main) { [weak self] note in
            MainActor.assumeIsolated { self?.handleRouteChange(note) }
        })
        observers.append(center.addObserver(forName: AVAudioSession.mediaServicesWereResetNotification,
                                            object: session, queue: .main) { [weak self] _ in
            MainActor.assumeIsolated {
                // Apple's guidance: after a media-services reset, reconfigure the session.
                self?.log.record(.session, "Media services were reset — reapplying category")
                self?.applyCategory()
            }
        })
        observers.append(center.addObserver(forName: AVAudioSession.silenceSecondaryAudioHintNotification,
                                            object: session, queue: .main) { [weak self] note in
            MainActor.assumeIsolated {
                let raw = note.userInfo?[AVAudioSessionSilenceSecondaryAudioHintTypeKey] as? UInt ?? 0
                let began = AVAudioSession.SilenceSecondaryAudioHintType(rawValue: raw) == .begin
                self?.log.record(.session, began ? "Another app asks secondary audio to be silenced"
                                                 : "Secondary audio silence hint ended")
                self?.refresh()
            }
        })
    }

    private func handleInterruption(_ note: Notification) {
        guard let raw = note.userInfo?[AVAudioSessionInterruptionTypeKey] as? UInt,
              let type = AVAudioSession.InterruptionType(rawValue: raw) else { return }

        switch type {
        case .began:
            var message = "Began"
            if let reasonRaw = note.userInfo?[AVAudioSessionInterruptionReasonKey] as? UInt,
               let reason = AVAudioSession.InterruptionReason(rawValue: reasonRaw) {
                switch reason {
                case .default: message += " (another app or a call took audio)"
                case .builtInMicMuted: message += " (built-in mic muted)"
                case .routeDisconnected: message += " (route disconnected)"
                default: message += " (reason \(reasonRaw))"
                }
            }
            log.record(.interruption, message)
        case .ended:
            let optionsRaw = note.userInfo?[AVAudioSessionInterruptionOptionKey] as? UInt ?? 0
            let shouldResume = AVAudioSession.InterruptionOptions(rawValue: optionsRaw).contains(.shouldResume)
            // We deliberately do not resume the page's media from native code:
            // the site and WebKit own playback state.
            log.record(.interruption, "Ended · system suggests resume: \(shouldResume ? "yes" : "no")")
        @unknown default:
            log.record(.interruption, "Unknown interruption type \(raw)")
        }
        refresh()
    }

    private func handleRouteChange(_ note: Notification) {
        let reasonRaw = note.userInfo?[AVAudioSessionRouteChangeReasonKey] as? UInt ?? 0
        let reason: String
        switch AVAudioSession.RouteChangeReason(rawValue: reasonRaw) ?? .unknown {
        case .newDeviceAvailable: reason = "new device available"
        case .oldDeviceUnavailable: reason = "device removed"
        case .categoryChange: reason = "category changed"
        case .override: reason = "override"
        case .wakeFromSleep: reason = "wake from sleep"
        case .noSuitableRouteForCategory: reason = "no suitable route"
        case .routeConfigurationChange: reason = "configuration change"
        case .unknown: reason = "unknown"
        @unknown default: reason = "reason \(reasonRaw)"
        }

        var previous = ""
        if let old = note.userInfo?[AVAudioSessionRouteChangePreviousRouteKey] as? AVAudioSessionRouteDescription {
            previous = " · was " + old.outputs.map { Self.short($0.portType.rawValue) }.joined(separator: ", ")
        }
        refresh()
        log.record(.route, "\(reason) · now \(outputsDescription)\(previous)")
    }

    // MARK: - Helpers

    /// "AVAudioSessionCategoryPlayback" -> "Playback", "AVAudioSessionModeMoviePlayback" -> "MoviePlayback".
    private static func short(_ raw: String) -> String {
        for prefix in ["AVAudioSessionCategory", "AVAudioSessionMode", "AVAudioSessionPort"] where raw.hasPrefix(prefix) {
            return String(raw.dropFirst(prefix.count))
        }
        return raw
    }
}
