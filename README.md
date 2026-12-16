<div align="center">

# SensuPie

**A fast, Material 3 Expressive radial pie menu & edge gesture launcher for Android — 100% open-source, offline, and ad-free.**

[![Android](https://img.shields.io/badge/Android-12L%2B%20(API%2032%2B)-3DDC84?logo=android&logoColor=white)](https://developer.android.com)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.x-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white)](https://developer.android.com/jetpack/compose)
[![License: GPL v3](https://img.shields.io/badge/License-GPLv3-blue.svg)](LICENSE)
[![CI](https://github.com/Esca-Byte/SensuPie/actions/workflows/ci.yml/badge.svg)](https://github.com/Esca-Byte/SensuPie/actions/workflows/ci.yml)
[![Latest Release](https://img.shields.io/github/v/release/Esca-Byte/SensuPie?label=Download%20APK)](https://github.com/Esca-Byte/SensuPie/releases/latest)

*Swipe inward from either screen edge (or bottom corners) to trigger 55+ actions, nested app rings, live media & calendar modules, and smooth split-arc sliders — all with one thumb.*

[Download Latest APK](https://github.com/Esca-Byte/SensuPie/releases/latest) · [Features](#-features) · [Screenshots](#-screenshots) · [Permissions](#-permissions--privacy) · [Build from Source](#-build-from-source)

</div>

---

## Why SensuPie?

Modern phones are huge. Reaching the top of the screen for Quick Settings, Notifications, Brightness, or Back shouldn't require two hands.

- **Zero ads, zero analytics, zero internet permission** — everything stays strictly on your device.
- **120Hz native Canvas pie engine** — instant response, spring-driven physics, and pass-through taps so underlying apps never feel blocked.
- **Deeply customizable** — 6 visual themes, 8 synthesized sound packs, 8 edge handle shapes, dual-edge & corner triggers, hold-to-secondary actions, and shareable `.json` backups.

---

## Features

### Radial Pie Engine & Gestures
- **One-thumb edge & corner triggers** — Left edge, Right edge, Both edges, plus optional bottom-corner triggers with independent sizing, vertical position, and keyboard avoidance.
- **55+ built-in actions** — Back, Home, Recents, Previous App, Split Screen, Screenshot, Lock Screen, Power Menu, Flashlight, Wi-Fi/Bluetooth/NFC panels, Auto-Rotate, Keep Awake, Dark Theme, Night Light, Extra Dim, Do Not Disturb, Page Up/Down, Scroll Top/Bottom, App Info, Force Stop, Animation Speed, and more.
- **Tap + Hold dual actions** — Assign a secondary action to any slice by holding briefly.
- **Flick-to-select** — Overshoot fast swipes by direction without slowing down.
- **Nested Custom Rings & Outer Ring** — Group favorite apps, URLs, shortcuts, and controls into expandable sub-rings or a persistent outer ring.

### Smart Modules & Split-Arc Sliders
- **Smart Modules** — Live **Now Playing** (album art, visualizer, transport controls, seek), **Recent Apps** switcher, **Calendar** (remaining events + quick add), and **Current App** quick tools.
- **Split-Arc Sliders** — Slide smoothly around the outer edge for **Brightness**, **Media / Ring / Alarm / Notification Volume**, **Media Seek**, and **Variable Flashlight Brightness (Android 13+)**.

### Material 3 Expressive Themes & Tactile Feel
- **6 Pie Themes** — *Expressive*, *Glass*, *Retro*, *Monolith*, *Dot*, and *Noir* — plus Dynamic Wallpaper Colors (Material You), AMOLED mode, and custom color wheel.
- **8 Synthesized Sound Packs** — Procedural PCM audio (*Material*, *Glass*, *Clay*, *Keys*, *Noir*, *Pebble*, *Tile*, *Wood*) with pitch-scaled slice ticks.
- **7 Open Animations** — *Fan*, *Ripple*, *Cascade*, *Flip*, *Gather*, *Sweep*, and *Instant*.
- **1-Tap Starter Profiles** — Instantly switch between *One-Handed Daily*, *Power Developer*, *Media & Reading*, and *Minimalist*.
- **JSON Backup & Share** — Export/import `.json` files or copy/paste setup JSON to share your layout with others.
- **Smart Context Pausing** — Auto-pause in games, full-screen landscape video, landscape mode, lock screen, or specific apps — plus a **Quick Settings Tile** and **App Launcher Shortcuts**.

---

## Screenshots

> Add your device screenshots or demo GIFs to `docs/screenshots/` and uncomment the table below to showcase your themes and radial pie in action!

<!--
| Home & Live Preview | Radial Pie (Expressive) | Themes & Look | Edge Handle Studio |
| :---: | :---: | :---: | :---: |
| ![Home](docs/screenshots/home.png) | ![Pie](docs/screenshots/pie.png) | ![Look](docs/screenshots/look.png) | ![Handle](docs/screenshots/handle.png) |
-->

---

## Permissions & Privacy

SensuPie does **not** request `INTERNET` permission. Your data, swipe stats, and configs never leave your phone.

| Permission | Required? | What it is used for |
| :--- | :---: | :--- |
| **Accessibility Service** | Core | Draws the edge overlay and performs global actions (Back, Home, Recents, Screenshot, Lock Screen, Scrolling). |
| **Modify System Settings** | Optional | Brightness slider, Auto-Rotate, Screen Timeout, Keep Awake, and Show Taps. |
| **Notification Access** | Optional | *Now Playing* media controls/album art and *Clear Notifications* action. |
| **Do Not Disturb Access** | Optional | *Do Not Disturb* and *Sound Mode* (Ring/Vibrate/Silent) toggles. |
| **Calendar Access** | Optional | Shows today's remaining events inside the *Calendar* smart module. |
| **Unrestricted Battery** | Optional | Prevents aggressive OEM battery killers from stopping the edge overlay. |
| **WRITE_SECURE_SETTINGS (ADB)** | Optional | Toggles *Dark Theme*, *Night Light*, *Color Inversion*, *Extra Dim*, *Animation Speed*, and optional auto-recovery. |

### Optional ADB Command (Advanced Actions)
To enable system-secure toggles without root, connect your phone with USB Debugging enabled and run:

```bash
adb shell pm grant com.sensupie.app android.permission.WRITE_SECURE_SETTINGS
```

---

## Build from Source

### Requirements
- Android Studio Ladybug+ or JDK 17
- Android SDK 36 (`minSdk 32` / Android 12L+)

### Steps
```bash
git clone https://github.com/Esca-Byte/SensuPie.git
cd SensuPie

# Run unit tests
./gradlew testDebugUnitTest

# Build debug APK
./gradlew assembleDebug

# Build minified release APK (R8 enabled)
./gradlew assembleRelease
```

The built APK will be located at `app/build/outputs/apk/`.

---

## Support & Star

If SensuPie makes one-handed phone use better for you, consider giving it a **Star** on GitHub — it helps more Android users discover free, open-source, ad-free software!

- Found a bug or have an idea? [Open an Issue](https://github.com/Esca-Byte/SensuPie/issues).

---

## License

SensuPie is free software licensed under the **GNU General Public License v3.0 (GPL-3.0)** — see [LICENSE](LICENSE) for details.
