# IP Hopper

An Android app that rotates your **cellular data IP** with a single tap. Each
tap runs one cycle:

```
WiFi off  →  Airplane mode ON  →  wait 10s  →  Airplane mode OFF  →  Mobile data ON
```

When the cellular radio reconnects after airplane mode, your carrier almost
always hands out a **new public IP** (typical for CGNAT / dynamic mobile IP
pools). Keeping WiFi off ensures the phone comes back on cellular, not WiFi.

<p align="center"><em>One big button, a live 10-second countdown, and a rotation counter.</em></p>

---

## Why it needs Shizuku (important)

Normal Android apps **cannot** toggle airplane mode or WiFi:

- Since Android 4.2, `Settings.Global.AIRPLANE_MODE_ON` is read-only for apps
  and the mode-change broadcast is system-only.
- Since Android 10, `WifiManager.setWifiEnabled()` no longer works for apps.

So the app borrows **ADB-shell-level privilege** through
[Shizuku](https://shizuku.rikka.app/) — **no root required**. A small
Shizuku *user service* runs in the shell UID and executes the commands the app
itself isn't allowed to run:

| Step            | Command                                   |
| --------------- | ----------------------------------------- |
| WiFi off        | `svc wifi disable`                        |
| Airplane ON     | `cmd connectivity airplane-mode enable`   |
| Airplane OFF    | `cmd connectivity airplane-mode disable`  |
| Mobile data ON  | `svc data enable`                         |

If `cmd connectivity airplane-mode` is unavailable on a device, it falls back to
`settings put global airplane_mode_on …` + the airplane-mode broadcast.

## Requirements

- Android **8.0+** (minSdk 26); designed and tested against **Android 13+**.
- The **Shizuku** app installed and running. Start it with either:
  - **Wireless debugging** (Android 11+), fully on-device, no PC — recommended, or
  - a one-time **ADB** command from a computer (`adb shell sh /storage/.../start.sh`).
  See the [Shizuku docs](https://shizuku.rikka.app/guide/setup/).

> Note: Shizuku's ADB-based privilege resets when the phone reboots — you just
> restart Shizuku after a reboot. Root users can use Shizuku in root mode to
> avoid that.

## First run

1. Install and start **Shizuku**.
2. Open **IP Hopper**. If it shows *"Grant permission"*, tap it and approve.
3. Once the card reads *"Shizuku connected"*, tap the big button to rotate.

## Getting the APK

**Easiest — download from CI (no local setup):** every push runs the
[`Build APK`](.github/workflows/build-apk.yml) GitHub Actions workflow. Open the
run under the repo's **Actions** tab and download the **`ip-hopper-debug`**
artifact — that zip contains `app-debug.apk`. You can also trigger it manually
via *Run workflow*.

**Locally:**

```bash
./gradlew assembleDebug     # APK at app/build/outputs/apk/debug/app-debug.apk
# or open the project in Android Studio (Koala+) and Run.
```

Toolchain: AGP 8.6.1 · Kotlin 1.9.24 · Jetpack Compose (Material 3) ·
compileSdk 34 · JDK 17.

## Logs page

Tap the history icon (top-right of the home screen) to see every rotation:
timestamp, **old IP → new IP**, carrier/operator, duration, and whether the IP
actually changed. The home screen also shows your current public IP with a
refresh button. Logs are stored on-device (last 200) and can be cleared.

## Project layout

```
app/src/main/
├─ aidl/com/iphopping/IUserService.aidl   # interface to the shell-UID service
├─ java/com/iphopping/
│  ├─ MainActivity.kt                      # Compose host + Shizuku listeners + nav
│  ├─ RotationViewModel.kt                 # the rotation state machine
│  ├─ UserService.kt                       # runs shell commands in the shell UID
│  ├─ shizuku/ShizukuManager.kt            # availability, permission, bind, exec
│  ├─ net/IpFetcher.kt                     # reads public IP for the logs
│  ├─ data/LogEntry.kt, LogStore.kt        # rotation history (JSON in prefs)
│  └─ ui/                                   # Home + Logs screens + theme
└─ res/                                     # icon, strings, theme
```

## Notes & limits

- Some carriers/APNs reuse the same IP for a short window; if the IP doesn't
  change, wait longer between rotations.
- `svc data enable` may be restricted on a few heavily-customized OEM ROMs;
  airplane-mode-off already restores data if it was on before.
- This tool is for legitimate uses (testing, privacy on your own connection).
  Respect the terms of services you access.
