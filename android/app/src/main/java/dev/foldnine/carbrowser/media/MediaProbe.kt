package dev.foldnine.carbrowser.media

import android.webkit.JavascriptInterface

/**
 * Observes HTML media events in pages (play, pause, visibilitychange...) and
 * records them in [MediaEventLog], to show on the device when and why a
 * site's video pauses. It only listens: it never starts, resumes or alters
 * playback. Same idea as the iOS MediaProbe.
 */
class MediaProbe(private val log: MediaEventLog) {

    @JavascriptInterface
    fun post(type: String?, detail: String?) {
        val event = type?.take(40) ?: return
        log.record(MediaEventLog.Source.PAGE, listOfNotNull(event, detail?.take(160)).joinToString(" · "))
    }

    companion object {
        const val INTERFACE_NAME = "CarBrowserMediaProbe"

        // Media events do not bubble, so listen in the capture phase.
        val SCRIPT = """
            (function () {
              if (window.__carBrowserMediaProbe || !window.$INTERFACE_NAME) { return; }
              window.__carBrowserMediaProbe = true;
              function post(type, el) {
                try {
                  var detail = 'page ' + document.visibilityState;
                  if (el && typeof el.currentTime === 'number') {
                    detail = '<' + el.tagName.toLowerCase() + '> t=' + Math.round(el.currentTime) + 's' +
                             (el.muted ? ' muted' : '') + ' · ' + detail;
                  }
                  window.$INTERFACE_NAME.post(type, detail);
                } catch (e) {}
              }
              ['play', 'pause', 'ended', 'waiting', 'stalled', 'error'].forEach(function (t) {
                document.addEventListener(t, function (e) { post(t, e.target); }, true);
              });
              document.addEventListener('visibilitychange', function () { post('visibilitychange', null); });
            })();
        """.trimIndent()
    }
}
