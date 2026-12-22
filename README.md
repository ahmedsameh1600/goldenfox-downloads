# Golden Fox — Android downloads

Golden Fox is a mobile browser built on the GeckoView engine (GeckoView 162). This repository carries the published APKs and nothing else; the source lives in a private repository.

**Golden Fox is its own app, separate from the Falcon browser.** It has a different package (`com.goldenfalcon.goldenfox`) and its own signing key, so it installs alongside Falcon and neither updates over the other.

## Downloads

Every build is on the [Releases](../../releases) page. The current one is the newest release at the top.

| Release | File | Notes |
| --- | --- | --- |
| 1.0.1 | `GoldenFox-1.0.1-arm64.apk` | current, arm64-v8a |
| 1.0.0 | `GoldenFox-1.0.0-arm64.apk` | first Android build, arm64-v8a |

## Installing

1. Download the APK on the phone.
2. Android will ask to allow installing from this source the first time; allow it for the browser or file manager you downloaded with.
3. Open the file and install.

The APK is arm64-v8a only, for Android 8.0 (API 26) and newer. It will not install on a 32-bit device.

## What the build is

- Package: `com.goldenfalcon.goldenfox`
- Engine: GeckoView 162
- minSdk 26, targetSdk 35, arm64-v8a
- Signed with the app's own key: certificate SHA-256 `70c5705510246e290a9c971069cc93bdd7bb6736363f75766890e5e273208570`
