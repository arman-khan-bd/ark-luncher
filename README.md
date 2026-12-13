# ak luncher

Futuristic sci-fi console Android Home Launcher built with **Kotlin**, **Jetpack Compose**, **MVVM**, **Hilt**, **Room**, **DataStore**, and **Kotlin Flow** (`minSdk 23` / Android 6.0 Marshmallow, `targetSdk 37`).

> **Note on Android 5.0/5.1 vs Android 6.0+:** Modern Jetpack Compose (`1.13.x`), Room (`2.8.x`), Hilt (`2.61`), Lifecycle (`2.9.x`), Activity (`1.10.x`), and Biometric (`1.4.x`) require at least `minSdk 23` (Android 6.0 Marshmallow). Android 5.0/5.1 (API 21–22) is unsupported by those libraries without downgrading the entire Compose/Kotlin/AGP toolchain.

## Core Features
- **Two Home Themes:** Switchable **Console** and **Grid** themes with swipe pages, persistent Dock, Folders, drag-and-drop, and long-press menus saved in Room.
- **Unified Compose Keyboard:** Transparent thin-lined cyan keyboard with long-press sub-hints, symbols, emoji, configurable second language, clipboard, height/vibration settings, and system `InputMethodService` (never learns or saves password input).
- **Swipe-Up App Menu:** `LauncherApps`-backed app matrix with list/tile views, cyan-tinted or original icons, A–Z rail, categories, recent apps, shortcuts, and fingerprint-locked hidden apps (`BiometricPrompt`).
- **Resizable Widgets:** Built-in HUD Clock, Date Ring, Battery, Storage, Memory, App Usage Gauge (`UsageStatsManager`), Open-Meteo Weather, Calendar, Music Controls, and local Quick Notes, plus third-party `AppWidgetHost` support.
- **Pull-Down System Log:** `NotificationListenerService`-backed notification stream grouped by app with swipe-to-dismiss, inline reply, quick control tiles (Torch, DND, Rotate, Wi-Fi, Bluetooth), and bar sliders for Brightness & Volume.
- **Contacts Directory:** `ContactsContract` CRUD, favorites ring avatars, A–Z rail, and round outlined Dial/SMS buttons.
- **Advanced Settings & Extras:** Searchable live settings, skippable boot sequence, universal search, double-tap to lock, 4-direction swipe gestures, command macros, focus mode, icon packs, local JSON backup/restore, and `.aktheme.json` theme export/import.

## GitHub Actions APK Build & Release
The workflow at `.github/workflows/android-release.yml`:
1. Runs `testDebugUnitTest`, `assembleDebug`, and `assembleRelease` on pushes and PRs.
2. Publishes APKs (and signed AAB when signing secrets are set) to a **GitHub Release** whenever you push a `v*` tag (for example `git tag v1.0.0 && git push origin v1.0.0`) or trigger **Actions → Android Build & Release → Run workflow** with a `release_tag`.

### Optional Release Signing Secrets in GitHub
In your GitHub repository **Settings → Secrets and variables → Actions**, add:
- `KEYSTORE_BASE64`: Base64-encoded `.jks` keystore (`[Convert]::ToBase64String([IO.File]::ReadAllBytes("ak-release.jks"))`)
- `KEYSTORE_PASSWORD`: Keystore password
- `KEY_ALIAS`: Key alias
- `KEY_PASSWORD`: Key password

If these secrets are not set, the workflow signs the R8 release APK with Android's local debug key (`ak-luncher-v*-release-testkey.apk`, verified for `v1 + v2 + v3` signatures down to API 23) alongside `ak-luncher-v*-debug.apk` so downloads install cleanly on Android 6.0 through Android 17 (including Android 11).

## Documentation
- [Privacy Policy](docs/PRIVACY_POLICY.md)
- [Google Play Permission Declarations](docs/PLAY_STORE_PERMISSIONS.md)
- [Signed Release Build Guide](docs/RELEASE_SIGNING.md)
