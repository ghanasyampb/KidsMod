# Changelog

All notable changes to **KidsMod** will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [1.1.2] - 2026-12-26

### Fixed
- **Android TV 11+ Blinking Countdown Pill (iFFALCON TV):** Guarded `overlayManager.hide()` in `KioskAccessibilityService` so `TYPE_WINDOW_STATE_CHANGED` events emitted by KidsMod's own `TYPE_ACCESSIBILITY_OVERLAY` countdown pill no longer hide the pill on Android TV 11+ unless `KidLauncherActivity` or `ParentalGateActivity` is actually in the foreground.

### Added
- **Community & TV Testing Docs:** Added a Google Play Protect (India / Google TV) sideload guide, a Tested TVs & Community Compatibility table, a community contributor call-to-action in `README.md`, and a `TV Compatibility Report` GitHub issue template (`.github/ISSUE_TEMPLATE/device_report.md`).

## [1.1.1] - 2026-12-26

### Added
- **Zero-ADB Remote-Only Setup (`KioskAccessibilityService`):** 1-toggle Accessibility protection powers both instant event-driven escape blocking (`TYPE_WINDOW_STATE_CHANGED`) and the floating countdown overlay (`TYPE_ACCESSIBILITY_OVERLAY` on API 22+) using only a TV remote — zero computer or ADB required.
- **Version Badge:** Displays the current version name and code (e.g., `v1.1.1 (3)`) in the top-right corner of the Parental Gate and Setup screens within the `32dp` overscan safe area.

### Fixed
- **Universal Android TV Accessibility Settings Launch (Mi TV Stub Bypass):** Probes exported Android TV / AOSP Accessibility activities first, detects and skips OEM stub handlers (such as `com.google.android.tv.frameworkpackagestubs/.Stubs$SettingsStub` on Xiaomi Mi TV / Android TV 9), and falls back cleanly to `Settings.ACTION_SETTINGS` with an on-screen navigation guide (`Open Device Preferences → Accessibility → KidsMod → Turn ON`).

### Changed
- `KioskWatchdogService` (`UsageStatsManager` + `SYSTEM_ALERT_WINDOW`) automatically yields when `KioskAccessibilityService` is active and remains available as an optional legacy fallback.

## [1.0.0] - 2026-12-25

### Added
- **Zero-Footprint Normal Mode:** Dynamic `KidHomeAlias` (`CATEGORY_HOME`) stays disabled when Kid Mode is off — zero background services, zero overlays, and zero Home-picker prompts during normal TV use.
- **Allowlist-Only Kid Launcher:** 10-foot D-pad grid showing only parent-approved TV and Android apps, with `32dp` HDMI overscan safe-area margins and smooth `1.05x` focus scaling.
- **3 Parental Lock Modes:**
  - **Worded Math** (default): Randomized English-word addition, subtraction, and multiplication challenges with 2-digit answers on a 3×4 D-pad keypad.
  - **Parent PIN:** 4–6 digit SHA-256-hashed PIN with masked bullet display (`• • • •`).
  - **Invisible D-Pad Sequence:** 4–8 directional presses (`Up/Down/Left/Right`) displaying only neutral dots (`● ● ● ●`) to prevent shoulder-surfing.
  - **Brute-Force Lockout:** 5 consecutive wrong attempts trigger a persisted 30-second cooldown.
- **Floating Countdown Overlay (`CountdownOverlayManager`):** Non-focusable, non-touchable (`FLAG_NOT_FOCUSABLE | FLAG_NOT_TOUCHABLE`) timer pill anchored within `32dp` overscan margins, with 60-second OLED burn-in pixel shifting and zero-churn text caching during 4K video playback.
- **Foreground Watchdog & Escape-Vector Defense (`KioskWatchdogService`):** 350ms `Handler` + `UsageStatsManager.queryEvents()` watchdog that snaps back from Home, Settings, Package Installer, Google Assistant, and OEM remote buttons (Netflix, Prime Video, PatchWall).
- **Power-Unplug & Reboot Survival (`BootReceiver`):** Single-write `endTimestamp` stored in Direct-Boot-safe Device-Protected Storage (`createDeviceProtectedStorageContext()`), with RTC cold-boot rollback detection and automatic kiosk/lock recovery after power loss.
- **100% Offline & Zero-Bloat Build:** No `INTERNET` permission, no analytics, no Jetpack Compose or Leanback bloat, and F-Droid-ready unsigned release builds (`dependenciesInfo` disabled).
