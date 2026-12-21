<p align="center">
  <img src="docs/assets/logo.svg" width="128" height="128" alt="FoldNine CarBrowser logo">
</p>

<h1 align="center">FoldNine CarBrowser</h1>

<p align="center">
  A small, privacy-first web browser for <b>iOS</b> and <b>Android</b>, built natively on each platform,<br>
  with built-in diagnostics for how web audio behaves on the phone and in the car.
</p>

<p align="center">
  <a href="LICENSE">MIT License</a> · Proof of concept 0.1 · No tracking, no ads, no backend
</p>

---

> **Status: proof of concept.** It works, it builds in CI, and the code is meant to be read and reused. It's not a polished consumer app, and there are no App Store or Play Store releases.

## What it is

- **A clean browser**: tabs, bookmarks, search (DuckDuckGo or Google), back/forward, progress, clear error pages, an HTTPS / "Not secure" indicator and in-page video. It's built only on the platform's own web engine: WKWebView on iOS, Android WebView on Android.
- **A media lab**: a diagnostics screen that logs what actually happens to web audio. It records audio-session or audio-mode changes, interruptions (calls, Siri), output route changes (headphones, Bluetooth, the car) and page media events such as play, pause and the page becoming hidden. It's useful for understanding background-audio and car-audio behaviour without guessing.
- **Honest about cars**: it never draws anything on the CarPlay or Android Auto screen. When the phone's audio is routed to a car, it shows a reminder not to watch video while driving. The [CarPlay](docs/CARPLAY.md) and [Android Auto](docs/ANDROID.md#android-auto-what-official-apis-can-and-cannot-do) write-ups explain what the official APIs do and don't allow.

## What it deliberately doesn't do

- No private or undocumented platform APIs, and no CarPlay or Android Auto entitlements it hasn't been granted.
- No video on a car's display. No working around vehicle-motion restrictions.
- No ad blocking, stream extraction, or bypassing of site terms or subscriptions. Sites like YouTube are used through their normal website and player, under their terms.
- No analytics, telemetry, accounts or servers. Bookmarks stay on the device, and the diagnostics log lives in memory only.

## Platforms

| | iOS | Android |
|---|---|---|
| Stack | Swift, SwiftUI, WKWebView, AVFoundation | Kotlin, Jetpack Compose, Android WebView |
| Minimum OS | iOS 17 | Android 8.0 (API 26) |
| Code | [`CarBrowser/`](CarBrowser/) + [`project.yml`](project.yml) (XcodeGen) | [`android/`](android/) |
| CI | [`ios-build.yml`](.github/workflows/ios-build.yml): simulator build + unsigned device build | [`android-build.yml`](.github/workflows/android-build.yml): unit tests + debug APK |
| Install | [docs/INSTALL_IPHONE.md](docs/INSTALL_IPHONE.md). Needs signing with your own Apple ID. | [docs/ANDROID.md](docs/ANDROID.md#installing-on-your-android-phone). Install the APK directly or with one PowerShell command. |
| Limitations | [docs/LIMITATIONS.md](docs/LIMITATIONS.md) | [docs/ANDROID.md](docs/ANDROID.md#known-limitations-android) |

Both apps can be developed from Windows. Every build runs on GitHub Actions, and no Mac is needed until you sign an iOS build.

## Building

**iOS**: a Mac with Xcode 26 and XcodeGen.

```bash
brew install xcodegen
xcodegen generate
xcodebuild -project CarBrowser.xcodeproj -scheme CarBrowser \
  -destination 'generic/platform=iOS Simulator' CODE_SIGNING_ALLOWED=NO build
```

**Android**: open the `android/` folder in Android Studio and press Run. Or use Gradle 8.14.3 with JDK 17:

```bash
cd android
gradle :app:testDebugUnitTest :app:assembleDebug
```

**CI**: no signing credentials are stored in the repository. On Android, a permanent signing key can optionally be provided through repository secrets that you create yourself ([how](docs/ANDROID.md#updating-over-an-existing-install-signing-keys)).

## Project layout

```text
CarBrowser/                 iOS app
  App/                      entry point, root view
  Browser/                  tabs, WKWebView wrapper, address bar, URL parsing
  Bookmarks/                local bookmark store
  Media/                    audio session, event log, page media probe
  Assets.xcassets/          app icon
android/                    Android app (Gradle project)
  app/src/main/java/dev/foldnine/carbrowser/
    browser/ bookmarks/ media/ ui/
  scripts/Install-CarBrowser.ps1
docs/                       install guides, CarPlay / Android Auto assessments, limitations
  assets/logo.svg           logo master
```

Car-screen support would be added as its own module (a CarPlay scene or a Car App Library service) that reads from the existing tab and media modules. That only makes sense once an official entitlement or category applies. See the assessments for details.

## Contributing

Issues and pull requests are welcome, especially results from the media test protocols in [docs/LIMITATIONS.md](docs/LIMITATIONS.md#media-test-protocol-run-on-the-iphone) and [docs/ANDROID.md](docs/ANDROID.md#media-test-protocol-on-the-phone) on different phones and cars. Please keep to the principles above: official APIs only, no tracking, and nothing that encourages watching video while driving.

## Legal

Released under the [MIT License](LICENSE).

FoldNine CarBrowser is an independent project. It is not affiliated with, endorsed by, or sponsored by Apple, Google or YouTube. Apple, CarPlay and iPhone are trademarks of Apple Inc. Android, Android Auto and YouTube are trademarks of Google LLC. These names are used only to describe compatibility.

**Drive safely.** Don't use a phone or watch video while driving. Follow local laws.
