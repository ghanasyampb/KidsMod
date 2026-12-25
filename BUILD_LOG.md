# KidsMod — Build Plan & Agent Handoff Log (`BUILD_LOG.md`)

> **Instructions for Antigravity IDE Agent:**
> Follow the phases below in order while strictly obeying [AGENTS.md](AGENTS.md) and [PROJECT_SPEC.md](PROJECT_SPEC.md).
> After finishing each phase (and at final completion), check off the boxes and write concise notes/comments under **Agent Comments** so another agent or reviewer can audit your work.

---

## Execution Phases

- [x] **Phase 1 — Foundation:** Generate Gradle files (`settings.gradle.kts`, root `build.gradle.kts`, `gradle.properties`, `app/build.gradle.kts` with R8 `isMinifyEnabled = true` & `isShrinkResources = true`, `app/proguard-rules.pro`, `.gitignore`), `AndroidManifest.xml`, and `res/values/*`. Pause briefly for review before Phase 2.
- [x] **Phase 2 — Data, Parental Gate & Setup:** Implement `PrefsStore.kt` (single-write `endTimestamp`), `MathGateGenerator.kt` (worded math), `ParentalGateActivity.kt` (3×4 D-pad numeric keypad), `InstalledAppsLoader.kt`, and `SetupActivity.kt`.
- [x] **Phase 3 — Kid Launcher:** Implement `KidLauncherActivity.kt` (`KidHomeAlias` toggling + Time's Up lock screen), `AppAdapter.kt`, and pure XML 10-foot focus drawables/layouts (`32dp` overscan).
- [x] **Phase 4 — Overlay, Watchdog & Reboot:** Implement `CountdownOverlayManager.kt` (`TYPE_APPLICATION_OVERLAY` / API 21–25 fallback, `FLAG_NOT_FOCUSABLE | FLAG_NOT_TOUCHABLE`, `32dp` overscan + OLED pixel-shift), `KioskWatchdogService.kt` (1000ms `Handler` + `UsageStatsManager.queryEvents()` escape-vector defense), and `BootReceiver.kt`.
- [x] **Phase 5 — Build & Verify:** Run `./gradlew assembleDebug` and `./gradlew assembleRelease`, resolve any API 21–35 / lint warnings, and record the final release APK size below.

---

## Agent Comments & Completion Report

### Phase 1 Notes
- Status: Completed
- Files created / modified:
  - `settings.gradle.kts`
  - `build.gradle.kts` (AGP `8.7.3`, Kotlin `2.0.21`)
  - `gradle.properties`
  - `app/build.gradle.kts` (`minSdk = 21`, `targetSdk = 35`, `compileSdk = 35`, R8 `isMinifyEnabled = true`, `isShrinkResources = true`, minimal deps: `androidx.core:core-ktx:1.15.0` & `androidx.recyclerview:recyclerview:1.3.2`)
  - `app/proguard-rules.pro`
  - `.gitignore`, `local.properties` (gitignored), Gradle Wrapper (`gradlew`, `gradlew.bat`, `gradle/wrapper/*` on Gradle `8.9`)
  - `app/src/main/AndroidManifest.xml` (offline — zero `INTERNET` permission; `SYSTEM_ALERT_WINDOW`, `PACKAGE_USAGE_STATS`, `RECEIVE_BOOT_COMPLETED`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE`, `QUERY_ALL_PACKAGES`, `POST_NOTIFICATIONS`; `KidHomeAlias` disabled by default; `KioskWatchdogService` with `specialUse` FGS property; `BootReceiver` with directBootAware + OEM quickboot actions)
  - `app/src/main/res/values/colors.xml`, `dimens.xml` (`overscan_margin = 32dp`), `strings.xml`, `themes.xml` (`android:Theme.Material.NoActionBar`)
  - `app/src/main/res/drawable/ic_kidsmod_icon.xml`, `tv_banner.xml` (pure XML vector drawables)
- Build verification:
  - `gradle wrapper --gradle-version 8.9` — PASSED
  - `.\gradlew.bat :app:tasks --group=build` — PASSED (`BUILD SUCCESSFUL`)
  - Release APK size: N/A (Phase 1 foundation only; source components added in Phases 2–4)
- Notes / decisions:
  - Used pure platform `android:Theme.Material.NoActionBar` (API 21+) instead of AppCompat/Leanback to keep APK size minimal and obey zero-bloat rules.
  - Used pure XML vector drawables for `ic_kidsmod_icon` and `tv_banner` (API 21+ compatible, zero PNG bloat).
  - Configured `release` build type to use debug signing locally so `assembleRelease` can produce a sideloadable APK during verification.
  - `docs/adb-commands.md` was already present and verified against `PROJECT_SPEC.md`.

### Phase 2 Notes
- Status: Completed
- Files created / modified:
  - `app/src/main/java/com/kidsmod/tv/data/PrefsStore.kt` (uses `createDeviceProtectedStorageContext()` on API 24+ for Direct Boot safety with `BootReceiver`; single-write `.commit()` session state transitions; `isClockRollbackDetected()`; `formatRemainingTime()`)
  - `app/src/main/java/com/kidsmod/tv/gate/MathGateGenerator.kt` (randomized English-word addition, subtraction, multiplication with 2-digit answers `10..99`)
  - `app/src/main/java/com/kidsmod/tv/gate/ParentalGateActivity.kt` (closed 3×4 D-pad keypad, hardware digit/DEL/ENTER support, shake + fresh challenge on wrong answer, `MODE_ENTER` / `MODE_EXIT`)
  - `app/src/main/java/com/kidsmod/tv/launcher/InstalledAppsLoader.kt` (queries `CATEGORY_LEANBACK_LAUNCHER` + `CATEGORY_LAUNCHER`, API 33 `ResolveInfoFlags` guard, banner-first with icon fallback, excludes KidsMod and Settings/PackageInstaller)
  - `app/src/main/java/com/kidsmod/tv/setup/SetupActivity.kt` (duration presets 15–90m, async allowlist grid loading, overlay/usage permission banner with API 21–35 guards and Mi Box ADB fallback hint)
  - `app/src/main/res/drawable/focus_selector.xml`, `keypad_btn_bg.xml`, `btn_primary_bg.xml`
  - `app/src/main/res/layout/activity_parental_gate.xml`, `activity_setup.xml`
- Notes / decisions:
  - Switched `PrefsStore` to Device-Protected Storage on API 24+ per review feedback so `LOCKED_BOOT_COMPLETED` never crashes on Credential-Encrypted storage.
  - Used `.commit()` on state transitions (never written per second) so timer end timestamp survives sudden power unplugs.
  - Kept `activity_parental_gate.xml` side-by-side and `activity_setup.xml` compact to fit `960×540dp` TV viewports within `32dp` overscan safe margins.

### Phase 3 Notes
- Status: Completed
- Files created / modified:
  - `app/src/main/java/com/kidsmod/tv/launcher/AppAdapter.kt` (shared `RecyclerView.Adapter` for Setup multi-select and Kid Launcher; `1.05x` focus scale + `8f` elevation animation; scale/elevation synced in `onBindViewHolder` for recycled views; dynamic banner vs icon sizing)
  - `app/src/main/java/com/kidsmod/tv/launcher/KidLauncherActivity.kt` (dynamic `KidHomeAlias` enable/disable, Back/Menu/Settings/Assistant blocking, Time's Up lock overlay, self-healing watchdog restart on resume, clean `exitKidMode()`)
  - `app/src/main/res/drawable/tile_bg_selector.xml`, `ic_check_circle.xml`
  - `app/src/main/res/layout/item_app_tile.xml`, `activity_kid_launcher.xml`
- Notes / decisions:
  - Set `clipChildren="false"` and `clipToPadding="false"` on both `RecyclerView`s and their parent containers so `1.05x` focus scaling never clips.
  - Added deterministic initial focus to the first allowlisted tile (or `btnParentExit` if empty) and locked focus to `btnParentUnlock` during the Time's Up state.

### Phase 4 Notes
- Status: Completed
- Files created / modified:
  - `app/src/main/java/com/kidsmod/tv/overlay/CountdownOverlayManager.kt` (`TYPE_APPLICATION_OVERLAY` API 26+ / `TYPE_PHONE` API 21–25, `FLAG_NOT_FOCUSABLE | FLAG_NOT_TOUCHABLE | FLAG_LAYOUT_IN_SCREEN`, `32dp` overscan anchor, 60s OLED burn-in pixel shift)
  - `app/src/main/java/com/kidsmod/tv/service/KioskWatchdogService.kt` (silent low-priority foreground service with API 34+ `specialUse` type, 1000ms `Handler` tick, reusable `UsageEvents.Event`, RTC rollback check, Settings/PackageInstaller blocklist, `1.5s` redirect cooldown, hides overlay when KidsMod is foreground)
  - `app/src/main/java/com/kidsmod/tv/receiver/BootReceiver.kt` (Direct Boot safe via `PrefsStore` Device-Protected Storage; handles `BOOT_COMPLETED`, `LOCKED_BOOT_COMPLETED`, and OEM quickboot actions)
  - `app/src/main/res/drawable/overlay_pill_bg.xml`, `app/src/main/res/layout/view_countdown_pill.xml`
  - Removed populated `.gitkeep` placeholders (kept `res/mipmap-xhdpi/.gitkeep`)
- Notes / decisions:
  - Called `promoteToForeground()` in both `onCreate()` and `onStartCommand()` before any `stopSelf()` to prevent `ForegroundServiceDidNotStartInTimeException` on API 26–35.
  - Wrapped all `WindowManager` and `UsageStatsManager` calls defensively so missing permissions or window token resets never crash the TV kiosk.

### Phase 5 & Final Verification
- Debug build (`assembleDebug`): PASSED (`BUILD SUCCESSFUL`, 0 Kotlin warnings; `app-debug.apk` = 2,636,003 bytes / 2.51 MB)
- Release build (`assembleRelease`): PASSED (`BUILD SUCCESSFUL`, R8 `isMinifyEnabled = true` + `isShrinkResources = true`, 0 Kotlin warnings)
- Lint (`lintDebug`): PASSED (`EXIT=0`, 0 errors; only low-severity informational warnings such as `HardcodedText` on keypad digits/duration presets, `ApplySharedPref` for intentional `.commit()`, `InlinedApi` for safe constant references, `UnusedResources`, and `Overdraw`)
- Merged Release Manifest permission check: Confirmed NO `android.permission.INTERNET` permission (only the XML comment stating it is offline)
- Final Release APK size: **164,610 bytes (160.8 KB / 0.157 MB)** — target was `< 1.5 MB`
- Known issues / Mi Box caveats:
  - Older Android TV builds (e.g., Xiaomi Mi Box 3 / Mi Box 4K / PatchWall) may hide "Display over other apps" and "Usage access" in TV Settings; `SetupActivity` catches `ActivityNotFoundException` and shows the ADB fallback hint documented in `docs/adb-commands.md`.
  - Release build is signed with the debug keystore locally for sideloading/verification; replace with a production release keystore before store or public distribution.
  - On Android 10+ devices, `BootReceiver` starting `KidLauncherActivity` from background may depend on `SYSTEM_ALERT_WINDOW` being granted or the dynamic `KidHomeAlias` being resolved as Home.
- Recommendations for next steps:
  - Sideload `app/build/outputs/apk/release/app-release.apk` onto a target Android TV / Mi Box via `adb install -r`, run the `appops` grants from `docs/adb-commands.md`, and test: (1) Parental Gate D-pad flow & wrong-answer shake, (2) allowlist launch & floating countdown pill with 32dp overscan and 60s OLED shift, (3) escape vectors (Back, Home, Settings, Netflix/Prime/PatchWall hardware keys), (4) Time's Up lock state & Parent Unlock exit, and (5) `adb reboot` survival during an active session.
  - Optionally add a dedicated production signing config and clean up the few unused/hardcoded resource lint warnings in a polish pass.

### Post-Phase 5 Update — Faster Watchdog Snap-Back & Zero-Churn Overlay Caching
- Status: Completed
- Files modified:
  - `app/src/main/java/com/kidsmod/tv/service/KioskWatchdogService.kt`: Reduced `TICK_INTERVAL_MS` from `1_000L` to `350L` and `REDIRECT_COOLDOWN_MS` from `1_500L` to `500L` for faster zero-config Home/escape snap-back.
  - `app/src/main/java/com/kidsmod/tv/overlay/CountdownOverlayManager.kt`: Cached `lastFormattedTime` and `lastIsWarning` (reset on `hide()`) so `showOrUpdate()` exits early on unchanged sub-second ticks and only updates the `TextView` text/color when the displayed second or warning state changes (or before initial attach), keeping 4K playback UI overhead at zero.
- Build & Device Verification:
  - Release build (`.\gradlew.bat assembleRelease`): PASSED (`BUILD SUCCESSFUL`)
  - Release APK size: **164,731 bytes (160.9 KB / 0.157 MB)** (up +121 bytes from 164,610 bytes)
  - ADB reinstall (`192.168.220.41:5555`): PASSED (`Performing Streamed Install` -> `Success`)

---

## Phase 6 — Parental Lock Upgrade (PIN + Invisible D-Pad Sequence)

- [x] **Phase 6 — Clever-Kid Hardening:** Upgrade `PrefsStore.kt`, `SetupActivity.kt`, `ParentalGateActivity.kt`, and `docs/adb-commands.md` (zero new dependencies, pure XML + `java.security.MessageDigest`):
  1. **`PrefsStore.kt`:** Add `gateMode` (`MATH` default, `PIN`, `DPAD_SEQ`), store SHA-256 hash of PIN (4–6 digits) or D-Pad sequence (4–8 `U/D/L/R` presses) in Device-Protected Storage, and persist `failedGateAttempts` + `gateLockoutUntilMs` (5 wrong attempts → 30s cooldown).
  2. **`SetupActivity.kt`:** Add D-pad selector for **Worded Math / Parent PIN / Invisible D-Pad Sequence** with double-entry confirmation when setting PIN or D-Pad sequence, plus ADB reset hint (`adb shell pm clear com.kidsmod.tv`).
  3. **`ParentalGateActivity.kt`:** Reuse single activity for all 3 modes:
     - `MATH`: existing worded math + 3×4 keypad.
     - `PIN`: 3×4 keypad with masked bullets (`• • • •`).
     - `DPAD_SEQ`: hide keypad, capture raw `DPAD_UP/DOWN/LEFT/RIGHT` in `onKeyDown()`, show ONLY neutral filled dots (`● ● ● ●` — never arrows on screen to prevent shoulder-surfing); `DPAD_CENTER/ENTER` submits, `BACK/DEL` clears.
     - Show 30s lockout countdown after 5 wrong attempts.
  4. **Build & Deploy:** Run `.\gradlew.bat assembleRelease` + `lintDebug`, reinstall onto `192.168.220.41:5555` via ADB, and record results below.

### Phase 6 Notes
- Status: Completed
- Files created / modified:
  - `app/src/main/java/com/kidsmod/tv/data/PrefsStore.kt`: Added `GateMode` (`MATH`, `PIN`, `DPAD_SEQ`), domain-separated SHA-256 hashing (`java.security.MessageDigest` + constant-time `MessageDigest.isEqual`) stored in Device-Protected Storage with automatic fallback to `MATH` if hash is missing, and persisted `failedGateAttempts` / `gateLockoutUntilMs` (5 wrong attempts → 30s cooldown with RTC rollback guard).
  - `app/src/main/java/com/kidsmod/tv/setup/SetupActivity.kt` & `app/src/main/res/layout/activity_setup.xml`: Added D-pad **Parent Lock** selector row (`Worded Math`, `Parent PIN`, `D-Pad Sequence`), double-entry setup flow via `ParentalGateActivity`, and inline ADB reset hint (`Reset: adb shell pm clear com.kidsmod.tv`).
  - `app/src/main/java/com/kidsmod/tv/gate/ParentalGateActivity.kt` & `app/src/main/res/layout/activity_parental_gate.xml`: Reused single activity for unlock (`MODE_ENTER` / `MODE_EXIT`) and double-entry setup (`MODE_SETUP_PIN` / `MODE_SETUP_DPAD`) across `MATH`, `PIN` (masked `• • • •` on 3×4 keypad), and `DPAD_SEQ` (keypad hidden, raw `DPAD_UP/DOWN/LEFT/RIGHT` captured with key-repeat filtering, neutral `● ● ● ●` dots only, `DPAD_CENTER/ENTER` submits, `BACK/DEL` clears), plus live 30s lockout countdown after 5 wrong attempts.
  - `app/src/main/res/values/strings.xml`: Added localized strings for all parental lock modes, setup prompts, attempt counters, lockout countdown, and ADB reset hints.
  - `docs/adb-commands.md`: Added Section 6 documenting `adb shell pm clear com.kidsmod.tv` to reset forgotten PIN / D-Pad sequence.
- Build & Device Verification:
  - Release build + Lint (`.\gradlew.bat assembleRelease lintDebug`): PASSED (`BUILD SUCCESSFUL`, 0 Kotlin warnings, 0 lint errors)
  - Release APK size: **172,954 bytes (168.9 KB / 0.165 MB)** (+8,223 bytes from 164,731 bytes; well below `< 1.5 MB` target)
  - ADB reinstall (`192.168.220.41:5555`): PASSED (`connected to 192.168.220.41:5555` → `Performing Streamed Install` → `Success`)
- Notes / caveats:
  - Reusing `ParentalGateActivity` for `MODE_SETUP_PIN` and `MODE_SETUP_DPAD` avoided duplicating the 3×4 D-pad keypad and directional capture logic while keeping zero new dependencies.
  - Key repeats (`event.repeatCount > 0`) are ignored in `DPAD_SEQ` mode so holding a directional key never floods multiple presses.
  - If a parent forgets their PIN or D-Pad sequence, `adb shell pm clear com.kidsmod.tv` resets back to Worded Math (re-apply `appops` grants afterward if cleared by the TV OS).

---

## Phase 7 — GitHub + F-Droid + Obtainium Release Prep & Publish

- [x] **Phase 7 — Open-Source & Distribution Readiness:**
  1. **Package ID (`applicationId`):** Detect the authenticated GitHub username (e.g., via `gh api user --jq .login`, sanitized to lowercase with `-` → `_`) and update `applicationId` in `app/build.gradle.kts` to `io.github.<username>.kidsmod` (keep `namespace = "com.kidsmod.tv"` so Kotlin package & `.KidHomeAlias` remain clean; verify `KidLauncherActivity.HOME_ALIAS_CLASS` still resolves cleanly, and update `docs/adb-commands.md` + `SetupActivity` ADB hints dynamically using `packageName`).
  2. **F-Droid & GitHub Compatible Signing (`app/build.gradle.kts`):**
     - Remove hardcoded `signingConfig = signingConfigs.getByName("debug")` from `release`.
     - Load optional release signing from `keystore.properties` (gitignored) or env vars (`KIDSMOD_KEYSTORE_PATH`, `KIDSMOD_KEYSTORE_PASSWORD`, `KIDSMOD_KEY_ALIAS`, `KIDSMOD_KEY_PASSWORD`). When absent (as on F-Droid build servers), `assembleRelease` MUST succeed cleanly as an unsigned release APK.
     - Disable dependency metadata block (`dependenciesInfo { includeInApk = false; includeInBundle = false }`) — required by F-Droid so Google's encrypted signing block isn't embedded in the APK!
     - Generate a real local release keystore **outside** the Git repo (`E:\Backup\Python\KidsMod-keystore\kidsmod-release.jks`) and write local gitignored `keystore.properties` so signed GitHub Release APKs build immediately.
  3. **Open-Source Repo Files, Professional GitHub Presentation & F-Droid Fastlane Metadata:**
     - Create `LICENSE` (MIT License) and `CHANGELOG.md` (Keep a Changelog format for `v1.0.0`).
     - Create a **polished, senior-engineer `README.md`**: centered header with `fastlane/metadata/android/en-US/images/icon.png`, tagline, shields.io badges (GitHub Release, MIT License, Android TV API 21+, 100% Offline, APK Size), clear sections for Features, 3 Parental Lock Modes, Zero-Bloat Architecture table, Installation (**Obtainium**, Direct APK, ADB), Mi Box / Android TV `appops` Setup, Forgotten-PIN Recovery, Building from Source (F-Droid compatible), and License.
     - Add standard open-source community files: `CONTRIBUTING.md`, `.github/ISSUE_TEMPLATE/bug_report.md`, and `.github/ISSUE_TEMPLATE/feature_request.md`.
     - Create `fastlane/metadata/android/en-US/`: `title.txt`, `short_description.txt` (≤80 chars), `full_description.txt` (transparently explaining all permissions & zero `INTERNET`), `changelogs/1.txt`, and `images/icon.png` (512×512 PNG matching `ic_kidsmod_icon.xml`).
     - Update `.gitignore` to ensure `keystore.properties`, `*.jks`, `*.keystore`, `local.properties`, and `PROMPT.md` are never committed.
  4. **Verify Both Builds & Publish Professionally to GitHub:**
     - Verify unsigned F-Droid-style build succeeds when `keystore.properties` is temporarily absent, then restore `keystore.properties` and build signed `app-release.apk` (copy as `KidsMod-v1.0.0.apk` and compute its SHA-256 checksum).
     - Run `git init` (if needed), make clean conventional commit(s) (e.g., `feat: initial release v1.0.0 — zero-bloat Android TV kids kiosk launcher`), create a new **public** GitHub repository `KidsMod` via `gh repo create` with a crisp description and GitHub topics (`android-tv`, `kiosk`, `parental-controls`, `kotlin`, `mi-box`, `foss`, `fdroid`, `screen-time`).
     - Push `main`, create annotated tag `v1.0.0`, and publish GitHub Release `v1.0.0` with well-structured release notes (highlights, SHA-256 checksum, Obtainium & ADB quick-start) and `KidsMod-v1.0.0.apk` attached.
     - Update `Phase 7 Notes` below with the GitHub repo URL, Release URL, new `applicationId`, keystore path reminder, and final signed APK size.

### Phase 7 Notes
- Status: Completed
- GitHub Repo URL: https://github.com/ghanasyampb/KidsMod
- GitHub Release URL (Obtainium-ready): https://github.com/ghanasyampb/KidsMod/releases/tag/v1.0.0
- Direct APK Download URLs:
  - Versioned: https://github.com/ghanasyampb/KidsMod/releases/download/v1.0.0/KidsMod-v1.0.0.apk
  - Permanent Latest (AFTVnews Downloader): https://github.com/ghanasyampb/KidsMod/releases/latest/download/KidsMod-tv.apk
- Permanent AFTVnews Downloader Code: `8514934` (`https://aftv.news/8514934`, info: `https://aftv.news/8514934+`) → `https://github.com/ghanasyampb/KidsMod/releases/latest/download/KidsMod-tv.apk`
- **Release Reminder:** Always upload a copy of the signed release APK named `KidsMod-tv.apk` on every future GitHub Release (alongside `KidsMod-vX.Y.Z.apk`) so the permanent `/releases/latest/download/KidsMod-tv.apk` URL and AFTVnews Downloader code `8514934` never break.
- Signed APK SHA-256: `cda77a3c1c69001cb7b7bf8f792d4b499f0f6ad0b71db0954ba26be995869811`
- Final `applicationId`: `io.github.ghanasyampb.kidsmod` (with `namespace = "com.kidsmod.tv"` and merged manifest verified: `package="io.github.ghanasyampb.kidsmod"`, `com.kidsmod.tv.KidHomeAlias`, zero `INTERNET` permission)
- Local Keystore Path (keep backed up, outside Git): `E:\Backup\Python\KidsMod-keystore\kidsmod-release.jks` (referenced via local gitignored `keystore.properties`; never committed)
- Final Unsigned (F-Droid) Release APK size: **164,128 bytes (160.3 KB / 0.157 MB)** (`assembleRelease` without `keystore.properties` — PASSED)
- Final Signed (GitHub/Obtainium) Release APK size: **173,889 bytes (169.8 KB / 0.166 MB)** (`assembleDebug assembleRelease lintDebug` — PASSED, 0 lint errors)
- GitHub Topics Set: `android-tv`, `fdroid`, `foss`, `kiosk`, `kotlin`, `mi-box`, `parental-controls`, `screen-time`
- Notes / next steps for F-Droid submission:
  - Repository includes MIT `LICENSE`, `README.md`, `CHANGELOG.md`, `CONTRIBUTING.md`, GitHub issue templates, and complete `fastlane/metadata/android/en-US/` metadata + 512×512 `images/icon.png`.
  - `dependenciesInfo` is disabled (`includeInApk = false`, `includeInBundle = false`) and `assembleRelease` builds cleanly unsigned when no keystore is configured.
  - Ready to open an RFP / Merge Request against `fdroid/fdroiddata` pointing to tag `v1.0.0` (`versionCode: 1`, `versionName: 1.0.0`, `applicationId: io.github.ghanasyampb.kidsmod`).

---

### v1.1.0 (versionCode 2) — Version Badge & Mi TV Release Build
- Status: Built & Installed on Mi TV (awaiting on-device confirmation before committing/pushing)
- Files modified:
  - `app/build.gradle.kts`: Bumped `versionCode = 2`, `versionName = "1.1.0"`.
  - `app/src/main/java/com/kidsmod/tv/gate/ParentalGateActivity.kt` & `app/src/main/res/layout/activity_parental_gate.xml`: Added `formatAppVersion()` reading `PackageManager.getPackageInfo` (API 21–35 compatible) and displayed `v1.1.0 (2)` (`tvVersionBadge`) in the top-right corner within the 32dp overscan safe area.
  - `app/src/main/java/com/kidsmod/tv/setup/SetupActivity.kt` & `app/src/main/res/layout/activity_setup.xml`: Displayed `v1.1.0 (2)` (`tvVersionBadge`) in the top bar next to `KidsMod Setup`.
- Build & Device Verification:
  - Release build (`.\gradlew.bat assembleRelease`): PASSED (`BUILD SUCCESSFUL`)
  - Release APK size: **178,481 bytes (174.3 KB / 0.170 MB)**
  - ADB connect & install (`192.168.220.12:5555`): PASSED (`connected to 192.168.220.12:5555` → `Performing Streamed Install` → `Success`)
  - Installed version verification (`dumpsys package io.github.ghanasyampb.kidsmod | findstr versionName`): Confirmed `versionName=1.1.0`

---

### v1.1.1 (versionCode 3) — Universal Android TV Accessibility Settings Fix (Mi TV Stub Bypass)
- Status: Confirmed on Mi TV (Zero-ADB) & Published to GitHub Releases
- Mi TV (`192.168.220.12:5555`, Android TV 9 / API 28) ADB Findings:
  - `cmd package resolve-activity -a android.settings.ACCESSIBILITY_SETTINGS` resolved to `com.google.android.tv.frameworkpackagestubs/.Stubs$SettingsStub` (`/system/app/FrameworkPackageStubs/FrameworkPackageStubs.apk`), which displays *"You don't have an app that can do this"*.
  - `dumpsys package com.android.tv.settings` + `TvSettings.apk` inspection confirmed Mi TV's Android TV 9 `com.android.tv.settings` has **no** standalone exported `AccessibilityActivity`; Accessibility is hosted as `AccessibilityFragment` inside `com.android.tv.settings/.MainSettings`.
  - `Settings.ACTION_SETTINGS` cleanly resolves to and launches `com.android.tv.settings/.MainSettings` (`exported=true`, verified via `am start` + `dumpsys window windows`).
- Files modified:
  - `app/src/main/java/com/kidsmod/tv/setup/SetupActivity.kt`: Updated `openAccessibilitySettings()` to (1) probe known direct exported Android TV / AOSP Accessibility components first (`com.android.tv.settings/.accessibility.AccessibilityActivity`, `.system.AccessibilityActivity`, `.device.AccessibilityActivity`, `com.android.settings/.Settings$AccessibilitySettingsActivity`) verifying `resolveActivity` + `activityInfo.exported` + non-stub, (2) only launch `Settings.ACTION_ACCESSIBILITY_SETTINGS` if its resolved activity is exported and does not contain `Stub`, `NotSupported`, `Unsupported`, `Fallback`, or `frameworkpackagestubs`, and (3) fall back cleanly to `Settings.ACTION_SETTINGS` (or `com.android.tv.settings/.MainSettings`) with a clear `Toast.LENGTH_LONG` guide.
  - `app/src/main/res/values/strings.xml`: Updated `setup_perm_accessibility_fallback_toast` to `"Open Device Preferences → Accessibility → KidsMod → Turn ON"`.
  - `app/build.gradle.kts`: Bumped `versionCode = 3`, `versionName = "1.1.1"`.
  - `README.md`, `CHANGELOG.md`, `fastlane/metadata/android/en-US/changelogs/3.txt`, `fastlane/metadata/android/en-US/full_description.txt`: Documented Zero-ADB Remote-Only Setup, moved ADB `appops` to optional legacy fallback, updated APK size badge (`~175 KB`), and added `v1.1.1` F-Droid metadata.
- Build & Release Verification:
  - Unsigned (F-Droid) Release build (`clean assembleRelease` without `keystore.properties`): PASSED (`169,276 bytes` / `165.3 KB`)
  - Signed Release + Lint (`assembleRelease lintDebug`): PASSED (`179,118 bytes` / `174.9 KB`, 0 lint errors)
  - Signed APK SHA-256: `e87601bffc895a221321ae188106f69ec6e3dcfa8e0e862cfe5971e43c10a77f`
  - GitHub Release URL: https://github.com/ghanasyampb/KidsMod/releases/tag/v1.1.1
  - Uploaded Release Assets:
    - Permanent Latest (Downloader Code `8514934`): https://github.com/ghanasyampb/KidsMod/releases/download/v1.1.1/KidsMod-tv.apk
    - Versioned (Obtainium / Direct): https://github.com/ghanasyampb/KidsMod/releases/download/v1.1.1/KidsMod-v1.1.1.apk
  - ADB install (`192.168.220.12:5555`): PASSED (`Performing Streamed Install` → `Success`; confirmed `versionCode=3`, `versionName=1.1.1`, zero-ADB flow verified on Mi TV)

---

### v1.1.2 (versionCode 4) — Android TV 11+ Blinking Countdown Pill Fix (iFFALCON TV) & Community TV Testing
- Status: Confirmed on iFFALCON TV & Published to GitHub Releases
- Root Cause:
  - On Android TV 11+ (iFFALCON TV), showing or updating the `TYPE_ACCESSIBILITY_OVERLAY` countdown pill fires `AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED` with `event.packageName == packageName`. Previously, `KioskAccessibilityService.onAccessibilityEvent()` unconditionally called `overlayManager.hide()` whenever `pkg == packageName`, immediately hiding the pill until the next 1,000ms timer tick re-showed it.
- Files modified:
  - `app/src/main/java/com/kidsmod/tv/service/KioskAccessibilityService.kt`: Guarded `overlayManager.hide()` under `if (pkg == packageName)` so it only hides when `KidLauncherActivity.isForeground || ParentalGateActivity.isForeground` is true.
  - `app/build.gradle.kts`: Bumped `versionCode = 4`, `versionName = "1.1.2"`.
  - `README.md`, `CHANGELOG.md`, `fastlane/metadata/android/en-US/changelogs/4.txt`, `.github/ISSUE_TEMPLATE/device_report.md`: Added Google Play Protect (India / Google TV) sideload note, Tested TVs & Community Compatibility table, Help Build This Together section, TV Compatibility Report issue template, and `v1.1.2` changelogs.
- Build & Release Verification:
  - Unsigned (F-Droid) Release build (`clean assembleRelease` without `keystore.properties`): PASSED (`169,296 bytes` / `165.3 KB`)
  - Signed Release + Lint (`assembleRelease lintDebug`): PASSED (`179,139 bytes` / `174.9 KB`, 0 lint errors)
  - Signed APK SHA-256: `32575484085edd3c6b754907a0d3aebf6cccf69caf80023d2644b6ff2a73c720`
  - GitHub Release URL: https://github.com/ghanasyampb/KidsMod/releases/tag/v1.1.2
  - Uploaded Release Assets:
    - Permanent Latest (Downloader Code `8514934`): https://github.com/ghanasyampb/KidsMod/releases/download/v1.1.2/KidsMod-tv.apk
    - Versioned (Obtainium / Direct): https://github.com/ghanasyampb/KidsMod/releases/download/v1.1.2/KidsMod-v1.1.2.apk
  - ADB connect & install (`192.168.220.41:5555`): PASSED (`connected to 192.168.220.41:5555` → `Performing Streamed Install` → `Success`; confirmed `versionCode=4`, `versionName=1.1.2`)
