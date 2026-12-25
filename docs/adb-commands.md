# KidsMod — ADB Setup & Testing Commands (Android TV / Xiaomi Mi Box)

On older Android TV builds (such as Xiaomi Mi Box 3 / Mi Box 4K / PatchWall), the TV Settings UI often hides **Display over other apps** and **Usage access**. Use ADB to grant them directly.

## 1. Connect to Android TV
```bash
adb connect <TV_IP>:5555
adb devices
```

## 2. Install Release / Debug APK
```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
# or release:
adb install -r app/build/outputs/apk/release/app-release.apk
```

## 3. Grant Required Special Permissions
```bash
# Allow UsageStatsManager (Foreground Watchdog)
adb shell appops set io.github.ghanasyampb.kidsmod GET_USAGE_STATS allow

# Allow System Alert Window (Floating Countdown Pill)
adb shell appops set io.github.ghanasyampb.kidsmod SYSTEM_ALERT_WINDOW allow
```

## 4. Verify Permissions
```bash
adb shell appops get io.github.ghanasyampb.kidsmod GET_USAGE_STATS
adb shell appops get io.github.ghanasyampb.kidsmod SYSTEM_ALERT_WINDOW
```

## 5. Debugging & Escape-Vector Testing
```bash
# Check currently focused package/activity
adb shell dumpsys window | grep -E "mCurrentFocus|mFocusedApp"

# Stream KidsMod logs
adb logcat -s KidsMod:* KioskWatchdog:* ParentalGate:*

# Simulate reboot (to verify BootReceiver & endTimestamp persistence)
adb reboot
```

## 6. Reset Forgotten PIN / D-Pad Sequence
If you forget your configured Parent PIN or Invisible D-Pad Sequence, clearing app data resets KidsMod back to **Worded Math** (and clears any active lockout or session):
```bash
adb shell pm clear io.github.ghanasyampb.kidsmod
```
> Note: After `pm clear`, re-run the `appops` grants in Section 3 if your TV cleared special app permissions.
