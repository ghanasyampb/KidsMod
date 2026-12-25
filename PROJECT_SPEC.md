# KidsMod — Project Specification (`PROJECT_SPEC.md`)

**App Name:** KidsMod  
**Package Name:** `com.kidsmod.tv`  
**Platform:** Android TV (`minSdk = 21`, `targetSdk = 35`, `compileSdk = 35`)  
**Language:** Kotlin + Pure Android XML Views  
**Target Devices:** All Android TV / Google TV devices, specifically optimized for constrained 2 GB RAM hardware (Xiaomi Mi Box 3, Mi Box 4K, PatchWall).

---

## 1. Core Concept & Goals
Build an ultra-lightweight, zero-bloat **Kids Kiosk Launcher & Screen-Time Sandbox** that:
- Stays completely invisible when Kid Mode is OFF (Normal Mode).
- Locks the TV into an allowlist-only Kid Launcher with a countdown timer when Kid Mode is ON.
- Prevents kids from escaping via Back, Home, Settings, Google Assistant, or OEM hardware remote buttons (Netflix, Prime Video, PatchWall).
- Survives power unplugs and reboots with zero periodic disk writes during 4K video playback.

---

## 2. Folder Structure

```text
KidsMod/
├── AGENTS.md                         # Antigravity IDE engineering guardrails
├── PROJECT_SPEC.md                   # This specification
├── PROMPT.md                         # Ready-to-paste starter prompt for Antigravity IDE
├── .gitignore
├── settings.gradle.kts
├── build.gradle.kts
├── gradle.properties
├── docs/
│   └── adb-commands.md               # Mi Box sideload, permission grants & debugging commands
└── app/
    ├── build.gradle.kts              # R8 minify + shrinkResources enabled
    ├── proguard-rules.pro
    └── src/main/
        ├── AndroidManifest.xml
        ├── java/com/kidsmod/tv/
        │   ├── data/
        │   │   └── PrefsStore.kt                 # SharedPreferences wrapper (endTimestamp, allowlist, state)
        │   ├── gate/
        │   │   ├── MathGateGenerator.kt          # Randomized English-word math challenge generator
        │   │   └── ParentalGateActivity.kt       # D-pad 3×4 numeric keypad gate (Entry & Exit)
        │   ├── setup/
        │   │   └── SetupActivity.kt              # Session duration picker, app allowlist & permission check
        │   ├── launcher/
        │   │   ├── KidLauncherActivity.kt        # Kiosk Home screen + Time's Up lock overlay
        │   │   ├── AppAdapter.kt                 # RecyclerView adapter with 10-foot focus scaling
        │   │   └── InstalledAppsLoader.kt        # PackageManager TV/launcher app discovery
        │   ├── overlay/
        │   │   └── CountdownOverlayManager.kt    # TYPE_APPLICATION_OVERLAY pill + 32dp overscan + OLED shift
        │   ├── service/
        │   │   └── KioskWatchdogService.kt       # ForegroundService + 1000ms Handler + UsageStatsManager
        │   └── receiver/
        │       └── BootReceiver.kt               # BOOT_COMPLETED recovery after power unplug
        └── res/
            ├── drawable/
            │   ├── focus_selector.xml            # 2dp white focus border + transparent default
            │   ├── keypad_btn_bg.xml             # D-pad keypad focusable button selector
            │   ├── overlay_pill_bg.xml           # Translucent dark rounded pill for countdown
            │   └── tv_banner.xml                 # Leanback launcher banner (320×180dp)
            ├── layout/
            │   ├── activity_parental_gate.xml    # Worded math prompt + 3×4 keypad
            │   ├── activity_setup.xml            # Duration buttons + allowlist RecyclerView + Start button
            │   ├── activity_kid_launcher.xml     # Kid app grid + remaining time + Parent Exit + Time's Up state
            │   ├── item_app_tile.xml             # App banner/icon + label tile (focusable)
            │   └── view_countdown_pill.xml       # Minimal floating countdown TextView
            ├── mipmap-xhdpi/
            └── values/
                ├── colors.xml
                ├── dimens.xml                    # overscan_margin = 32dp, focus border, tile sizes
                ├── strings.xml
                └── themes.xml                    # Theme.AppCompat.NoActionBar or pure android:Theme.Material.NoActionBar
```

