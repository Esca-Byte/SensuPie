# Changelog

All notable changes to **SensuPie** are documented in this file.

## [0.2.1] - 2026-12-16

### Changed
- Signed release APKs with a permanent release keystore for seamless in-place updates and Obtainium auto-updates.
- Added app logo and streamlined `README.md`.

## [0.2.0] - 2026-12-16

### Added
- **Backup, Restore & Shareable Configs**: Export/import `.json` backups via Android file picker or copy/paste setup JSON via clipboard.
- **1-Tap Starter Profiles**: Curated presets (*One-Handed Daily*, *Power Developer*, *Media & Reading*, *Minimalist*) on the Home screen.
- **Variable Flashlight Brightness Slider (Android 13+)**: Smooth multi-level torch brightness via `CameraManager.turnOnTorchWithStrengthLevel` with automatic on/off fallback.
- **App Launcher Shortcuts**: Long-press the app icon to quickly Pause/Resume, open Practice Arena, or jump to Settings & Backup.
- **Local Private Swipe Stats**: On-device daily swipe counter and top-used slice summary on Home (resettable, 100% offline).
- **Open-Source About Upgrades**: Direct links to GitHub source, issue tracker, GPL-3.0 license info, and a Reset All Settings action.
- **Notification Volume Slider**: Replaced no-op zoom slider with working Notification Volume slider.

### Fixed
- Fixed Haptic Strength pill selector preventing **Light** from being highlighted/selected.
- Fixed `Hide handles` (60s) not automatically restoring handles when the timer expired.
- Fixed right-side corner handle incorrectly inheriting left-edge handle configuration.
- Fixed `rightEdgeEnabled` JSON deserialization fallback mismatch.
- Fixed **Keep Awake** to toggle back to the previous screen timeout instead of staying at 30 minutes.
- Fixed **Battery Settings** action to open Android's Battery Usage screen.
- Enabled R8 code minification and resource shrinking for release builds.

## [0.1.3] - Initial Open-Source Base
- 120Hz native Canvas radial pie engine with 6 themes, 8 synthesized sound packs, 8 handle shapes, 55+ actions, Smart Modules, and Practice Arena.
