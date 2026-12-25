# Contributing to KidsMod

Thank you for your interest in contributing to **KidsMod**!

KidsMod is intentionally built as an ultra-lightweight, zero-bloat Android TV kiosk launcher designed to run smoothly on constrained 2 GB RAM hardware (such as Xiaomi Mi Box 3 / Mi Box 4K / PatchWall) alongside 4K video playback.

## Engineering Guardrails

Before submitting a pull request, please review [AGENTS.md](AGENTS.md) and [PROJECT_SPEC.md](PROJECT_SPEC.md). The core rules are non-negotiable:

1. **Zero Network Permissions:** Never add `android.permission.INTERNET`, analytics, crash reporters, or telemetry SDKs.
2. **No Heavyweight Frameworks:**
   - Use pure Android XML views (`LinearLayout`, `FrameLayout`, `RecyclerView`, `GridLayout`) — no Jetpack Compose or `androidx.leanback`.
   - Use `SharedPreferences` (Device-Protected Storage) — no Room, SQLite, or DataStore.
   - Use `Handler(Looper.getMainLooper())` — no WorkManager or RxJava.
   - Use direct `PackageManager` icons/banners and XML vector drawables — no Glide, Coil, or Lottie.
   - Use plain Kotlin wiring — no Hilt, Dagger, or Koin.
3. **10-Foot D-Pad UX:**
   - Every interactive view must be D-pad focusable (`android:focusable="true"`) with deterministic initial focus and clear focus borders.
   - Never rely on touch gestures or soft keyboards for primary flows.
   - Respect `32dp` HDMI overscan safe-area margins.
4. **API 21–35 Compatibility:** Guard newer platform APIs (`Build.VERSION.SDK_INT`) and handle missing special permissions gracefully without crashing.
5. **F-Droid Reproducibility:** Keep `dependenciesInfo` disabled and never commit keystores, `keystore.properties`, or `local.properties`.

## Development Workflow

1. Fork the repository and create a topic branch (`feat/...` or `fix/...`).
2. Keep commits clean and follow [Conventional Commits](https://www.conventionalcommits.org/) (`feat:`, `fix:`, `docs:`, `chore:`).
3. Verify both builds and lint before opening a PR:
   ```bash
   ./gradlew assembleDebug assembleRelease lintDebug
   ```
4. Test on a physical Android TV box or Android TV emulator using only D-pad navigation.

## Release Checklist (Maintainers)

- On **every** GitHub Release, always upload a copy of the signed release APK named **`KidsMod-tv.apk`** (fixed unversioned filename) alongside the versioned `KidsMod-vX.Y.Z.apk`. This ensures the permanent latest URL (`https://github.com/ghanasyampb/KidsMod/releases/latest/download/KidsMod-tv.apk`) and the AFTVnews Downloader short code never break.

## Reporting Bugs & Requesting Features

Please use the provided GitHub issue templates and include your Android TV device model, Android API level, and `adb logcat -s KidsMod:* KioskWatchdog:* ParentalGate:*` output when reporting bugs.
