<p align="center">
  <img src="fastlane/metadata/android/en-US/images/icon.png" alt="KidsMod icon" width="120" height="120" />
</p>

<h1 align="center">KidsMod</h1>

<p align="center">
  <strong>Zero-bloat, 100% offline Kids Kiosk Launcher &amp; Screen-Time Sandbox for Android TV</strong>
</p>

<p align="center">
  <a href="https://github.com/ghanasyampb/KidsMod/releases/latest">
    <img src="https://img.shields.io/github/v/release/ghanasyampb/KidsMod?style=flat-square&color=38BDF8" alt="GitHub Release" />
  </a>
  <a href="LICENSE">
    <img src="https://img.shields.io/badge/license-MIT-22C55E?style=flat-square" alt="MIT License" />
  </a>
  <img src="https://img.shields.io/badge/Android%20TV-API%2021%2B-0F172A?style=flat-square" alt="Android TV API 21+" />
  <img src="https://img.shields.io/badge/Network-100%25%20Offline-22C55E?style=flat-square" alt="100% Offline" />
  <img src="https://img.shields.io/badge/APK%20Size-~175%20KB-38BDF8?style=flat-square" alt="APK Size ~175 KB" />
  <a href="https://aftv.news/8514934+">
    <img src="https://img.shields.io/badge/Downloader%20Code-8514934-F59E0B?style=flat-square" alt="AFTVnews Downloader Code 8514934" />
  </a>
</p>

---

**KidsMod** locks your Android TV into a calm, allowlist-only Kid Launcher with a live countdown timer — and disappears completely when Kid Mode is off. Built in pure Kotlin + Android XML views for constrained 2 GB RAM TV boxes (such as **Xiaomi Mi Box 3 / Mi Box 4K / PatchWall**) without dropping a single frame during 4K video playback.

## Features