---

## 3. Core User Flow & Architecture

### 3.1 Normal Mode (Default)
- When `PrefsStore.isKidModeActive == false`:
  - `KioskWatchdogService` is stopped.
  - No `WindowManager` overlay is attached.
  - The `<activity-alias>` declaring `CATEGORY_HOME` (`KidHomeAlias`) is disabled via `PackageManager.setComponentEnabledSetting(..., COMPONENT_ENABLED_STATE_DISABLED, DONT_KILL_APP)` so the TV behaves 100% normally without Home picker prompts or restrictions.

### 3.2 Parental Gate (Entry & Exit)
- Launching KidsMod from the TV launcher (or pressing **"Exit Kid Mode"** inside `KidLauncherActivity`) opens `ParentalGateActivity`.
- **Worded Math Challenge (`MathGateGenerator`):**
  - Generates randomized arithmetic problems written in English words (e.g., `"What is fourteen plus nineteen?"`, `"What is twenty-seven minus nine?"`, `"What is seven times six?"`).
  - Answers are 2-digit positive integers (`10`–`99`) so kids cannot guess single digits easily while adults solve in 2 seconds.
- **D-Pad 3×4 Numeric Keypad:**
  - Grid of `1–9`, `Clear`, `0`, `OK` (with `android:focusable="true"` and explicit D-pad navigation).
  - Wrong answer shakes/clears input and regenerates a fresh problem.
  - Correct answer routes to `SetupActivity` (on entry) or exits Kid Mode cleanly (on exit: stops service, removes overlay, disables `KidHomeAlias`, clears state, finishes).

### 3.3 Setup & Kiosk Sandbox (`CATEGORY_HOME` Replacement)
- Inside `SetupActivity`:
  - **Permissions Check Banner:** Verifies `Settings.canDrawOverlays(context)` and `UsageStatsManager` access (`AppOpsManager.OPSTR_GET_USAGE_STATS`). Offers one-click Settings intents + displays fallback ADB command hint for Mi Box builds where TV Settings hides these menus.
  - **Session Duration Selector:** Preset D-pad buttons (e.g., `15 min`, `30 min`, `45 min`, `60 min`, `90 min`).
  - **Allowlisted Apps Grid/List:** Loads launchable TV & Android apps via `PackageManager` (`CATEGORY_LEANBACK_LAUNCHER` + `CATEGORY_LAUNCHER`, excluding `com.kidsmod.tv` and Settings packages). Uses `getApplicationBanner()` with fallback to `getApplicationIcon()`.
  - **Start Kid Mode:**
    1. Saves `allowlistedPackages: Set<String>`, `sessionDurationMs: Long`, `endTimestamp = System.currentTimeMillis() + durationMs`, `isKidModeActive = true`, `isLocked = false` in `SharedPreferences` (single write).
    2. Enables `KidHomeAlias` (`CATEGORY_HOME`).
    3. Starts `KioskWatchdogService` (foreground).
    4. Launches `KidLauncherActivity`.
- Inside `KidLauncherActivity`:
  - Displays only allowlisted apps in a clean, focus-animated `RecyclerView` grid.
  - Overrides `onBackPressed()` / `KeyEvent.KEYCODE_BACK` as a no-op (Back stays in Kid Launcher).
  - Pressing Home returns to `KidLauncherActivity` (via `CATEGORY_HOME` + Watchdog fallback).
  - Includes a subtle **"Parent Exit"** button that launches `ParentalGateActivity` in `MODE_EXIT`.
  - When `isLocked == true` (timer hit `00:00`), hides the app grid and shows a calm **"Time's Up!"** screen with only the **"Parent Unlock"** button.

