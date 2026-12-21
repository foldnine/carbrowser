import Foundation
import WebKit

/// Builds the WKWebViewConfiguration used for every new top-level tab.
///
/// Pop-up windows (target=_blank / window.open) do NOT use this factory:
/// WebKit hands us a configuration derived from the opener, which already
/// contains the media probe. Installing it again would raise an exception
/// (duplicate script message handler name).
enum WebViewConfigurationFactory {
    @MainActor
    static func make(mediaLog: MediaEventLog) -> WKWebViewConfiguration {
        let configuration = WKWebViewConfiguration()

        // Play video inside the page instead of forcing the full-screen player.
        // YouTube's mobile site relies on this.
        configuration.allowsInlineMediaPlayback = true
        configuration.allowsPictureInPictureMediaPlayback = true
        configuration.allowsAirPlayForMediaPlayback = true

        // Never autoplay: media starts only from a user gesture on the site's
        // own controls. This is also the iOS default; set explicitly so it is
        // a visible decision.
        configuration.mediaTypesRequiringUserActionForPlayback = .all

        // Persistent cookies/storage so YouTube sign-in and preferences survive
        // relaunches. Data stays on the device.
        configuration.websiteDataStore = .default()

        // Compatibility: the default WKWebView user agent lacks the
        // "Version/x Safari/604.1" tokens, and some sites (YouTube included)
        // serve a degraded or "unsupported browser" page without them.
        // We append them; the UA still truthfully reports WebKit on iOS.
        configuration.applicationNameForUserAgent = safariCompatibleApplicationName()

        MediaProbe.install(into: configuration.userContentController, log: mediaLog)
        return configuration
    }

    private static func safariCompatibleApplicationName() -> String {
        let major = ProcessInfo.processInfo.operatingSystemVersion.majorVersion
        return "Version/\(major).0 Mobile/15E148 Safari/604.1"
    }
}