- **Zero-ADB Remote-Only Setup:** Enable 1-toggle **Accessibility Protection** (`KioskAccessibilityService`) with just your TV remote on every Android TV — including **Xiaomi Mi TV / Mi Box / PatchWall** (automatically bypasses Mi TV's stubbed Accessibility shortcut). No computer or ADB required!
- **Zero-Footprint Normal Mode:** When Kid Mode is inactive, the watchdog is stopped, no overlay is attached, and the `CATEGORY_HOME` alias (`KidHomeAlias`) is disabled — your TV behaves 100% normally with no Home-picker prompts.
- **Allowlist-Only 10-Foot Launcher:** Clean D-pad app grid displaying only parent-approved apps, with `32dp` HDMI overscan safe-area margins and smooth `1.05x` focus scaling.
- **Floating Countdown Pill:** `FLAG_NOT_FOCUSABLE | FLAG_NOT_TOUCHABLE` overlay (`TYPE_ACCESSIBILITY_OVERLAY` on API 22+, with `SYSTEM_ALERT_WINDOW` fallback) that never steals D-pad focus from video players or games, featuring **60-second OLED burn-in pixel shifting** and zero-churn text caching.
- **Instant Escape-Vector Defense:** Event-driven Accessibility monitor (plus optional 350ms `UsageStatsManager` fallback) that immediately snaps back to Kid Launcher if a child presses **Home**, **Settings**, **Google Assistant**, or OEM hardware buttons (**Netflix**, **Prime Video**, **PatchWall**).
- **Power-Unplug & Reboot Survival:** Single-write `endTimestamp` stored in Direct-Boot-safe Device-Protected Storage (zero periodic disk writes), with RTC cold-boot rollback protection and automatic lock recovery via `BootReceiver`.
- **100% Offline & Private:** Zero `INTERNET` permission, zero analytics, zero telemetry.

## 3 Parental Lock Modes

KidsMod protects both **Setup entry** and **Kid Mode exit** using your choice of three D-pad-native locks (with a persisted **30-second lockout** after 5 wrong attempts):

| Mode | How It Works | Best For |
| :--- | :--- | :--- |
| **Worded Math** *(default)* | Randomized English-word arithmetic (e.g., *"What is fourteen plus nineteen?"*) with 2-digit answers on a 3×4 D-pad keypad. | Toddlers & young kids who can't read or solve two-digit math yet. |
| **Parent PIN** | 4–6 digit PIN hashed with SHA-256 (constant-time verified) and masked as `• • • •` on the 3×4 keypad. | Older kids who can solve math problems. |
| **Invisible D-Pad Sequence** | 4–8 directional presses (`Up / Down / Left / Right`) showing only neutral filled dots (`● ● ● ●`) — never arrows — to defeat shoulder-surfing. | Clever kids watching the screen while parents unlock. |

## Zero-Bloat Architecture

KidsMod avoids heavyweight frameworks to keep RAM usage negligible and the release APK around **~175 KB**:

| Concern | KidsMod Implementation | Avoided Bloat |
| :--- | :--- | :--- |
| **UI & Focus** | Pure Android XML (`LinearLayout`, `RecyclerView`, `GridLayout`) + custom `state_focused` drawables | Jetpack Compose, `androidx.leanback` |
| **Persistence** | Single-write `SharedPreferences` in Device-Protected Storage | Room, SQLite, DataStore |
| **Background Loop** | Single `Handler(Looper.getMainLooper())` tick inside `KioskWatchdogService` | WorkManager, RxJava, Coroutines Flows |
| **App Icons & Banners** | Direct `PackageManager.getApplicationBanner()` / `getApplicationIcon()` + XML Vectors | Glide, Coil, Picasso, Lottie |
| **Networking** | None (100% offline) | Retrofit, OkHttp, Analytics SDKs |

## Installation

### Option 1: Downloader by AFTVnews (Easiest on Android TV / Fire TV)
1. Install **Downloader by AFTVnews** from the Google Play Store (Android TV) or Amazon Appstore (Fire TV).
2. Open Downloader and enter the permanent code **`8514934`** (or the short/direct URL):
   - **Downloader Code:** `8514934`
   - **Short URL:** `https://aftv.news/8514934` ([link info](https://aftv.news/8514934+))
   - **Direct URL (always latest):**
     ```text
     https://github.com/ghanasyampb/KidsMod/releases/latest/download/KidsMod-tv.apk
     ```
3. When the download finishes, select **Install** (enable *Install unknown apps* for Downloader if prompted).

> **Note:** Fire TV users may need the **Downloader Browser Plugin** installed for direct URL downloads.

> [!IMPORTANT]
> **Google Play Protect Note (India / Google TV):** On newer Google TV / Android TV builds (especially in India and other regions with Google's *Enhanced Fraud Protection*), Play Protect automatically blocks sideloaded APKs that declare an Accessibility Service — **even for 100% offline, open-source apps with zero `INTERNET` permission** like KidsMod.
>
> **3-step TV remote fix:**
> 1. Open **Google Play Store** → **Profile icon** → **Play Protect** → **Gear icon (Settings)** → temporarily turn **OFF** *"Scan apps with Play Protect"*.
> 2. Install KidsMod via **Downloader (`8514934`)** (or your downloaded APK).
> 3. Return to Play Protect and turn **"Scan apps with Play Protect"** back **ON**.

### Option 2: Direct APK Download
Download `KidsMod-tv.apk` (permanent latest filename) or `KidsMod-v1.1.2.apk` from the [GitHub Releases](https://github.com/ghanasyampb/KidsMod/releases/latest) page and sideload it onto your Android TV.

### Option 3: Install via ADB
```bash
adb connect <TV_IP>:5555
adb install -r KidsMod-v1.1.2.apk
```

### Option 4: Obtainium (Automatic Updates)
1. Install [Obtainium](https://github.com/ImranR98/Obtainium) on your Android TV or phone.
2. Tap **Add App** and paste:
   ```text
   https://github.com/ghanasyampb/KidsMod
   ```
3. Obtainium automatically tracks GitHub Releases and installs signed `KidsMod-v*.apk` updates.

## Zero-ADB Remote-Only Setup (Recommended)

KidsMod works **100% with your TV remote — no PC, USB cable, or ADB required** on every Android TV, including **Xiaomi Mi TV / Mi Box 3 / Mi Box 4K / PatchWall**:

1. Open **KidsMod** and pass the Parental Gate to enter **Setup**.
2. Select **Enable Accessibility Protection** from the setup banner.
   - On standard Android TV / Google TV, KidsMod opens the Accessibility screen directly — select **KidsMod** and turn it **ON**.
   - On **Xiaomi Mi TV / Android TV 9** (where the OEM stubs out the direct Accessibility intent), KidsMod automatically bypasses the broken stub, opens TV Settings, and guides you: **Device Preferences → Accessibility → KidsMod → Turn ON**.
3. Return to KidsMod, pick your allowlisted apps and timer duration, and select **Start Kid Mode**.

That single toggle powers **both** instant escape-vector blocking and the floating countdown overlay (`TYPE_ACCESSIBILITY_OVERLAY`) with zero extra permissions.

### Optional Legacy Fallback (ADB `appops`)

If you prefer not to enable Accessibility (or are running Android 5.0 / API 21), KidsMod also supports its legacy `UsageStatsManager` + `SYSTEM_ALERT_WINDOW` watchdog. On Android TV builds that hide those toggles in TV Settings, you can grant them via ADB:

```bash
# Allow UsageStatsManager (Legacy Foreground Watchdog)
adb shell appops set io.github.ghanasyampb.kidsmod GET_USAGE_STATS allow

# Allow System Alert Window (Legacy Floating Countdown Pill)
adb shell appops set io.github.ghanasyampb.kidsmod SYSTEM_ALERT_WINDOW allow
```

Verify permissions:
```bash
adb shell appops get io.github.ghanasyampb.kidsmod GET_USAGE_STATS
adb shell appops get io.github.ghanasyampb.kidsmod SYSTEM_ALERT_WINDOW
```

See [docs/adb-commands.md](docs/adb-commands.md) for debugging, logcat filters, and reboot-survival testing commands.

## Forgotten-PIN / Lockout Recovery

If you forget your Parent PIN or Invisible D-Pad Sequence, clear app data via ADB to reset KidsMod back to **Worded Math**:

```bash
adb shell pm clear io.github.ghanasyampb.kidsmod
```

> **Note:** Re-run the two `appops set` commands above if your TV OS resets special permissions after `pm clear`.

## Building from Source (F-Droid Compatible)

KidsMod builds cleanly with **no keystore required** (producing an unsigned release APK suitable for F-Droid) and excludes Google's encrypted `dependenciesInfo` signing block.

```bash
# Unsigned release APK (F-Droid style)
./gradlew assembleRelease

# Debug APK + Lint check
./gradlew assembleDebug lintDebug
```

To build a **signed** release APK locally, create a gitignored `keystore.properties` in the project root (or set environment variables `KIDSMOD_KEYSTORE_PATH`, `KIDSMOD_KEYSTORE_PASSWORD`, `KIDSMOD_KEY_ALIAS`, `KIDSMOD_KEY_PASSWORD`):

```properties
storeFile=/path/to/kidsmod-release.jks
storePassword=your-store-password
keyAlias=kidsmod
keyPassword=your-key-password
```

## Tested TVs & Community Compatibility

Android TV manufacturers customize Settings, Accessibility intents, and hardware remote keys differently across regions and OS versions. Here is the live compatibility table verified by real families:

| TV / Streaming Device | OS Version | Status | Notes |
| :--- | :--- | :---: | :--- |
| **Xiaomi Mi TV** | Android TV 9 | ✅ | Zero-ADB remote setup verified (automatic Mi TV Accessibility stub bypass). |
| **iFFALCON TV** | Android TV 11+ | ✅ | Zero-ADB setup & steady floating countdown pill verified in `v1.1.2`. |
| **Sony Bravia** | Android TV / Google TV | 🧪 *Needs testing* | Help test & report your results! |
| **TCL** | Android TV / Google TV | 🧪 *Needs testing* | Help test & report your results! |
| **Xiaomi Mi Box 3 / Mi Box S 4K** | Android TV 8–12 | 🧪 *Needs testing* | Help test & report your results! |
| **Amazon Fire TV / Fire Stick** | Fire OS | 🧪 *Needs testing* | Help test & report your results! |
| **Nvidia Shield TV** | Android TV 11 | 🧪 *Needs testing* | Help test & report your results! |
| **Hisense** | Android TV / Google TV | 🧪 *Needs testing* | Help test & report your results! |
| **Onn 4K / 4K Pro** | Google TV | 🧪 *Needs testing* | Help test & report your results! |
| **Chromecast with Google TV** | Google TV | 🧪 *Needs testing* | Help test & report your results! |

**Tested KidsMod on your TV?** Please [submit a 1-minute TV Compatibility Report](https://github.com/ghanasyampb/KidsMod/issues/new?template=device_report.md) so we can add your device to this table and fix any OEM quirks for other parents!

## Help Build This Together (Community Movement)

KidsMod started as a parent's weekend project to keep kids safe on an Android TV without paying monthly subscriptions, running ads, or installing bloated cloud trackers. Because every TV brand (Sony, TCL, Xiaomi, Hisense, Fire TV, Shield, Onn, Chromecast) has its own remote buttons and OS quirks, **we need parents and developers worldwide to make it bulletproof on every living-room TV**:

- **Test on your TV:** Install via Downloader (`8514934`), try breaking out with Home / Back / Settings / Netflix / Prime / Assistant buttons, and file a [TV Compatibility Report](https://github.com/ghanasyampb/KidsMod/issues/new?template=device_report.md).
- **Report OEM quirks:** Tell us how your TV handles Accessibility toggles, Play Protect, or power-unplug reboots.
- **Contribute fixes & improvements:** Fork the repo, pick up an OEM quirk or feature, and open a Pull Request following our zero-bloat rules in [CONTRIBUTING.md](CONTRIBUTING.md) and [AGENTS.md](AGENTS.md).
- **Add translations:** Help translate `strings.xml` so families everywhere can use KidsMod in their native language.

Together we can keep KidsMod **100% free, 100% offline, open-source, and zero-bloat** for every family.

## Contributing & License

Contributions that respect the zero-bloat engineering rules are welcome — see [CONTRIBUTING.md](CONTRIBUTING.md) and [AGENTS.md](AGENTS.md).

Released under the [MIT License](LICENSE).
