# Lock

**Block distracting apps with a physical NFC tag.**

Lock turns any NFC tag into a physical switch for your focus: tap it to block your distracting apps, tap it again to unblock them. No willpower negotiation with a "disable blocking" button. Unlocking requires the physical tag, so leaving your tag in another room means leaving your distractions there too.

<p>
  <a href="https://play.google.com/store/apps/details?id=com.nathanb.lock">
    <img alt="Get it on Google Play" src="https://play.google.com/intl/en_us/badges/static/images/badges/en_badge_web_generic.png" height="60">
  </a>
</p>

[![License: GPL v3](https://img.shields.io/badge/License-GPLv3-green.svg)](LICENSE)
![Platform](https://img.shields.io/badge/platform-Android%2013%2B-brightgreen)
![Kotlin](https://img.shields.io/badge/Kotlin-100%25-purple)

<p>
  <img src=".github/screenshots/session.png" width="24%" alt="A session in progress: 3 apps allowed, with a timer">
  <img src=".github/screenshots/blocked-app.png" width="24%" alt="The screen shown when a blocked app is opened">
  <img src=".github/screenshots/profile.png" width="24%" alt="A profile that only allows three apps">
  <img src=".github/screenshots/stats.png" width="24%" alt="Statistics: streak, total time and recent sessions">
</p>

## Download

Lock is available in two ways:

- **Google Play** (recommended): automatic updates, signed by Google Play App Signing.
- **GitHub Releases**: the APK attached to each [release](https://github.com/NathanLenias/lock-app/releases), signed with my own key. No automatic updates: check the releases page (or use a tool like [Obtainium](https://github.com/ImranR98/Obtainium)) to get new versions.

**Pick one source and stick with it.** The two builds are signed with different keys, so Android will refuse to install one over the other. Switching sources means uninstalling first, which deletes your sessions, paired tags and settings (export a backup from Settings before you do).

## Features

### Blocking
- **NFC toggle**: pair up to 5 tags; scanning one locks or unlocks your apps, even when Lock isn't running
- **Block or allow only**: block a list of apps, or allow a short list and block everything else
- **Websites** (optional): block sites in your browser, with a list per profile
- **Notifications on hold** (optional): those from blocked apps wait until the end of the session. Calls and alarms always come through
- **Profiles**: different lists for different contexts (Work, Sleep, Focus...), each with its own tag if you want
- **Sessions with no escape**: a timer, and no way to unblock before it ends
- **Schedules**: block at set days and times. A scan can end the block or pause it, with a limit on the number of pauses
- **Manual mode**: no tag? Lock and unlock from the app

### Staying motivated
- **Stats**: history, streaks, weekly charts and total focused time
- **Garden**: an hour of session earns a drop to plant and grow flowers, bushes and trees

### Staying in control
- **Safety valves**: a limited number of emergency unlocks, a maximum session duration (5 hours by default, adjustable), and uninstalling always restores access
- **Private by design**: no account, no ads, no tracking. Lock doesn't even request the internet permission; your data stays on your device, with a JSON backup you control
- **Localized**: English, French, German, Turkish, Korean, Japanese. Light and dark themes

## How it works

1. An [Accessibility Service](https://developer.android.com/guide/topics/ui/accessibility/service) watches for app launches while a session is active
2. When a blocked app opens, Lock bounces you back to the home screen and shows a gentle overlay
3. Lock/unlock state is toggled by scanning a paired NFC tag (Reader Mode in the foreground, NDEF intent routing from the background; pairing writes an [AAR](https://developer.android.com/develop/connectivity/nfc/nfc#aar) to the tag so Android launches Lock automatically)

### Permissions

| Permission | Why | Required |
|---|---|---|
| Accessibility service | See which app opens, to block it. It cannot read the content of your screen | Yes |
| Display over other apps | Show the block screen | Yes |
| Accessibility service "Lock: websites" | Read the address bar of your browser, to block websites | Only for websites |
| Notification access | Hold the notifications of blocked apps | Only for notifications |
| Ignore battery optimizations | Keep blocking reliable | Recommended |

No device-admin tricks, no VPN, no root. The blocklist, sessions and settings live in a local Room database and DataStore.

## Tech stack

- 100% Kotlin, single-activity Jetpack Compose (Material 3, custom design system)
- Room + DataStore, Kotlin Coroutines/Flow
- Few dependencies beyond AndroidX: [Lottie](https://github.com/airbnb/lottie-android) for an animation, and the Google Play review library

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

Run the unit tests with `./gradlew testDebugUnitTest`.

## Contributing

Bug reports and ideas are welcome in the [issues](https://github.com/NathanLenias/lock-app/issues). Native speakers: corrections to the translations are especially useful (`app/src/main/res/values-xx/strings.xml`).

## Support

Lock is free, without ads or tracking. If it helps you focus, you can [support me on Ko-fi](https://ko-fi.com/nathanpmdev) ☕

## Related projects

- [Foqos](https://github.com/awaseem/foqos): a great NFC-based app blocker for iOS

## License

Copyright (c) 2026 NathanLenias

Lock is free software under the [GNU General Public License, version 3](LICENSE). You can use, study, share and modify it; if you distribute a modified version, you must publish its source code under the same license.

Versions up to and including 1.6.0 were released under the MIT license and remain available under it.