### 3.4 System Alert Window Overlay (`CountdownOverlayManager`)
- Uses `WindowManager.LayoutParams`:
  - Type: `TYPE_APPLICATION_OVERLAY` (API 26+) / `TYPE_PHONE` (API 21–25).
  - Flags: `FLAG_NOT_FOCUSABLE | FLAG_NOT_TOUCHABLE | FLAG_LAYOUT_IN_SCREEN` (never steals D-pad focus from video players or games).
  - Gravity: `Gravity.TOP | Gravity.END` with **32dp overscan safe-area margins** (`x = 32dp`, `y = 32dp`).
- **OLED Burn-In Mitigation:**
  - Every 60 seconds, shifts `(x, y)` by a small deterministic offset cycling through `[(0,0), (4dp,2dp), (6dp,5dp), (2dp,6dp), (-2dp,4dp), (-4dp,1dp)]` around the 32dp safe anchor and calls `windowManager.updateViewLayout()`.
- Displays `MM:SS` (or `H:MM:SS` if ≥ 1 hour) computed directly from `max(0L, endTimestamp - System.currentTimeMillis())`.
- Hidden while `KidLauncherActivity` is in the foreground (optional, or shown only over allowlisted apps) to avoid double timers.

### 3.5 Foreground Watchdog & Escape Vector Defense (`KioskWatchdogService`)
- Lightweight `Service` promoted via `startForeground()` (low-priority silent notification channel).
- Runs a single `Handler(Looper.getMainLooper())` `Runnable` ticking every `1,000ms`:
  1. **Timer Check:** Computes `remainingMs = endTimestamp - System.currentTimeMillis()`.
     - **RTC Cold-Boot Guard:** If `remainingMs > sessionDurationMs + 60_000L` (clock jumped backwards after power loss on a box without battery-backed RTC), clamp/lock safely.
     - If `remainingMs <= 0L`: mark `PrefsStore.isLocked = true`, hide countdown pill, bring `KidLauncherActivity` to front with `FLAG_ACTIVITY_NEW_TASK | FLAG_ACTIVITY_CLEAR_TOP | FLAG_ACTIVITY_SINGLE_TOP`.
  2. **Foreground App Watchdog:**
     - Queries `UsageStatsManager.queryEvents(now - 5_000L, now)` to identify the latest `ACTIVITY_RESUMED` (API 29+) / `MOVE_TO_FOREGROUND` (API 21–28) package name.
     - **Allowed packages:** `com.kidsmod.tv` + `PrefsStore.allowlistedPackages` (only while `!isLocked`).
     - **Explicitly blocked escape vectors:** Any package not in the allowed set, including hardware-button apps (Netflix, Prime Video, PatchWall `com.mitv.*` / `com.xiaomi.*`, Google Assistant / Katniss `com.google.android.katniss`) and System Settings (`com.android.tv.settings`, `com.android.settings`, `com.android.packageinstaller`).
     - If an unauthorized package is detected in the foreground, immediately bring `KidLauncherActivity` to the front with `FLAG_ACTIVITY_NEW_TASK | FLAG_ACTIVITY_CLEAR_TOP | FLAG_ACTIVITY_SINGLE_TOP`.
  3. **Overlay Update:** Updates countdown text (and runs OLED pixel-shift once per minute).

### 3.6 Reboot & Power-Unplug Survival (`BootReceiver`)
- Registers `android.intent.action.BOOT_COMPLETED` (and `LOCKED_BOOT_COMPLETED` / `QUICKBOOT_POWERON` for OEM TV boxes).
- On boot: if `PrefsStore.isKidModeActive == true`:
  - Re-starts `KioskWatchdogService` (`startForegroundService` on API 26+, `startService` on API 21–25).
  - Immediately launches `KidLauncherActivity` (`FLAG_ACTIVITY_NEW_TASK`) — which automatically shows either the Kid Grid (if time remains) or the Time's Up lock screen (if `System.currentTimeMillis() >= endTimestamp`).

---

## 4. `AndroidManifest.xml` Blueprint

