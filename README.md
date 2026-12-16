<div align="center">

<img src="docs/logo.svg" width="96" height="96" alt="SensuPie logo" />

# SensuPie

Radial pie menu and edge-gesture launcher for Android.

[![Latest Release](https://img.shields.io/github/v/release/Esca-Byte/SensuPie?label=Download%20APK)](https://github.com/Esca-Byte/SensuPie/releases/latest)
[![Android](https://img.shields.io/badge/Android-12L%2B%20(API%2032%2B)-3DDC84?logo=android&logoColor=white)](https://developer.android.com)
[![License: GPL v3](https://img.shields.io/badge/License-GPLv3-blue.svg)](LICENSE)

</div>

---

Swipe in from the left edge, right edge, or bottom corners to open a radial pie menu and trigger actions, apps, modules, or sliders with one thumb.

No ads, no analytics, no `INTERNET` permission — everything runs offline on your device.

## What it includes

- **Edge & corner triggers** — Left, right, or both edges plus optional bottom corners, with independent size/position and keyboard avoidance.
- **55+ actions + tap/hold** — Navigation (Back, Home, Recents, Previous App, Split Screen), system toggles (Flashlight, Screenshot, Lock Screen, Wi-Fi/Bluetooth/NFC panels, Auto-Rotate, Keep Awake, DND, Dark Theme, Night Light, Extra Dim), scrolling, and developer tools. Every slice can have a separate hold action.
- **Rings & Smart Modules** — Nested custom rings, optional outer ring, plus live *Now Playing*, *Recent Apps*, *Calendar*, and *Current App* modules.
- **Split-arc sliders** — Outer-band sliders for Brightness, Media/Ring/Alarm/Notification volume, Media seek, and variable Flashlight brightness (Android 13+).
- **Look & feel** — 6 pie themes (*Expressive*, *Glass*, *Retro*, *Monolith*, *Dot*, *Noir*), Material You dynamic colors, 7 open animations, 8 synthesized sound packs, and configurable haptics.
- **Starter profiles & backups** — 4 built-in starter setups, `.json` file export/import, and clipboard setup sharing.
- **Auto-pause** — Pause automatically in games, fullscreen landscape video, landscape mode, lock screen, or specific apps, plus a Quick Settings tile and launcher shortcuts.

## Screenshots

<!-- Drop screenshots into docs/screenshots/ and uncomment:
| Home | Pie Overlay | Themes | Handle |
| :---: | :---: | :---: | :---: |
| ![Home](docs/screenshots/home.png) | ![Pie](docs/screenshots/pie.png) | ![Look](docs/screenshots/look.png) | ![Handle](docs/screenshots/handle.png) |
-->

*Screenshots coming soon in `docs/screenshots/`.*

## Permissions

SensuPie does not request `INTERNET`. Only Accessibility is required for the core pie; everything else is optional and only needed if you use that specific feature:

| Permission | Used for |
| :--- | :--- |
| **Accessibility Service** | Drawing the overlay and running global actions (Back, Home, Recents, Screenshot, Lock, Scroll). |
| **Modify System Settings** | Brightness slider, Auto-Rotate, Screen Timeout, Keep Awake, Show Taps. |
| **Notification Access** | *Now Playing* module and *Clear Notifications*. |
| **Do Not Disturb Access** | *Do Not Disturb* and *Sound Mode* toggles. |
| **Calendar** | Upcoming events in the *Calendar* module. |
| **Unrestricted Battery** | Keeps OEM battery managers from killing the overlay service. |
| **WRITE_SECURE_SETTINGS (ADB)** | Dark Theme, Night Light, Color Inversion, Extra Dim, Animation Speed, auto-recovery. |

Optional ADB grant for secure toggles:

```bash
adb shell pm grant com.sensupie.app android.permission.WRITE_SECURE_SETTINGS
```

## Build

Requires JDK 21 and Android SDK 36:

```bash
git clone https://github.com/Esca-Byte/SensuPie.git
cd SensuPie
./gradlew assembleRelease
```

## License

[GNU GPL-3.0](LICENSE)
