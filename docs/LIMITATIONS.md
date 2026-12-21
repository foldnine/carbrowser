# Known limitations — POC 0.1

## Build and distribution

- CI builds aren't installable as-is. The simulator build runs only in the Simulator, and the device `.ipa` is unsigned. See [INSTALL_IPHONE.md](INSTALL_IPHONE.md).
- Free Apple ID signing lasts 7 days and allows 3 apps. There is no TestFlight or App Store.
- There are no automated tests yet. CI proves that the code compiles, not that it behaves correctly.
- There's no app icon. iOS shows a blank placeholder icon.

## Browser

- Tabs are not restored after the app is quit.
- JavaScript `alert()`, `confirm()` and `prompt()` dialogs aren't shown. They need a `WKUIDelegate` panel implementation, planned for the next milestone. Most sites, YouTube included, don't depend on them.
- There's no history list, private mode, downloads, find-in-page, or reader mode.
- File uploads (`<input type=file>`) use WebKit's built-in picker, which hasn't been tested here.
- Non-web links (`tel:`, `mailto:`, app links) open the matching iOS app, and only when you tap them.
- Tapping a link to a different site can open that site's native app if it is installed (iOS universal links). Typing an address or staying within YouTube does not trigger this.
- The user agent adds the `Version/<iOS major>.0 Safari/604.1` tokens for compatibility. If a site still misdetects it, a different value may be needed.
- `http://` pages load in the web view (the `NSAllowsArbitraryLoadsInWebContent` setting) and are marked "Not secure". Native networking stays HTTPS-only.

## Media and YouTube

- **Background playback is not guaranteed.** The app declares background audio and can use the `.playback` category, which *permits* audio to continue. In practice:
  - YouTube's mobile website usually pauses video when the page becomes hidden (app in the background or screen locked). Background play is a YouTube Premium feature of YouTube's own apps, and this project doesn't bypass it.
  - WebKit plays media in its own process and manages the audio session while media plays, so it can override the category the app sets.
- Picture in Picture is enabled in the configuration, but whether YouTube's website offers it inside a third-party WKWebView hasn't been verified.
- Whether WKWebView media appears in Control Center / Now Playing and responds to the car's controls is untested.
- After a phone call or Siri, playback doesn't resume automatically. The app logs whether iOS suggests resuming but leaves resuming to the site and to you.
- Autoplay is disabled: media starts only when you tap the site's controls.
- No ad blocking and no stream extraction, by design.

## CarPlay

- Nothing appears on the CarPlay display. That needs an Apple-granted entitlement; see [CARPLAY.md](CARPLAY.md).
- Audio reaches the car through the normal CarPlay audio route, like any app.
- The "don't watch video while driving" banner is a reminder only. The app can't tell whether the car is moving.

---

## Media test protocol (run on the iPhone)

Open **⋯ → Media Diagnostics** before each test and read the event log afterwards. Each test needs the phone and, for some, the car.

| # | Test | What to record |
|---|---|---|
| 1 | Play a YouTube video inline, then rotate the phone and use the site's full-screen button | Does inline playback work? Does full screen use the native player? |
| 2 | Playback category on; flip the silent switch during playback | Does audio continue? |
| 3 | Same with the playback category **off** (Ambient) | Does audio stop with the silent switch on? |
| 4 | Play, then press the Home gesture or lock the screen | Log: `visibilitychange` → `pause`? How many seconds until audio stops? |
| 5 | Play, then receive a call or trigger Siri | Interruption *Began* / *Ended*, and whether resume was suggested |
| 6 | Play, then connect and disconnect USB CarPlay | Route change entries: `CarAudio` appears and disappears; banner shows and hides |
| 7 | Play over CarPlay, then press the car's pause or next controls | Do they do anything? Is anything shown on the CarPlay Now Playing screen? |
| 8 | Play, then try Picture in Picture from YouTube's player | Is it offered? Does it work? |
| 9 | Leave a long video playing for 30 minutes or more | Any reload, meaning the web content process was terminated? |

Write the results into this file under a "Results" heading so the next milestone builds on measured behaviour, not assumptions.
