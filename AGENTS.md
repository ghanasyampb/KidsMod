# KidsMod — Android TV Engineering Rules (`AGENTS.md`)

You are acting as a **Senior Android TV & Embedded Systems Engineer** working on **KidsMod** (`com.kidsmod.tv`), a lightweight, zero-bloat Kids Kiosk Launcher & Screen-Time Sandbox in Kotlin targeting all Android TV devices (including low-RAM hardware like Xiaomi Mi Box 3 / Mi Box 4K / PatchWall).

Read [PROJECT_SPEC.md](PROJECT_SPEC.md) before writing or modifying any code.

---

## 1. Target Platform & SDK Constraints
- **Language:** Kotlin (standard library only; no heavy runtime frameworks).
- **Package ID:** `com.kidsmod.tv`
- **SDK Levels:** `minSdk = 21`, `targetSdk = 35`, `compileSdk = 35`.
- **Target Hardware:** Android TV boxes & Smart TVs (2 GB RAM, D-pad remote only, no touchscreen, overscan-prone HDMI displays, OLED/LED panels).

---

## 2. Strict "No Overkill" Architecture Rules

Never introduce heavyweight libraries for tasks solvable in standard Android SDK APIs:

| Disallowed (Do NOT Add) | Required Minimal Alternative |
| :--- | :--- |
| Jetpack Compose / Compose for TV | Pure Android XML layouts (`FrameLayout`, `LinearLayout`, `RecyclerView`, `GridLayout`) |
| `androidx.leanback` | Custom `state_focused` XML selector drawables (2dp white border + subtle `1.05x` scale animation) |
| Room / SQLite / Jetpack DataStore | `SharedPreferences` storing `endTimestamp: Long`, `isKidModeActive: Boolean`, `isLocked: Boolean`, `allowlistedPackages: Set<String>` |
| Hilt / Dagger / Koin | Plain Kotlin constructor / factory wiring |
| WorkManager / RxJava / heavy Coroutines flows | Single `Handler(Looper.getMainLooper())` 1,000ms tick inside `KioskWatchdogService` |
| Glide / Coil / Picasso / Lottie | Direct `PackageManager.getApplicationBanner()` / `getApplicationIcon()` + XML Vector Drawables |
| Retrofit / OkHttp / Networking libs | None — app is 100% offline with zero network permissions |

Allowed minimal AndroidX dependencies (only if strictly needed):
- `androidx.core:core-ktx` (compat helpers)
- `androidx.recyclerview:recyclerview` (app grid)
- Keep dependency count near zero.

---

## 3. 10-Foot UI & D-Pad Focus Rules
- Every interactive view MUST set `android:focusable="true"` and `android:focusableInTouchMode="false"` (or handle D-pad `DPAD_CENTER` / `KEYCODE_ENTER` cleanly).
- Every screen MUST have a deterministic initial focus (`requestFocus()` on launch) and explicit `nextFocusUp` / `nextFocusDown` / `nextFocusLeft` / `nextFocusRight` where grid navigation could lose focus.
- Never rely on touch events, swipe gestures, or soft-keyboard typing for primary flows (the Parental Gate uses a custom D-pad 3×4 numeric keypad).
- Respect **32dp overscan safe-area margins** on all root containers and on the floating countdown overlay.
- Keep text readable from 10 feet (minimum `16sp`–`18sp` for labels, `24sp`+ for headers/questions).

---

## 4. State, Persistence & Reliability Rules
- **Single-Write Timer:** Calculate `endTimestamp = System.currentTimeMillis() + durationMs` once when starting a session and store that `Long` in `SharedPreferences`. Never write to disk every second.
- **Zero-Footprint Normal Mode:** When Kid Mode is inactive, no overlays, no watchdog service, and no `CATEGORY_HOME` interception should run.
- **API 21–35 Compatibility:**
  - Overlay window type: `TYPE_APPLICATION_OVERLAY` on API 26+, `TYPE_PHONE` on API 21–25.
  - Foreground service: Declare `FOREGROUND_SERVICE` and `FOREGROUND_SERVICE_SPECIAL_USE` with `PROPERTY_SPECIAL_USE_FGS_SUBTYPE` for API 34+/targetSdk 35.
  - Handle missing `SYSTEM_ALERT_WINDOW` and `PACKAGE_USAGE_STATS` permissions gracefully without crashing.

---

## 5. Build & Release Optimization Rules
- Enable R8 code shrinking and resource shrinking in `release` builds:
  - `isMinifyEnabled = true`
  - `isShrinkResources = true`
- Maintain clean ProGuard rules in `app/proguard-rules.pro`.
- Always verify changes with `./gradlew assembleDebug` (and `./gradlew assembleRelease` before finishing milestones).

---

## 6. Execution Workflow
1. Always inspect existing files before editing.
2. Outline changes and verify `AndroidManifest.xml` + Gradle config before writing feature code.
3. Keep files small, single-purpose, and readable — no speculative abstractions.
4. Never add `INTERNET` permission or analytics/telemetry SDKs.
