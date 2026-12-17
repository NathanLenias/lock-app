# Lock

**Block distracting apps with a physical NFC tag.**

Lock turns any NFC tag into a physical switch for your focus: tap it to block your distracting apps, tap it again to unblock them. No willpower negotiation with a "disable blocking" button. Unlocking requires the physical tag, so leaving your tag in another room means leaving your distractions there too.

<p>
  <a href="https://play.google.com/store/apps/details?id=com.nathanb.lock">
    <img alt="Get it on Google Play" src="https://play.google.com/intl/en_us/badges/static/images/badges/en_badge_web_generic.png" height="60">
  </a>
</p>

[![License: MIT](https://img.shields.io/badge/License-MIT-green.svg)](LICENSE)
![Platform](https://img.shields.io/badge/platform-Android%2013%2B-brightgreen)
![Kotlin](https://img.shields.io/badge/Kotlin-100%25-purple)

## Download

Lock is available in two ways:

- **Google Play** (recommended): automatic updates, signed by Google Play App Signing.
- **GitHub Releases**: the APK attached to each [release](https://github.com/NathanLenias/lock-app/releases), signed with my own key. No automatic updates: check the releases page (or use a tool like [Obtainium](https://github.com/ImranR98/Obtainium)) to get new versions.

**Pick one source and stick with it.** The two builds are signed with different keys, so Android will refuse to install one over the other. Switching sources means uninstalling first, which deletes your sessions, paired tags and settings (export a backup from Settings before you do).

## Features

- **NFC toggle**: pair one or more NFC tags; scanning a paired tag locks or unlocks your phone's distracting apps, even when the app isn't running
- **Profiles**: different app lists for different contexts (Work, Sleep, Focus...), including temporary and no-escape session types
- **Block or allow only**: block a list of apps, or allow a short list and block everything else
- **Notifications on hold** (optional): those from blocked apps wait until the end of the session
- **Manual mode**: no tag? Lock and unlock from the app, with timed sessions
- **Session stats**: history, streaks, weekly charts and total focused time
- **Safety valves**: emergency unlocks (limited), a 5-hour session timeout, and uninstalling always restores access
- **Private by design**: no account, no network calls, everything stays on your device; JSON backup/export included
- **Localized**: English, French, German, Turkish, Korean, Japanese. Light and dark themes.

## How it works

1. An [Accessibility Service](https://developer.android.com/guide/topics/ui/accessibility/service) watches for app launches while a session is active
2. When a blocked app opens, Lock bounces you back to the home screen and shows a gentle overlay
3. Lock/unlock state is toggled by scanning a paired NFC tag (Reader Mode in the foreground, NDEF intent routing from the background; pairing writes an [AAR](https://developer.android.com/develop/connectivity/nfc/nfc#aar) to the tag so Android launches Lock automatically)

No device-admin tricks, no VPN, no root. The blocklist, sessions and settings live in a local Room database and DataStore.

## Tech stack

- 100% Kotlin, single-activity Jetpack Compose (Material 3, custom design system)
- Room + DataStore, Kotlin Coroutines/Flow
- No third-party runtime dependencies beyond AndroidX

## Building from source

```bash
git clone https://github.com/NathanLenias/lock-app.git
cd lock-app
```

**Fonts (required):** Lock uses the [Satoshi](https://www.fontshare.com/fonts/satoshi) typeface, which is free but not redistributable, so the font files are not in this repo. Download Satoshi from Fontshare and drop these five files into `app/src/main/res/font/`:

```
satoshi_light.otf
satoshi_regular.otf
satoshi_medium.otf
satoshi_bold.otf
satoshi_black.otf
```

Then build and install:

```bash
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

NFC features need a physical device with NFC hardware (min SDK 33 / Android 13).

## Support

Lock is free, without ads or tracking. If it helps you focus, you can [support me on Ko-fi](https://ko-fi.com/nathanpmdev) ☕

## Related projects

- [Foqos](https://github.com/awaseem/foqos): a great NFC-based app blocker for iOS

## License

[MIT](LICENSE)
