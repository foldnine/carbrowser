# CarBrowser for Android — POC 0.1

This is a native Android version of the same proof of concept: Kotlin, Jetpack Compose and Android's built-in WebView. It's a separate app from the iOS one with the same features. The code is in [`android/`](../android/).

| Area | What's included |
|---|---|
| Browser | WebView, address bar with search fallback (DuckDuckGo or Google), back/forward (buttons and the system Back gesture), reload/stop, progress bar, HTTPS / "Not secure" indicator, share |
| Tabs | Multiple tabs. Links that open a new window (`target=_blank`, `window.open`) open as tabs, and pages can close their own tab. Pop-ups are only allowed after a tap. |
| Video | Inline playback, YouTube's full-screen button (system bars hidden), no autoplay |
| Bookmarks | On the device only (JSON in the app's private storage): add or remove with the heart, open, delete |
| Errors | Offline, unknown host, timeout and certificate errors shown with Try again. Certificate errors never let the page load. A crashed web renderer reloads the tab. |
| Media experiments | **⋯ → Media diagnostics**: media audio route, Android Auto connection, active players, call/ringing audio mode, "becoming noisy" events, page media events, and a switch to keep pages running in the background |
| Safety | While Android Auto is connected, a banner reminds you not to watch video while driving |

**Dependencies:** all are Google AndroidX or JetBrains Kotlin libraries, listed in [`android/gradle/libs.versions.toml`](../android/gradle/libs.versions.toml): core-ktx, activity-compose, Compose (ui, foundation, material3, icons-core) and car-app. car-app is used *only* to detect an Android Auto connection. Unit tests use JUnit. There are no analytics, ads or tracking.

## Build

**GitHub Actions** ([`.github/workflows/android-build.yml`](../.github/workflows/android-build.yml)) runs on every push that changes `android/**`, on pull requests, and when started manually. It:

1. Sets up JDK 17 and Gradle 8.14.3 on `ubuntu-latest` and writes the versions to the run summary.
2. Runs the unit tests (`UrlInputParserTest`) and builds the debug APK.
3. Uploads two artifacts, kept 14 days:
   - `CarBrowser-android`: `CarBrowser-android-debug.apk`.
   - `android-build-logs`: the build log and test reports. These are uploaded even when the build fails.

**Locally (optional):** install Android Studio, then **Open** the `android/` folder. Android Studio downloads the matching Gradle and SDK itself. Run it on the phone with the ▶ button.

> The Gradle wrapper JAR and `gradlew` scripts are not committed, because they're binary or generated files. Android Studio doesn't need them. For command-line builds, run `gradle wrapper` once with Gradle 8.14.3 installed, or use CI.

## Installing on your Android phone

No developer account and no 7-day expiry. Pick one of these:

### Option 1 — Directly on the phone (no PC)

1. On the phone, sign in to github.com in the browser. Open the repository's **Actions** tab, then the latest green **Android POC Build** run, and download **CarBrowser-android**.
2. Open the downloaded zip in the Files app and extract `CarBrowser-android-debug.apk`.
3. Tap the APK. When asked, allow *Install unknown apps* for the Files app (or the browser), then tap **Install**.
4. Google Play Protect may warn about an app from an unknown developer. Choose **More details → Install anyway**. It warns because the app isn't from the Play Store, not because something was detected.

### Option 2 — One command from Windows (recommended for repeated installs)

One-time setup:

1. On the phone, enable Developer options: **Settings → About phone →** tap **Build number** 7 times. Then go to **Settings → System → Developer options** and turn on **USB debugging**. The menu location varies by manufacturer.
2. On the PC, install **Android SDK Platform-Tools** (provides `adb`) from developer.android.com/tools/releases/platform-tools and add its folder to `PATH`.
3. Optional, for fully automatic downloads: install the GitHub CLI (`winget install GitHub.cli`) and run `gh auth login`.
4. Connect the phone by USB and accept **Allow USB debugging?** on it.

Then for every new build:

```powershell
# Downloads the APK from the latest green build on feature/poc-0.1, installs it and launches it
.\android\scripts\Install-CarBrowser.ps1

# Or, with an APK you downloaded yourself:
.\android\scripts\Install-CarBrowser.ps1 -Apk "$env:USERPROFILE\Downloads\CarBrowser-android-debug.apk"
```

**Wireless:** on Android 11 and later, you can skip the cable. In Developer options, enable **Wireless debugging** and choose **Pair device with pairing code**. Then run `adb pair <ip>:<port>`, followed by `adb connect <ip>:<port>`. The script works the same afterwards.

### Updating over an existing install (signing keys)

Android only installs an update if it's signed with the **same key** as the installed app. Otherwise it fails with `INSTALL_FAILED_UPDATE_INCOMPATIBLE`, and the only fix is to uninstall, which deletes bookmarks and cookies.

- **By default**, CI caches one debug key and reuses it, so updates install over each other. The cache expires after 7 days without a build. After that, a new key is generated and you need to uninstall once.
- **Permanent fix (optional, about 5 minutes):** create your own key and add it as repository secrets. CI then always signs with it. Only you create or see these secrets; the workflow only reads them.
  1. Create the key, using the `keytool` bundled with Android Studio. Keep the file and passwords somewhere safe; **never commit them**, since `*.jks` is git-ignored.
     ```powershell
     & "C:\Program Files\Android\Android Studio\jbr\bin\keytool.exe" -genkeypair -v `
       -keystore carbrowser.jks -alias carbrowser -keyalg RSA -keysize 2048 -validity 10000
     [Convert]::ToBase64String([IO.File]::ReadAllBytes("carbrowser.jks")) | Set-Clipboard
     ```
  2. On GitHub, go to **Settings → Secrets and variables → Actions → New repository secret** and add:
     - `ANDROID_KEYSTORE_BASE64`: paste the clipboard.
     - `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS` (`carbrowser`) and `ANDROID_KEY_PASSWORD`.
  3. Uninstall the debug-key build once. Every build after that installs as an update.

## Android Auto: what official APIs can and cannot do

Context: an Android phone with Android Auto on the 2019 Škoda Octavia's factory infotainment.

| Goal | Possible officially? | Why |
|---|---|---|
| Show this browser (WebView) on the car screen | **No** | Android Auto apps use Google's Car App Library templates for specific categories: media, messaging, navigation, points of interest, IoT and similar. None of them lets an app show a web view. |
| Video on the car screen while driving | **No** | Not allowed for any app, and excluded by this project's rules. |
| Video on the car screen while parked | **Via Google's own path, depending on the car** | Google announced parked video for Android Auto at I/O 2026. It needs Android 17 or later on the phone and a compatible vehicle, and Google must accept each video app. Official **YouTube for Android Auto** started rolling out in December 2026, parked only. Whether a 2019 Octavia head unit qualifies is up to Google and the manufacturer. A third-party browser wouldn't be accepted as a video app. |
| CarBrowser icon on the car screen | **Not meaningfully** | Android Auto's developer settings ("Unknown sources") let sideloaded apps appear, but only apps built on the car templates, and those can't host a browser. |
| Hear the app's audio through the car | **Yes, today** | Android Auto routes phone media audio to the car like any app's audio. |
| Background audio from YouTube's website | **Not reliably** | YouTube's website normally pauses when the page is hidden. Android may also freeze a background app that has no foreground service. Background play is a YouTube Premium feature. |

**Practical takeaway:** for YouTube on the car screen while parked, the official YouTube app on Android Auto is the legitimate route if your phone and car end up supported. This app is for the phone screen, with car audio.

## Known limitations (Android)

- Tabs aren't restored after the app is closed.
- JavaScript `alert`/`confirm`/`prompt` dialogs, file uploads, downloads, camera/microphone and location permissions aren't implemented. Pages that ask are denied.
- Google account sign-in can be blocked in embedded WebViews by Google's own policy. If sign-in fails, that's the reason, and the app deliberately doesn't work around it.
- Background playback is an experiment, not a feature. There's no foreground media service.
- Only the debug build is produced. There's no Play Store release.
- No launcher icon yet; Android shows a default one.

### Media test protocol (on the phone)

Open **⋯ → Media diagnostics** before each test and read the log afterwards.

| # | Test | What to record |
|---|---|---|
| 1 | Play a YouTube video, then use YouTube's full-screen button and rotate | Full screen works? System bars hidden? Back exits full screen? |
| 2 | "Keep pages running" **off**: play, then press Home | Log: `visibilitychange` → `pause`; audio stops |
| 3 | "Keep pages running" **on**: play, press Home, then lock the screen | Does audio continue? For how long? |
| 4 | Play, then receive a call | Audio mode `ringing` / `in phone call` entries; does playback resume afterwards? |
| 5 | Play, then connect and disconnect Android Auto | Car connection entries; route change; "becoming noisy" on disconnect; banner shows and hides |
| 6 | Play over Android Auto, then use the car's pause or next controls | Do they do anything? |
| 7 | Leave a long video playing for 30 minutes or more | Any "renderer killed" entry? |

Write the results here under a "Results" heading.

## Sources

- Android Developers Blog, *Android for Cars* (May 2026): https://android-developers.googleblog.com/2026/05/android-for-cars-unifying-platforms-premium-experiences.html
- Google, parked/passenger app design guidance: https://developers.google.com/cars/design/create-apps/parked-passenger-apps/overview
- 9to5Google, YouTube rolling out for Android Auto (Dec 2026): https://9to5google.com/2026/12/04/youtube-finally-begins-rolling-out-for-android-auto/
- Digital Trends, Android Auto YouTube limits: https://digitaltrends.com/cars/android-auto-finally-gets-youtube-but-its-not-quite-what-google-promised
