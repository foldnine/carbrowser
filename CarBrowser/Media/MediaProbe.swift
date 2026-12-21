import Foundation
import WebKit

/// Observes HTML media events inside pages and records them in MediaEventLog,
/// so you can see on the device *when* and *why* a site's video pauses
/// (for example YouTube pausing on `visibilitychange` when the app goes to
/// the background).
///
/// It only listens; it never starts, resumes or alters playback, and it
/// does not read page content beyond these event fields.
///
/// The script runs in an isolated content world (`.defaultClient`), so page
/// JavaScript cannot see or call it.
@MainActor
final class MediaProbe: NSObject, WKScriptMessageHandler {
    static let handlerName = "carBrowserMediaProbe"

    /// Weak: WKUserContentController retains its handlers strongly.
    private weak var log: MediaEventLog?

    private init(log: MediaEventLog) {
        self.log = log
    }

    static func install(into controller: WKUserContentController, log: MediaEventLog) {
        let world = WKContentWorld.defaultClient
        controller.add(MediaProbe(log: log), contentWorld: world, name: handlerName)
        controller.addUserScript(WKUserScript(source: script,
                                              injectionTime: .atDocumentStart,
                                              forMainFrameOnly: false,
                                              in: world))
    }

    func userContentController(_ userContentController: WKUserContentController,
                               didReceive message: WKScriptMessage) {
        guard let body = message.body as? [String: Any],
              let type = body["type"] as? String else { return }

        var parts = [type]
        if let tag = body["tag"] as? String { parts.append("<\(tag)>") }
        if let time = body["time"] as? Double { parts.append("t=\(Int(time))s") }
        if let muted = body["muted"] as? Bool, muted { parts.append("muted") }
        if let visibility = body["visibility"] as? String { parts.append("page \(visibility)") }
        if let frame = body["frame"] as? String, frame != "main" { parts.append("(iframe)") }
        let host = message.frameInfo.securityOrigin.host
        if !host.isEmpty { parts.append("· \(host)") }
        log?.record(.page, parts.joined(separator: " "))
    }

    // Media events do not bubble, so listen in the capture phase on document.
    private static let script = """
    (function () {
      if (window.__carBrowserMediaProbe) { return; }
      window.__carBrowserMediaProbe = true;
      var handler = window.webkit && window.webkit.messageHandlers &&
                    window.webkit.messageHandlers.\(handlerName);
      if (!handler) { return; }
      function post(type, el) {
        try {
          var isMedia = el && typeof el.currentTime === 'number';
          handler.postMessage({
            type: type,
            tag: isMedia ? el.tagName.toLowerCase() : null,
            time: isMedia ? el.currentTime : null,
            muted: isMedia ? !!el.muted : null,
            visibility: document.visibilityState,
            frame: window === window.top ? 'main' : 'sub'
          });
        } catch (e) {}
      }
      ['play', 'pause', 'ended', 'waiting', 'stalled', 'error'].forEach(function (t) {
        document.addEventListener(t, function (e) { post(t, e.target); }, true);
      });
      document.addEventListener('visibilitychange', function () { post('visibilitychange', null); });
    })();
    """
}
