# Google Play Console Permission & Data Safety Declarations — `ak luncher`

Use this reference when completing Google Play Console's **App Content** declarations for `com.ak.launcher`.

---

## 1. `QUERY_ALL_PACKAGES` Declaration
- **Core Functionality Category:** **Device Launcher / Home Replacement** (`CATEGORY_HOME`, `CATEGORY_DEFAULT`) and **System Utility / App Search**.
- **Justification:** `ak luncher` is a full Android Home screen launcher. Discovering all user-launchable applications via `LauncherApps` / `PackageManager` is essential to render the Home grid, swipe-up App Menu, category filtering, A–Z index, icon pack mapping, universal search, and `open <app>` console command.
- **Data Handling:** App package lists remain strictly on-device and are never transmitted off the phone.

---

## 2. `AccessibilityService` Declaration (`AkAccessibilityService`)
- **Is `AccessibilityService` used as an Accessibility tool?** **No** — declare accurately under Play Console's Accessibility API review as a user-initiated physical-action shortcut (if eligible/requested during review), OR note that it is **strictly optional** and disabled by default.
- **Exact Scope in Code (`AkAccessibilityService.kt` & `ak_accessibility_config.xml`):**
  - `android:canRetrieveWindowContent="false"`
  - `android:canPerformGestures="false"`
  - `onAccessibilityEvent` is a no-op (zero window content, keystrokes, or UI hierarchy events are ever observed, collected, or transmitted).
  - Performs **only** `GLOBAL_ACTION_POWER_DIALOG` (when user runs `power`) and `GLOBAL_ACTION_LOCK_SCREEN` (when user double-taps to lock).
- **Prominent Disclosure for Users:** Shown in-app before opening `Settings.ACTION_ACCESSIBILITY_SETTINGS`: states explicitly that the service is optional and used solely for opening the system Power dialog or locking the screen.

---

## 3. Sensitive Runtime & Special App Access Permissions

| Manifest Permission | Play Console Usage & In-App Trigger | Fallback When Denied |
|---|---|---|
| `READ_CONTACTS` / `WRITE_CONTACTS` | Directory screen & `call <name>` console command. Requested just-in-time on user action. | Direct dialer / SMS fallback (`ACTION_DIAL`, `ACTION_SENDTO`) continues working. |
| `ACCESS_COARSE_LOCATION` / `ACCESS_FINE_LOCATION` | `locate me` console command & optional `USE GPS` in Open-Meteo Weather widget. No background location (`ACCESS_BACKGROUND_LOCATION` is NOT requested). | Manual city entry in Weather; launcher works fully without location. |
| `READ_CALENDAR` | Upcoming 7-day events in the Calendar widget. Requested only when user taps `GRANT` on the widget. | Widget shows optional grant button; launcher works fully. |
| `PACKAGE_USAGE_STATS` | Daily foreground usage in App Usage Gauge widget. | Falls back to local on-device launch count in Room. |
| `BIND_NOTIFICATION_LISTENER_SERVICE` | Pull-down `System log` notification panel & active media title in Music Controls widget. | Quick control tiles, sliders, and media key buttons continue working. |
| `QUERY_ALL_PACKAGES` / `REQUEST_DELETE_PACKAGES` | Home app enumeration, search, and launching Android's system uninstall dialog when user taps Uninstall. | System apps cannot be removed; user apps confirm via OS dialog. |
| `WRITE_SETTINGS` / `ACCESS_NOTIFICATION_POLICY` | System-wide brightness, auto-rotate, and Do Not Disturb toggles inside `System log`. | Window-level brightness and launcher controls continue working. |
| `SYSTEM_ALERT_WINDOW` / `FOREGROUND_SERVICE_SPECIAL_USE` | Optional 1-tap Display Over Other Apps overlay (`AkStatusOverlayService`) to show the custom HUD bar & shade across other apps when Accessibility overlay is off. | Custom status bar & System Log continue working inside `ak luncher`. |
| `READ_PHONE_STATE` | Optional Dual-SIM slot detection, active mobile-data SIM highlight, and per-SIM signal bars in the HUD status bar & shade header. | Falls back gracefully to single-carrier state without SIM slot breakdown. |
| `BIND_INPUT_METHOD` | Optional system keyboard (`ak luncher Console Keyboard`). Never collects or learns password/incognito input. | Embedded home console keyboard continues working inside `ak luncher`. |

---

## 4. Data Safety Form Summary
- **Does your app collect or share any of the required user data types?** **No** (all user settings, contacts queries, notifications, notes, and keyboard dictionary remain locally on the user's device; Open-Meteo weather queries are ephemeral user-initiated requests with no account or device identifier).
- **Is all user data encrypted in transit?** Yes (Open-Meteo requests use `https://`).
- **Do you provide a way for users to request data deletion?** Yes — users can clear all local data in **Advanced Settings → Reset All Local Settings** or uninstall the app.
