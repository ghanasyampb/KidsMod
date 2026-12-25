---
name: TV Compatibility Report
about: Share how KidsMod works on your Android TV, Google TV, or Fire TV device
title: "[TV Report] "
labels: compatibility
assignees: ""
---

Thank you for helping test KidsMod on your TV! Your report helps us expand the Tested TVs table and fix OEM quirks for families worldwide.

## Device Details
- **TV Brand & Model:** (e.g., Sony Bravia X90L, TCL C645, Xiaomi Mi Box 3 / 4K, Fire TV Stick 4K, Nvidia Shield, Hisense U7, Onn 4K, Chromecast with Google TV)
- **OS & Android Version:** (e.g., Google TV / Android 12, Android TV 9, Fire OS 8)
- **KidsMod Version:** (shown in top-right badge, e.g., `v1.1.2 (4)`)
- **Install Method:** (Downloader `8514934` / Direct APK / Obtainium / ADB)

## Installation & Play Protect
- Did Google Play Protect block the install? (Yes / No)
- If yes, did temporarily toggling Play Protect OFF → Install → ON resolve it? (Yes / No / N/A)

## Accessibility Setup Behavior
- What happened when you pressed **Enable Accessibility Protection** in Setup?
  - [ ] Opened Accessibility screen directly
  - [ ] Opened TV Settings with the on-screen navigation guide
  - [ ] Failed / Other (please describe below)
- Any OEM-specific steps required to turn KidsMod Accessibility ON?

## Floating Countdown Pill
- [ ] Visible and steady over allowlisted apps (no blinking)
- [ ] Respects TV screen edges (no overscan clipping)
- [ ] Does not steal D-pad remote focus during video playback

## Escape-Vector Test Results
Check each button/vector you tested while Kid Mode was active:
- [ ] **Home** button → snaps back to Kid Launcher
- [ ] **Back** button → stays inside Kid Launcher
- [ ] **Settings / Gear** button → blocked / snaps back
- [ ] **Google Assistant / Voice** button → blocked / snaps back
- [ ] **OEM Hardware Buttons** (Netflix, Prime Video, YouTube, PatchWall, etc.) → blocked / snaps back
- [ ] **Time's Up Lock** → locks screen when timer hits `00:00`
- [ ] **Reboot / Power Unplug** → recovers into Kid Mode / Time's Up screen

## Notes, OEM Quirks, or Logs
Share any quirks, workarounds, or unexpected behavior (optional):
