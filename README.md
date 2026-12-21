# FoldNine CarBrowser — POC 0.1

A private browser experiment for **iOS** (SwiftUI + WKWebView) and **Android** (Kotlin + Jetpack Compose + WebView). POC 0.1 validates the browser itself, YouTube website compatibility, audio behaviour and a Windows-friendly build pipeline on GitHub Actions.

Neither app puts anything on the CarPlay or Android Auto display, and neither claims it can. See [docs/CARPLAY.md](docs/CARPLAY.md) and [docs/ANDROID.md](docs/ANDROID.md#android-auto-what-official-apis-can-and-cannot-do).

| | iOS | Android |
|---|---|---|
| Code | [`CarBrowser/`](CarBrowser/) + [`project.yml`](project.yml) | [`android/`](android/) |
| CI | [`ios-build.yml`](.github/workflows/ios-build.yml) (macOS) | [`android-build.yml`](.github/workflows/android-build.yml) (Ubuntu) |
| Install guide | [docs/INSTALL_IPHONE.md](docs/INSTALL_IPHONE.md) | [docs/ANDROID.md](docs/ANDROID.md#installing-on-your-android-phone) |
| Install effort | Signing with your Apple ID; free signing expires every 7 days | One command from Windows (`android/scripts/Install-CarBrowser.ps1`), or tap the APK on the phone |

Each workflow only runs when its own platform's files change.

The rest of this README describes the iOS app. The Android app has the same features; see [docs/ANDROID.md](docs/ANDROID.md).

## Features

| Area | What's included |
|---|---|
| Browser | WKWebView, address bar with search fallback (DuckDuckGo or Google), back/forward (buttons and swipe), reload/stop, loading progress, HTTPS / "Not secure" indicator, share |
| Tabs | Multiple tabs, tab switcher, pages opening new windows (`target=_blank`, `window.open`) open in a new tab, `window.close()` closes it. Tabs are not restored after relaunch. |
| Bookmarks | Stored on the device only (JSON in Application Support): add or remove with the star, open, reorder, delete |
| Errors | Offline, timeout, unknown host and certificate errors shown with Try Again. A crashed web content process reloads automatically. |
| YouTube | Inline playback, Safari-compatible user agent, persistent cookies so sign-in survives relaunch, no autoplay |
| Media experiments | A separate `Media/` module: AVAudioSession category control, interruption and route-change logging, CarPlay audio route detection, page media event probe. Open it from **⋯ → Media Diagnostics**. |
| Safety | A banner reminds you not to watch video while driving whenever audio is routed to the car |
| Privacy | No backend, analytics, tracking, ads or third-party SDKs. Nothing leaves the device except your own web browsing. |

## Project layout

```text
project.yml                 XcodeGen spec (the .xcodeproj is generated, not committed)
CarBrowser/
  Info.plist                Only keys that can't be build settings (ATS, background audio)
  App/                      App entry point, root view
  Browser/                  Tabs, WKWebView wrapper, address bar, URL parsing, toolbar
  Bookmarks/                Local bookmark store and list
  Media/                    Experimental audio session, event log, page media probe
android/                    Android app (Gradle project; open this folder in Android Studio)
  scripts/Install-CarBrowser.ps1   Download the latest CI APK and install it over USB/Wi-Fi
docs/
  INSTALL_IPHONE.md         Installing on a physical iPhone with a free Apple ID
  CARPLAY.md                What official CarPlay APIs can and cannot do (iOS 26.2)
  LIMITATIONS.md            Known iOS limitations and the media test protocol
  ANDROID.md                Android build, install, Android Auto assessment, limitations
.github/workflows/ios-build.yml, android-build.yml
```

CarPlay-specific code would go in a new `CarPlay/` module that reads from `TabManager` and `MediaSessionController`. The browser and media modules have no dependency on CarPlay, so it can be added without restructuring. It will only be added if Apple grants an entitlement.

## Build (GitHub Actions — the normal path from Windows)

Every push to `main` or `feature/**`, every pull request and every manual run (**Actions → iOS POC Build → Run workflow**) does the following:

1. Selects Xcode 26.x on a `macos-26` runner and writes the macOS, Xcode, SDK and Swift versions to the run summary.
2. Installs XcodeGen and generates `CarBrowser.xcodeproj`.
3. Builds for the iOS Simulator (Debug).
4. Builds an **unsigned** device app (Release, `iphoneos`) and packages `CarBrowser-unsigned.ipa`.
5. Uploads two artifacts, kept 14 days:
   - `CarBrowser-builds`: the simulator `.app.zip` and the unsigned `.ipa`.
   - `build-logs`: the toolchain report and the full simulator and device build logs. These are uploaded even when the build fails.

No signing certificates, provisioning profiles, Apple ID credentials or repository secrets are used.

## Build locally (Mac only)

```bash
brew install xcodegen
xcodegen generate
xcodebuild -project CarBrowser.xcodeproj -scheme CarBrowser \
  -destination 'generic/platform=iOS Simulator' CODE_SIGNING_ALLOWED=NO build
```

You need Xcode 26.x. Deploying to an iPhone on iOS 26.2 needs Xcode 26.2 or later.

## Install on your iPhone

See [docs/INSTALL_IPHONE.md](docs/INSTALL_IPHONE.md). The short version: a free Apple ID can sign the app for your own iPhone, but the signature expires after 7 days. Signing needs either a Mac with Xcode, or a third-party signing tool on Windows that uses the unsigned `.ipa` from CI.

## Important platform constraints

- An app appears on the CarPlay display only with an **Apple-granted CarPlay entitlement** for a specific category. A free Apple ID cannot get one, and this project contains none.
- WKWebView cannot be shown on the CarPlay display. CarPlay apps are built from Apple's templates, not arbitrary views.
- Plugging the phone in over USB CarPlay routes this app's **audio** to the car like any app's. That is all it does.
- Video in CarPlay exists only for vehicles whose manufacturer supports Apple's "video in car" feature, and only while parked. A 2019 Škoda Octavia factory head unit is not one of them. Details in [docs/CARPLAY.md](docs/CARPLAY.md).
- YouTube playback is YouTube's own website and player. This project does not extract streams, block ads, or work around account or Premium restrictions.
- No private iOS APIs are used.

## Privacy

No analytics, advertising SDKs, accounts, backend or telemetry. Bookmarks and the media diagnostics log stay on the device. The log is in memory only and is cleared when the app quits.
