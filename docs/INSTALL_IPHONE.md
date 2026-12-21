# Installing CarBrowser on a physical iPhone with a free Apple ID

## What a free Apple ID allows

| | Free Apple ID ("Personal Team") | Paid Apple Developer Program |
|---|---|---|
| Install on your own iPhone | Yes | Yes |
| Signature lifetime | **7 days**, then the app stops launching until you re-sign it | 1 year |
| Apps installed this way at once | 3 | No practical limit |
| New App IDs | 10 per 7 days | No practical limit |
| Background audio (`UIBackgroundModes`) | Yes. It's an Info.plist key, not an entitlement. | Yes |
| CarPlay entitlement | **No** | Only after Apple approves a request |
| TestFlight / App Store | No | Yes |

A simulator build cannot be installed on an iPhone. You need the **device** build, signed with your Apple ID.

GitHub Actions cannot sign with a free Apple ID. Free-account signing requires an interactive Apple ID sign-in with two-factor authentication on the signing machine, and putting your Apple ID password into CI secrets is not something this project does. CI therefore produces an **unsigned** `.ipa`, and you sign it on a machine you control.

---

## One-time iPhone preparation (needed for both options)

1. Connect the iPhone to the computer with a USB cable, unlock it, and tap **Trust This Computer**.
2. Turn on Developer Mode. This is required on iOS 16 and later for any developer-signed app:
   1. Go to **Settings → Privacy & Security → Developer Mode**. The switch only appears after a development app has been installed once, or after Xcode has detected the phone. If it's missing, do the install step below first, then come back.
   2. Turn it on. The iPhone restarts.
   3. After the restart, tap **Turn On** and enter your passcode.

---

## Option A — Mac with Xcode (official Apple path, recommended)

This works on any Mac you can use for about 30 minutes: your own, a borrowed one, or a rented cloud Mac with USB passthrough. For USB, a physically present Mac is far easier.

**Requirements:** macOS 15.6 or later and Xcode 26.2 or later (free from the Mac App Store). Older Xcode versions cannot deploy to iOS 26.2.

1. Install the tools:
   ```bash
   xcode-select --install          # only if git is missing
   brew install xcodegen           # requires Homebrew: https://brew.sh
   ```
2. Get the code and generate the project:
   ```bash
   git clone https://github.com/foldnine/carbrowser.git
   cd carbrowser
   git checkout feature/poc-0.1
   xcodegen generate
   open CarBrowser.xcodeproj
   ```
3. Add your Apple ID to Xcode: **Xcode → Settings → Accounts → + → Apple ID**, then sign in.
4. Select the **CarBrowser** target, open **Signing & Capabilities**, and set:
   - **Automatically manage signing**: on.
   - **Team**: *Your Name (Personal Team)*.
   - **Bundle Identifier**: change `dev.foldnine.carbrowser` to something unique to you, for example `dev.foldnine.carbrowser.yourname`. Free teams need an identifier nobody else has registered.
5. Connect the iPhone, then pick it in the run-destination menu at the top of the window.
6. Press **Run** (⌘R). The first time, Xcode registers the device and creates the profile. The build installs, but the app won't open yet.
7. On the iPhone, go to **Settings → General → VPN & Device Management**, select your Apple ID under *Developer App*, and tap **Trust**.
8. Launch CarBrowser.

**Every 7 days:** connect the phone and press **Run** again. Your bookmarks and website sign-ins are kept.

**Note:** `xcodegen generate` recreates the project and resets the Team and Bundle Identifier fields, so you have to set them again (step 4). To avoid that, build from the command line after the first successful run:

```bash
xcodebuild -project CarBrowser.xcodeproj -scheme CarBrowser \
  -destination 'platform=iOS,name=<your iPhone name>' \
  -allowProvisioningUpdates \
  DEVELOPMENT_TEAM=<your 10-character team ID> \
  PRODUCT_BUNDLE_IDENTIFIER=dev.foldnine.carbrowser.yourname \
  build
```

Then install from Xcode's **Window → Devices and Simulators**, or press Run once in Xcode. Your team ID is shown in Xcode under **Settings → Accounts → your Apple ID**.

---

## Option B — Windows only: CI's unsigned `.ipa` + a third-party signing tool

Apple provides **no** Windows tool for signing or installing iOS apps. This option relies on third-party sideloading tools that sign an `.ipa` with your Apple ID and install it over USB (Sideloadly or AltStore/AltServer are commonly used). They are **not** Apple software and are not part of this project. Before using one, read these risks:

- **Credentials:** the tool signs in to Apple's developer services as you, so it handles your Apple ID password. App-specific passwords do not work for this. **Use a separate, secondary Apple ID** created only for sideloading, not your main account.
- **Trust:** download the tool only from its official website, and check what it asks for.
- **Lifetime:** the same 7-day and 3-app limits apply. Some tools can re-sign automatically over Wi-Fi when the PC is on the same network.

Steps:

1. Install Apple's USB device support on Windows: the **Apple Devices** app from the Microsoft Store, or iTunes from apple.com. These provide the driver the tools need to see the iPhone.
2. On GitHub, open the repository's **Actions** tab, choose the latest green **iOS POC Build** run on `feature/poc-0.1`, and download the `CarBrowser-builds` artifact. Unzip it to get `CarBrowser-unsigned.ipa`.
3. Connect and unlock the iPhone, then tap **Trust This Computer**.
4. In the sideloading tool, select the `.ipa`, select the iPhone, and enter the **secondary** Apple ID. If the tool offers to change the bundle ID, let it, so it doesn't clash with anyone else's.
5. After it installs, on the iPhone go to **Settings → General → VPN & Device Management**, select the Apple ID, and tap **Trust**.
6. Turn on Developer Mode if prompted (see *One-time iPhone preparation*), then launch CarBrowser.
7. Re-sign before the 7 days run out by repeating step 4. Downloading a newer artifact first gets you the latest build.

---

## Troubleshooting

| Symptom | Fix |
|---|---|
| "Untrusted Developer" when opening | Settings → General → VPN & Device Management → Trust |
| "Developer Mode required" | Settings → Privacy & Security → Developer Mode → On, then restart |
| App stopped opening after a week | The free signature expired. Re-sign or re-run it. |
| "Failed to register bundle identifier" | The ID is taken. Make the bundle identifier more unique. |
| "Maximum number of apps for free development profiles" | Delete one of your other sideloaded apps (limit is 3) |
| Xcode can't see the phone / "device support" error | Update Xcode to 26.2 or later, unlock the phone, re-trust the computer |