### Required Permissions
- `android.permission.SYSTEM_ALERT_WINDOW` (floating countdown overlay)
- `android.permission.PACKAGE_USAGE_STATS` (`tools:ignore="ProtectedPermissions"` — foreground watchdog)
- `android.permission.RECEIVE_BOOT_COMPLETED` (reboot survival)
- `android.permission.FOREGROUND_SERVICE` (API 28+)
- `android.permission.FOREGROUND_SERVICE_SPECIAL_USE` (API 34+ / targetSdk 35)
- `android.permission.QUERY_ALL_PACKAGES` (`tools:ignore="QueryAllPackagesPermission"` — app allowlist on API 30+)
- `android.permission.POST_NOTIFICATIONS` (API 33+ foreground notification)
- **NO** `android.permission.INTERNET`

### Required `<uses-feature>` Declarations
- `android.hardware.touchscreen` (`android:required="false"`)
- `android.software.leanback` (`android:required="false"` — ensures compatibility across both certified Android TV and AOSP TV boxes while still providing `android:banner` on `<application>`)

### Components
- `ParentalGateActivity` — Launcher entry (`CATEGORY_LEANBACK_LAUNCHER` + `CATEGORY_LAUNCHER`).
- `SetupActivity` — Adult configuration screen (`exported="false"`).
- `KidLauncherActivity` — Kiosk launcher (`launchMode="singleTask"`, `excludeFromRecents="true"`).
- `KidHomeAlias` (`<activity-alias>` targeting `KidLauncherActivity`, `android:enabled="false"` by default) — `ACTION_MAIN` + `CATEGORY_HOME` + `CATEGORY_DEFAULT`.
- `KioskWatchdogService` — `exported="false"`, `android:foregroundServiceType="specialUse"` with `<property android:name="android.app.PROPERTY_SPECIAL_USE_FGS_SUBTYPE" android:value="kiosk_screen_time_watchdog" />`.
- `BootReceiver` — `exported="true"` with `BOOT_COMPLETED` intent filter.

---

## 5. ADB Setup Commands (Xiaomi Mi Box / Android TV)
On some Android TV builds (especially Mi Box 3 / Android 8–9), the TV Settings UI hides "Display over other apps" and "Usage access". Document these in `docs/adb-commands.md`:

```bash
# Grant Usage Access (UsageStatsManager)
adb shell appops set com.kidsmod.tv GET_USAGE_STATS allow

# Grant System Alert Window (Overlay)
adb shell appops set com.kidsmod.tv SYSTEM_ALERT_WINDOW allow

# Inspect current foreground package (useful for testing escape vectors)
adb shell dumpsys window | grep mCurrentFocus
```

---

## 6. Build Optimization
In `app/build.gradle.kts`:
- `isMinifyEnabled = true`
- `isShrinkResources = true`
- `proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")`
- Target APK size: **< 1.5 MB** release APK.

---

## 7. Phased Implementation Plan
1. **Phase 1 — Foundation:** Gradle setup (Kotlin, R8, minimal deps), `AndroidManifest.xml`, `res/values/*`, `PrefsStore.kt`, and `docs/adb-commands.md`.
2. **Phase 2 — Parental Gate & Setup:** `MathGateGenerator.kt`, `ParentalGateActivity.kt` (3×4 D-pad keypad), `InstalledAppsLoader.kt`, `SetupActivity.kt`.
3. **Phase 3 — Kid Launcher:** `KidLauncherActivity.kt`, `AppAdapter.kt`, focus selector drawables, Home alias toggling, Time's Up lock state.
4. **Phase 4 — Overlay, Watchdog & Reboot:** `CountdownOverlayManager.kt` (32dp overscan + OLED pixel-shift), `KioskWatchdogService.kt` (1000ms Handler + `UsageStatsManager`), `BootReceiver.kt`.
5. **Phase 5 — Verification:** `./gradlew assembleDebug` & `./gradlew assembleRelease`, verify APK size, check API 21–35 lint warnings, and verify ADB test steps.
