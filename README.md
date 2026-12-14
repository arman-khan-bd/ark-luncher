# ak luncher

Futuristic sci-fi console Android Home Launcher built with **Kotlin**, **Jetpack Compose**, **MVVM**, **Hilt**, **Room**, **DataStore**, and **Kotlin Flow** (`minSdk 21` / Android 5.0 Lollipop, `targetSdk 37`).

## Core Features
- **Two Home Themes:** Switchable **Console** and **Grid** themes with swipe pages, persistent Dock, Folders, drag-and-drop, and long-press menus saved in Room.
- **Unified Compose Keyboard:** Transparent thin-lined cyan keyboard with long-press sub-hints, symbols, emoji, configurable second language, clipboard, height/vibration settings, and system `InputMethodService` (never learns or saves password input).
- **Swipe-Up App Menu:** `LauncherApps`-backed app matrix with list/tile views, cyan-tinted or original icons, A–Z rail, categories, recent apps, shortcuts, and fingerprint-locked hidden apps (`BiometricPrompt`).
- **Resizable Widgets:** Built-in HUD Clock, Date Ring, Battery, Storage, Memory, App Usage Gauge (`UsageStatsManager`), Open-Meteo Weather, Calendar, Music Controls, and local Quick Notes, plus third-party `AppWidgetHost` support.
- **Unified Console Command Executor & Single-Tap Launcher:** Left command tiles, top-of-keyboard chips, grid/dock tiles, and typed `GO` commands all route through `CommandExecutor` with immediate single-tap execution, cyan press feedback, live log output, and instant `open` / `call` quick pickers.
- **Global Pull-Down Shade, HUD Media Player, Quick Settings Customizer & Full Notification Listener Suite:** Optional `AccessibilityService` overlay (`TYPE_ACCESSIBILITY_OVERLAY`, zero screen content reading and not declared as an accessibility tool) puts a non-blocking pull-down trigger over apps (automatically compacted into a centered pull-handle in fullscreen games/videos, responsive across portrait & landscape via `onConfigurationChanged`, screen-off auto-dismiss + privacy-safe Lock Screen mode, bounded post-reboot attach retries, and crash/battery-hardened notification & telemetry throttling). Shade settings control **transparency, panel accent, QS columns (3–5), trigger size, vibration haptics, lock screen controls, and fullscreen handle behavior**. Includes a HUD header deck (**Clock, Date, Battery, Network, Settings & Power** notched tiles), an interactive **Media Player Card** (album art thumbnail, live/scrubbable bar seek slider, source app badge, and track controls), full `NotificationListenerService` suite (expand/collapse, images, actions, inline reply, swipe dismiss, clear all, snooze, grouping, conversations, silent section, ongoing & progress notifications, Room history, per-app pin/hide rules), plus 18 customizable Quick Settings tiles covering direct controls (**Torch, Brightness, Auto-Brightness, Multi-Stream Volumes, Ringer, DND, Rotation, Screenshot, Lock, Power Menu**) and Android settings / **optional Shizuku direct switching** (**Wi-Fi, Mobile Data, Bluetooth, Airplane Mode, Hotspot, Location, NFC, Battery Saver, Dark Mode**) with long-press-for-Settings on every tile and slider.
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

If these secrets are not set, the workflow signs the R8 release APK with Android's local debug key (`ak-luncher-v*-release-testkey.apk`, verified for `v1 + v2 + v3` signatures down to API 21) alongside `ak-luncher-v*-debug.apk` so downloads install cleanly on Android 5.0 through Android 17 (including Android 6 and Android 11).

## Documentation
- [Privacy Policy](docs/PRIVACY_POLICY.md)
- [Google Play Permission Declarations](docs/PLAY_STORE_PERMISSIONS.md)
- [Signed Release Build Guide](docs/RELEASE_SIGNING.md)
