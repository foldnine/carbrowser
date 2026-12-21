import Combine
import UIKit
import WebKit

struct BrowserError: Identifiable, Equatable {
    let id = UUID()
    let title: String
    let message: String
    let systemImage: String
    let failingURL: URL?
}

/// One browser tab: owns a WKWebView and republishes its state for SwiftUI.
@MainActor
final class BrowserTab: NSObject, ObservableObject, Identifiable {
    let id = UUID()
    let webView: WKWebView

    @Published private(set) var title = ""
    @Published private(set) var url: URL?
    @Published private(set) var progress: Double = 0
    @Published private(set) var isLoading = false
    @Published private(set) var canGoBack = false
    @Published private(set) var canGoForward = false
    @Published private(set) var hasOnlySecureContent = false
    @Published private(set) var error: BrowserError?

    /// Set by TabManager. Called when the page opens a new window
    /// (target=_blank link or window.open). Must return a web view created
    /// with the given configuration, or nil to cancel.
    var openNewWindow: (@MainActor (WKWebViewConfiguration) -> WKWebView?)?
    /// Set by TabManager. Called when the page calls window.close().
    var closeRequested: (@MainActor () -> Void)?

    init(configuration: WKWebViewConfiguration) {
        webView = WKWebView(frame: .zero, configuration: configuration)
        super.init()
        webView.navigationDelegate = self
        webView.uiDelegate = self
        webView.allowsBackForwardNavigationGestures = true
        #if DEBUG
        if #available(iOS 16.4, *) {
            // Allows Safari Web Inspector from a Mac on debug builds only.
            webView.isInspectable = true
        }
        #endif
        bindWebViewState()
    }

    var displayTitle: String {
        if !title.isEmpty { return title }
        return url?.host ?? "New Tab"
    }

    // MARK: - Commands

    func load(_ url: URL) {
        error = nil
        webView.load(URLRequest(url: url))
    }

    func goBack() { webView.goBack() }
    func goForward() { webView.goForward() }

    func reloadOrStop() {
        if isLoading {
            webView.stopLoading()
        } else if error != nil || webView.url == nil {
            // After a failed first load there is nothing for reload() to repeat.
            retry()
        } else {
            webView.reload()
        }
    }

    func retry() {
        let target = error?.failingURL ?? webView.url
        error = nil
        if let target { load(target) } else { webView.reload() }
    }

    func dismissError() { error = nil }

    /// Stop any audio/video before the tab is discarded.
    func prepareForClose() {
        webView.stopLoading()
        webView.pauseAllMediaPlayback(completionHandler: nil)
    }

    // MARK: - KVO bindings

    private func bindWebViewState() {
        webView.publisher(for: \.title).map { $0 ?? "" }.assign(to: &$title)
        webView.publisher(for: \.url).assign(to: &$url)
        webView.publisher(for: \.estimatedProgress).assign(to: &$progress)
        webView.publisher(for: \.isLoading).assign(to: &$isLoading)
        webView.publisher(for: \.canGoBack).assign(to: &$canGoBack)
        webView.publisher(for: \.canGoForward).assign(to: &$canGoForward)
        webView.publisher(for: \.hasOnlySecureContent).assign(to: &$hasOnlySecureContent)
    }

    // MARK: - Error mapping

    fileprivate func handleNavigationError(_ error: Error) {
        let nsError = error as NSError

        // Not real failures: a navigation replaced by another one, a load
        // turned into a download/policy decision, or media handled by the
        // built-in player.
        if nsError.domain == NSURLErrorDomain, nsError.code == NSURLErrorCancelled { return }
        if nsError.domain == "WebKitErrorDomain", [102, 204].contains(nsError.code) { return }

        let failingURL = nsError.userInfo[NSURLErrorFailingURLErrorKey] as? URL
        let title: String
        let message: String
        let image: String

        if nsError.domain == NSURLErrorDomain {
            switch nsError.code {
            case NSURLErrorNotConnectedToInternet, NSURLErrorNetworkConnectionLost,
                 NSURLErrorDataNotAllowed, NSURLErrorInternationalRoamingOff:
                title = "You're Offline"
                message = "Check the iPhone's mobile data or Wi-Fi connection."
                image = "wifi.slash"
            case NSURLErrorTimedOut:
                title = "The Page Took Too Long"
                message = "The server didn't respond in time."
                image = "clock.badge.exclamationmark"
            case NSURLErrorCannotFindHost, NSURLErrorDNSLookupFailed, NSURLErrorCannotConnectToHost:
                title = "Can't Find the Server"
                message = "The address may be mistyped, or the site may be down."
                image = "questionmark.circle"
            case NSURLErrorSecureConnectionFailed, NSURLErrorServerCertificateUntrusted,
                 NSURLErrorServerCertificateHasBadDate, NSURLErrorServerCertificateNotYetValid,
                 NSURLErrorServerCertificateHasUnknownRoot, NSURLErrorClientCertificateRejected:
                title = "Connection Not Secure"
                message = "The site's security certificate couldn't be verified, so the page wasn't loaded."
                image = "lock.trianglebadge.exclamationmark"
            default:
                title = "Can't Open the Page"
                message = nsError.localizedDescription
                image = "exclamationmark.triangle"
            }
        } else {
            title = "Can't Open the Page"
            message = nsError.localizedDescription
            image = "exclamationmark.triangle"
        }

        self.error = BrowserError(title: title, message: message, systemImage: image, failingURL: failingURL)
    }
}

// MARK: - WKNavigationDelegate

extension BrowserTab: WKNavigationDelegate {
    // The async form avoids closure-annotation mismatches between SDK versions.
    func webView(_ webView: WKWebView, decidePolicyFor navigationAction: WKNavigationAction) async -> WKNavigationActionPolicy {
        guard let url = navigationAction.request.url,
              let scheme = url.scheme?.lowercased() else { return .allow }

        if ["http", "https", "about", "blob", "data"].contains(scheme) {
            return .allow
        }

        // tel:, mailto:, maps:, app-store and app-specific schemes. Hand off to
        // iOS only when the user actually tapped a link, so pages cannot launch
        // other apps on their own.
        if navigationAction.navigationType == .linkActivated {
            UIApplication.shared.open(url, options: [:], completionHandler: nil)
        }
        return .cancel
    }

    func webView(_ webView: WKWebView, didStartProvisionalNavigation navigation: WKNavigation!) {
        error = nil
    }

    func webView(_ webView: WKWebView, didFailProvisionalNavigation navigation: WKNavigation!, withError error: Error) {
        handleNavigationError(error)
    }

    func webView(_ webView: WKWebView, didFail navigation: WKNavigation!, withError error: Error) {
        handleNavigationError(error)
    }

    /// iOS may kill the web content process under memory pressure (common
    /// with long video sessions). Reload rather than show a blank page.
    func webViewWebContentProcessDidTerminate(_ webView: WKWebView) {
        webView.reload()
    }
}

// MARK: - WKUIDelegate

extension BrowserTab: WKUIDelegate {
    func webView(_ webView: WKWebView,
                 createWebViewWith configuration: WKWebViewConfiguration,
                 for navigationAction: WKNavigationAction,
                 windowFeatures: WKWindowFeatures) -> WKWebView? {
        // Pop-up blocking: on iOS, javaScriptCanOpenWindowsAutomatically is
        // false by default, so this is only reached from a user gesture.
        if let openNewWindow {
            return openNewWindow(configuration)
        }
        // Fallback: open in the same tab.
        webView.load(navigationAction.request)
        return nil
    }

    func webViewDidClose(_ webView: WKWebView) {
        closeRequested?()
    }
}
