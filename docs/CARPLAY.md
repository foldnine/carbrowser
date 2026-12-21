# CarPlay: what official APIs can and cannot do (iOS 26.2)

Reference setup: iPhone on iOS 26.2, a 2019-era factory infotainment unit with wired (USB) CarPlay, and a free Apple ID.

## Summary

| Goal | Possible officially? | Why |
|---|---|---|
| Show this browser (WKWebView) on the car screen | **No** | CarPlay apps use Apple's fixed templates. No CarPlay category lets an app draw a web view. |
| Show YouTube video on the car screen while driving | **No** | Not allowed for any app on any car. Also excluded by this project's own rules. |
| Show video on the car screen while parked | **Not on the reference car** | Needs Apple's "video in car" feature, which the car manufacturer must support. 2019-era head units don't. |
| Have a CarBrowser icon on the CarPlay home screen | **Not with a free Apple ID** | Needs an Apple-granted CarPlay entitlement, which requires a paid Developer Program membership and Apple's approval for a qualifying category. |
| Hear this app's audio through the car speakers | **Yes, today** | When CarPlay is connected, iOS routes any app's audio to the car. The app sees this as port type `.carAudio`. |
| Keep YouTube website audio playing with the phone locked | **Not reliably** | The app permits background audio, but YouTube's website normally pauses when the page is hidden. Background play is a YouTube Premium feature of YouTube's own apps. |
| Control playback from the car's steering wheel or screen | **Untested** | iOS may deliver remote commands to the "now playing" app, but whether WKWebView media registers as now playing in a third-party app has to be tested on the device. |

## How CarPlay apps work

- **Entitlement first.** An app appears on the CarPlay screen only if Apple has granted it a CarPlay entitlement for one specific category. You request it through Apple's CarPlay developer page, which requires a paid Apple Developer Program membership. Apple reviews whether the app really belongs to that category. You cannot write or "add" an entitlement yourself: a signed app containing one Apple didn't grant fails to install or is rejected. This project contains none.
- **Categories.** Apple's CarPlay Developer Guide lists them. Audio, communication and navigation are the long-standing ones, alongside driving-task apps such as EV charging, parking, fuelling and quick food ordering. Each category allows only certain templates.
- **Templates, not views.** CarPlay UI is built from `CPTemplate`s supplied by Apple: lists, grids, tab bars, Now Playing, information screens and so on. iOS draws them on the car's screen. Navigation apps may also draw their own map, but only a map, and using that surface for web or video content would violate the category rules.
- **No mirroring.** CarPlay doesn't mirror the iPhone screen, and no public API makes it do so.

## Video in CarPlay

- Starting with iOS 26, Apple allows video on the CarPlay screen **only while the vehicle is parked**, and only in vehicles whose manufacturer supports the "video in car" feature. It works by streaming over AirPlay to the car.
- Apple's WWDC26 session for developers describes **CarPlay video apps** built on that feature for **iOS 27**. They need a CarPlay video entitlement, must support AirPlay video streaming, and appear only in cars that support video in car.
- 2019-era factory infotainment units predate this feature, and no head-unit update adding it is known. **On older cars, plan on no video on the car's screen.**

## The legitimate path forward

1. **Today, with a free Apple ID:** use the phone-side browser. The car plays its audio through CarPlay's audio route. Use the Media Diagnostics screen to measure what actually happens with YouTube's website, such as background behaviour, interruptions and route changes.
2. **If a CarPlay icon matters:** join the paid Developer Program and request the **CarPlay audio** entitlement, but only for audio content the app is entitled to play itself, using `AVPlayer` and the Now Playing template. Streaming audio pulled out of YouTube's website or player would break YouTube's Terms of Service, and Apple would very likely reject the entitlement request. A "YouTube in CarPlay" audio app is not a realistic legitimate goal. YouTube Music's own app already provides CarPlay audio.
3. **Video:** only with a newer vehicle that supports video in car, the CarPlay video entitlement on iOS 27 or later, and an app with rights to the video content. Video plays only while parked.

Code organisation: a CarPlay module would add a `CPTemplateApplicationSceneDelegate` and a scene entry in Info.plist. It would read state from `TabManager` and `MediaSessionController`, neither of which depends on CarPlay. Nothing is added until an entitlement exists, because the scene can't connect without one.

## Testing without a car

With an entitlement, Apple's **CarPlay Simulator** (in *Additional Tools for Xcode*, Mac only) and the Xcode Simulator's **I/O → External Displays → CarPlay** run CarPlay scenes. Without an entitlement, neither will show the app.

## Sources

- Apple, *CarPlay Developer Guide* and CarPlay developer page: developer.apple.com/carplay
- Apple WWDC26 session 212 (CarPlay): https://developer.apple.com/videos/play/wwdc2026/212/
- 9to5Mac, CarPlay video in iOS 26: https://9to5mac.com/2025/09/04/carplay-video-ios-26/
- TechSpot, CarPlay video while parked: https://www.techspot.com/news/108296-apple-carplay-opens-up-video-streaming-apps-ios.html

Last reviewed December 2026. CarPlay rules change with each iOS release, so check Apple's current guide before applying for an entitlement.
