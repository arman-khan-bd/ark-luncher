# Privacy Policy — ak luncher

**Effective Date:** December 13, 2026  
**Application:** `ak luncher` (`com.ak.launcher`)

## 1. Core Privacy Principle: On-Device Only
`ak luncher` is built to operate without user accounts, cloud synchronization, analytics SDKs, advertising identifiers, or third-party trackers.

- **Local Storage:** Launcher preferences, home screen layouts, folders, dock shortcuts, custom commands, macros, quick notes, and optional non-sensitive keyboard vocabulary are stored strictly on your device using Android Room and Jetpack DataStore (`android:allowBackup="false"`).
- **User-Controlled Backups:** If you export a theme preset (`.aktheme.json`) or full backup (`.json`), the file is written only to the local location you select via Android's Storage Access Framework.

## 2. Password & Sensitive Input Protection
When using the built-in `ak luncher Console Keyboard` (`AkInputMethodService`):
- Password fields (`TYPE_TEXT_VARIATION_PASSWORD`, `TYPE_TEXT_VARIATION_VISIBLE_PASSWORD`, `TYPE_TEXT_VARIATION_WEB_PASSWORD`, `TYPE_NUMBER_VARIATION_PASSWORD`) and `IME_FLAG_NO_PERSONALIZED_LEARNING` sessions are detected automatically.
- Word learning, suggestion queries, and clipboard history reading/logging are **completely disabled** during sensitive input.

## 3. Optional Permissions & How They Are Used
`ak luncher` never forces optional permissions on launch. If you decline any optional permission, the launcher continues functioning normally.

| Capability | Purpose | When Requested |
|---|---|---|
| Installed Apps (`QUERY_ALL_PACKAGES`) | Display launchable apps in the App Menu, Search, Favorites, and Icon Pack mapper | Install-time (required for Home launcher functionality) |
| Contacts (`READ_CONTACTS`, `WRITE_CONTACTS`) | Show your directory, run `call <name>`, and add/edit/delete contacts | Just-in-time when opening Contacts or running `call <name>` |
| Location (`ACCESS_COARSE_LOCATION`, `ACCESS_FINE_LOCATION`) | Display coordinates for `locate me` or GPS lookup for Weather | Just-in-time when running `locate me` or tapping `USE GPS` in Weather |
| Calendar (`READ_CALENDAR`) | Display upcoming events on the optional Calendar widget | Just-in-time when tapping `GRANT` on the Calendar widget |
| Notification Access (`NotificationListenerService`) | Mirror active notifications into the pull-down `System log` panel and show active media metadata | Optional Android Settings toggle opened only by user |
| Accessibility Service (`AkAccessibilityService`) | Perform Android `GLOBAL_ACTION_POWER_DIALOG` (`power`) and `GLOBAL_ACTION_LOCK_SCREEN` (double-tap lock) only | Optional Android Settings toggle; no screen text or events are read or stored |
| App Usage Access (`PACKAGE_USAGE_STATS`) | Show daily foreground usage in the App Usage Gauge widget | Optional Android Settings toggle; falls back to local launch counts |
| Modify System Settings / DND (`WRITE_SETTINGS`, `ACCESS_NOTIFICATION_POLICY`) | Toggle system brightness, auto-rotation, and Do Not Disturb from `System log` | Optional Android Settings toggles |
| Biometric (`USE_BIOMETRIC`) | Lock/unlock the Hidden Apps vault locally via Android `BiometricPrompt` | When opening the Hidden Apps tab |

## 4. Network Requests (Weather Widget Only)
If you configure the optional **Weather** widget, `ak luncher` sends only your chosen city name or latitude/longitude coordinates directly to **Open-Meteo** (`api.open-meteo.com` / `geocoding-api.open-meteo.com`) to retrieve current weather telemetry. No device identifiers or personal data are sent.

## 5. Data Deletion
You can clear learned keyboard data, custom commands, macros, and all local preferences at any time inside **Advanced Settings → Reset All Local Settings**, or by uninstalling `ak luncher`.
